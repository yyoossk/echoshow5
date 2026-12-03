package com.rusty.museecho.integrations

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Per-entry encode cache (round-9 lightweighting, item 20): a
 * list store's flush used to re-encode EVERY entry on every
 * write, though a burst usually changes one entry of fifty.
 * Entries are encoded once and remembered by equality (bounded
 * at [MAX_CACHED] with eldest eviction); [encodeList] joins the
 * per-entry encodings with the list serializer's own separators,
 * so the output is byte-identical to encoding the whole list at
 * once — a unit test pins that identity, including escapes. The
 * file write itself is unchanged: still one whole JSON document
 * via tmp-file + atomic rename (see JsonFileState.flush), because
 * partial file writes would corrupt the store.
 */
class EntryEncoder<E>(private val encodeOne: (E) -> String) {
    private val cache = LinkedHashMap<E, String>(16, 0.75f, true)
    private var encodes = 0

    @Synchronized
    fun encodeList(entries: List<E>): String {
        val sb = StringBuilder("[")
        entries.forEachIndexed { i, entry ->
            if (i > 0) sb.append(',')
            sb.append(cache.getOrPut(entry) {
                encodes++
                encodeOne(entry)
            })
            while (cache.size > MAX_CACHED) cache.remove(cache.keys.first())
        }
        return sb.append(']').toString()
    }

    /** How many entries were actually encoded (cache misses); tests read this. */
    @Synchronized
    fun encodeCount(): Int = encodes

    companion object {
        const val MAX_CACHED = 128
    }
}

/** A small JSON-file-backed value with a StateFlow, for the Echo's home-screen boards. */
open class JsonFileState<T>(private val file: File, private val serializer: kotlinx.serialization.KSerializer<T>, private val default: T) {
    protected val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * Encode [value] for the file (round-9, item 20): the default
     * is the whole-value encode this class has always done; list
     * stores override it with an [EntryEncoder] so unchanged
     * entries are not re-encoded on every flush.
     */
    protected open fun encode(value: T): String = json.encodeToString(serializer, value)

    /**
     * The file is read on first access, not at construction
     * (round-2 lightweighting): GadgetService constructs a dozen of
     * these stores in onCreate, and the startup path used to pay a
     * file read + JSON parse for every one of them before the first
     * screen could appear. Now a store's file is read when something
     * actually looks at it — a command, a collector, an update —
     * which for most stores is after the service is already up.
     */
    /**
     * The canonical encoding of the value the file currently holds
     * (round-6 lightweighting, see [flush]): seeded from the loaded
     * value, replaced on every successful write.
     */
    private var lastWritten: String? = null

    private val _value: MutableStateFlow<T> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val loaded = runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(default)
        lastWritten = runCatching { encode(loaded) }.getOrNull()
        MutableStateFlow(loaded)
    }
    val value: StateFlow<T> get() = _value.asStateFlow()

    /** True when the in-memory value is newer than the file (a coalesced write is pending). */
    @Volatile
    private var dirty = false

    /**
     * This store's key in the ONE shared write coalescer
     * (round-10 lightweighting, item 16, see
     * [com.rusty.museecho.gadget.WriteCoalescer]): every store
     * registers its pending write there, so a burst across stores
     * costs a single timer wakeup that flushes all of them, instead
     * of one scheduled task per store.
     */
    private val coalescerKey: String get() = file.absolutePath

    init {
        register(this)
    }

    /**
     * Change the value. The StateFlow updates immediately; the file
     * write is coalesced (round-3 lightweighting): a burst of
     * updates — a conversation turn touches the history, the glance
     * line and the notes within a second — used to be a full JSON
     * encode + file write + rename EACH, on the caller's thread.
     * Now the first update schedules one write after
     * [WRITE_DEBOUNCE_MS] on the shared background pool, later
     * updates in the window just move the value, and the write
     * encodes whatever is current when it runs. [flush] forces the
     * write out (service shutdown flushes every store, so a clean
     * stop loses nothing); only a hard process kill inside the
     * debounce window can lose the last fraction of a second of
     * board state.
     */
    @Synchronized
    fun update(transform: (T) -> T): T {
        val next = transform(_value.value)
        _value.value = next
        dirty = true
        // Register with the shared coalescer (round-10, item 16):
        // re-registering the same key just replaces the action —
        // the write still encodes whatever is current when it runs.
        com.rusty.museecho.gadget.WriteCoalescer.shared.schedule(coalescerKey, WRITE_DEBOUNCE_MS) { flush() }
        return next
    }

    /** Write the current value to the file now, if it is newer than the file. */
    @Synchronized
    fun flush() {
        com.rusty.museecho.gadget.WriteCoalescer.shared.cancel(coalescerKey)
        if (!dirty) return
        val snapshot = _value.value
        // The dirty flag clears only once the value has landed (or
        // the file provably already holds it): clearing it before
        // the write, as this used to, lost the update for good when
        // the write or the rename failed — nothing would ever retry
        // it, and the store silently stayed stale on disk.
        val landed = runCatching {
            val encoded = encode(snapshot)
            // The differential write (round-6 lightweighting): an
            // update that lands on the value the file already holds
            // — a toggle flipped twice inside the debounce window, a
            // watcher re-writing what it already wrote — encodes to
            // the identical document, and rewriting it would rewrite
            // the whole file for nothing, so it is not written at
            // all. True partial writes are unsafe for a JSON
            // document (any change can shift every later byte, and
            // a torn write corrupts the whole store), so skipping
            // the unchanged write is the safe equivalent; the
            // stores are small (history ≤ 50 entries, notes ≤ 12),
            // so per-section files would buy nothing either.
            if (encoded != lastWritten) {
                val tmp = File(file.path + ".tmp")
                tmp.writeText(encoded)
                if (!tmp.renameTo(file)) return@runCatching false
                lastWritten = encoded
            }
            true
        }.getOrDefault(false)
        if (landed) dirty = false
    }

    companion object {
        /** How long a store's file write waits for a burst to settle (see [update]). */
        const val WRITE_DEBOUNCE_MS = 1_500L

        private val instances =
            java.util.Collections.synchronizedList(mutableListOf<java.lang.ref.WeakReference<JsonFileState<*>>>())

        private fun register(store: JsonFileState<*>) {
            // A new store for a file a live store already manages:
            // force the older store's coalesced write out first, so
            // the new store's first (lazy) read sees the latest
            // value rather than a debounce-stale file.
            val live = synchronized(instances) { instances.mapNotNull { it.get() } }
            live.filter { it.file.absolutePath == store.file.absolutePath }
                .forEach { runCatching { it.flush() } }
            instances.add(java.lang.ref.WeakReference(store))
        }

        /** Flush every live store (service shutdown: no board state is lost on a clean stop). */
        fun flushAll() {
            val live = synchronized(instances) {
                instances.mapNotNull { it.get() }.also {
                    instances.removeAll { ref -> ref.get() == null }
                }
            }
            live.forEach { runCatching { it.flush() } }
        }
    }
}

/** The pinned note on the home screen: a titled list (or a single line of text). */
@Serializable
data class PinnedNote(val title: String = "", val items: List<String> = emptyList())

class Notes(file: File) : JsonFileState<PinnedNote>(file, PinnedNote.serializer(), PinnedNote()) {
    fun set(title: String?, items: List<String>) = update {
        PinnedNote(title?.trim().orEmpty().take(40), items.map { i -> i.trim().take(80) }.filter { i -> i.isNotEmpty() }.take(MAX))
    }

    fun add(items: List<String>) = update { n ->
        val have = n.items.map { it.lowercase() }.toSet()
        n.copy(items = (n.items + items.map { it.trim().take(80) }.filter { it.isNotEmpty() && it.lowercase() !in have }).take(MAX))
    }

    /** Removes items matching (case-insensitive, or containing) each of [items]; returns how many went. */
    fun remove(items: List<String>): Int {
        var removed = 0
        update { n ->
            val keep = n.items.filterNot { item ->
                items.any { item.equals(it.trim(), true) || item.contains(it.trim(), true) }.also { if (it) removed++ }
            }
            n.copy(items = keep)
        }
        return removed
    }

    fun clear() = update { PinnedNote() }

    companion object {
        const val MAX = 12
    }
}

/**
 * The history row's display strings, precomputed at add time
 * (round-11 lightweighting, item 8): the history panel used to run
 * two SimpleDateFormat formats per row on every composition of the
 * panel — once for the day pill, once for the row's time label —
 * for every row the LazyColumn laid out, again on every new
 * exchange. Now [History.add] formats them ONCE, when the exchange
 * lands, and stores them on the entry ([Exchange.dayLabel] /
 * [Exchange.timeLabel]); row binding just reads the strings.
 *
 * Backward compatibility is the design constraint: entries written
 * by older builds have neither field, so both default to "" in the
 * serialised shape (an absent field decodes as ""), and
 * [displayDay]/[displayTime] fall back to formatting on the spot
 * for exactly those entries — an old history file loads and shows
 * identically, and its entries gain stored strings only if they
 * were ever re-added (they are not rewritten in place).
 *
 * Pure and unit-tested; the formats are the panel's own
 * ("M月d日（E）" / "H:mm", Japanese locale), unchanged.
 */
object HistoryDisplay {
    private val dayFormat = java.text.SimpleDateFormat("M月d日（E）", java.util.Locale.JAPANESE)
    private val timeFormat = java.text.SimpleDateFormat("H:mm", java.util.Locale.JAPANESE)

    /** The day-pill label for a timestamp (synchronized: SimpleDateFormat is not thread-safe). */
    @Synchronized
    fun dayLabel(atMs: Long): String = dayFormat.format(java.util.Date(atMs))

    /** The row's time label for a timestamp. */
    @Synchronized
    fun timeLabel(atMs: Long): String = timeFormat.format(java.util.Date(atMs))

    /** [e]'s day label: the stored string, or computed for a pre-round-11 entry. */
    fun displayDay(e: Exchange): String = e.dayLabel.ifEmpty { dayLabel(e.at) }

    /** [e]'s time label: the stored string, or computed for a pre-round-11 entry. */
    fun displayTime(e: Exchange): String = e.timeLabel.ifEmpty { timeLabel(e.at) }

    /** A copy of [e] with its display strings filled in (idempotent). */
    fun stamped(e: Exchange): Exchange =
        if (e.dayLabel.isNotEmpty() && e.timeLabel.isNotEmpty()) e
        else e.copy(dayLabel = dayLabel(e.at), timeLabel = timeLabel(e.at))
}

/** One exchange on the Echo, kept for the history screen. */
@Serializable
@androidx.compose.runtime.Immutable
data class Exchange(
    val at: Long, val heard: String, val reply: String, val source: String? = null,
    /** Precomputed display strings (round-11, item 8, see [HistoryDisplay]); "" in pre-round-11 files. */
    val dayLabel: String = "",
    val timeLabel: String = "",
)

class History(file: File, private val retention: Int = MAX) : JsonFileState<List<Exchange>>(file, ListSerializer(Exchange.serializer()), emptyList()) {
    /** Per-entry encode cache (round-9, item 20, see [EntryEncoder]); same Json instance as the store. */
    private val entryEncoder = EntryEncoder<Exchange> { e -> json.encodeToString(Exchange.serializer(), e) }

    override fun encode(value: List<Exchange>): String = entryEncoder.encodeList(value)

    /** Add an exchange, stamping its display strings first (round-11, item 8). */
    fun add(e: Exchange) = update { (it + HistoryDisplay.stamped(e)).takeLast(retention) }

    companion object {
        /** Kept exchanges, oldest dropped past this (round-2 lightweighting: was 100). */
        const val MAX = 50

        /**
         * The retention for a device with [memoryClassMb] of heap
         * (round-8 lightweighting): the full [MAX] on roomy
         * devices, fewer on tight ones — the history list is held
         * whole in memory and re-serialised on every exchange, so
         * on a 1 GB Echo the tail of the list is the cheapest
         * memory the app owns. The stored file is only ever
         * trimmed by [add]; an existing longer history keeps its
         * entries until the next exchange lands.
         */
        fun retentionFor(memoryClassMb: Int): Int = when {
            memoryClassMb >= 256 -> MAX
            memoryClassMb >= 128 -> 40
            memoryClassMb >= 64 -> 30
            else -> 20
        }
    }
}

/** The line Muse can set under the clock, e.g. the next calendar event. */
@Serializable
data class GlanceLine(val text: String = "", val untilMs: Long = 0)

class Glance(file: File) : JsonFileState<GlanceLine>(file, GlanceLine.serializer(), GlanceLine()) {
    fun set(text: String, minutes: Int?) = update {
        GlanceLine(text.trim().take(120), if (minutes != null && minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0)
    }

    fun current(now: Long = System.currentTimeMillis()): String =
        value.value.takeIf { it.untilMs == 0L || now < it.untilMs }?.text.orEmpty()
}

/** Today's weather from Open-Meteo (no key needed), the same source Sofa uses. */
@Serializable
data class WeatherNow(
    val tempF: Int, val highF: Int, val lowF: Int, val summary: String, val atMs: Long,
    /** Tomorrow's forecast ("" if it wasn't in the response). */
    val tomorrowSummary: String = "", val tomorrowHighF: Int? = null, val tomorrowLowF: Int? = null,
    /** Wind right now, mph (0 if unknown). */
    val windMph: Int = 0,
)

/** One hour of the forecast. [hour] is 0..23 local; [startMs] when it begins. */
data class HourPoint(val startMs: Long, val hour: Int, val tempF: Int, val rainPct: Int, val code: Int)

/** One day of the forecast; [date] is yyyy-MM-dd. */
data class DayPoint(val date: String, val highF: Int, val lowF: Int, val rainPct: Int, val code: Int)

data class Forecast(val hours: List<HourPoint>, val days: List<DayPoint>, val atMs: Long)

class Weather(private val http: OkHttpClient = com.rusty.museecho.gadget.SharedHttp.client(callSeconds = 15)) {
    suspend fun fetch(lat: Double, lon: Double): WeatherNow? = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,weather_code" +
            "&temperature_unit=fahrenheit&wind_speed_unit=mph&timezone=auto&forecast_days=2"
        runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = Json.parseToJsonElement(resp.body!!.string()) as JsonObject
                val current = root["current"] as JsonObject
                val daily = root["daily"] as JsonObject
                fun first(key: String) = ((daily[key] as JsonArray)[0] as JsonPrimitive).doubleOrNull ?: 0.0
                fun second(key: String) = ((daily[key] as? JsonArray)?.getOrNull(1) as? JsonPrimitive)?.doubleOrNull
                WeatherNow(
                    tempF = ((current["temperature_2m"] as JsonPrimitive).doubleOrNull ?: 0.0).let { Math.round(it).toInt() },
                    highF = Math.round(first("temperature_2m_max")).toInt(),
                    lowF = Math.round(first("temperature_2m_min")).toInt(),
                    summary = describe((current["weather_code"] as JsonPrimitive).intOrNull ?: -1),
                    atMs = System.currentTimeMillis(),
                    tomorrowSummary = second("weather_code")?.let { describe(it.toInt()) }.orEmpty(),
                    tomorrowHighF = second("temperature_2m_max")?.let { Math.round(it).toInt() },
                    tomorrowLowF = second("temperature_2m_min")?.let { Math.round(it).toInt() },
                    windMph = ((current["wind_speed_10m"] as? JsonPrimitive)?.doubleOrNull ?: 0.0).let { Math.round(it).toInt() },
                )
            }
        }.getOrNull()
    }

    /** The next 24 hours and 7 days (Open-Meteo, same as the current weather). */
    suspend fun forecast(lat: Double, lon: Double): Forecast? = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&hourly=temperature_2m,precipitation_probability,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
            "&temperature_unit=fahrenheit&timezone=auto&forecast_days=7"
        runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = Json.parseToJsonElement(resp.body!!.string()) as JsonObject
                val zone = java.time.ZoneId.systemDefault()
                fun arr(o: JsonObject, k: String) = (o[k] as? JsonArray).orEmpty()
                fun num(e: kotlinx.serialization.json.JsonElement?) = (e as? JsonPrimitive)?.doubleOrNull
                val hourly = root["hourly"] as JsonObject
                val times = arr(hourly, "time").map { (it as JsonPrimitive).content }
                val temps = arr(hourly, "temperature_2m")
                val rain = arr(hourly, "precipitation_probability")
                val codes = arr(hourly, "weather_code")
                val now = System.currentTimeMillis()
                val hours = times.indices.mapNotNull { i ->
                    val start = java.time.LocalDateTime.parse(times[i]).atZone(zone)
                    val ms = start.toInstant().toEpochMilli()
                    if (ms < now - 3_600_000L) return@mapNotNull null
                    HourPoint(ms, start.hour, Math.round(num(temps.getOrNull(i)) ?: return@mapNotNull null).toInt(),
                        (num(rain.getOrNull(i)) ?: 0.0).toInt(), (num(codes.getOrNull(i)) ?: -1.0).toInt())
                }.take(49)
                val daily = root["daily"] as JsonObject
                val days = arr(daily, "time").mapIndexed { i, d ->
                    DayPoint((d as JsonPrimitive).content,
                        Math.round(num(arr(daily, "temperature_2m_max").getOrNull(i)) ?: 0.0).toInt(),
                        Math.round(num(arr(daily, "temperature_2m_min").getOrNull(i)) ?: 0.0).toInt(),
                        (num(arr(daily, "precipitation_probability_max").getOrNull(i)) ?: 0.0).toInt(),
                        (num(arr(daily, "weather_code").getOrNull(i)) ?: -1.0).toInt())
                }
                Forecast(hours, days, now)
            }
        }.getOrNull()
    }

    companion object {
        /** A picture for a WMO weather code. */
        fun emoji(code: Int, night: Boolean = false): String = when (code) {
            0 -> if (night) "🌙" else "☀️"
            1 -> if (night) "🌙" else "🌤️"
            2 -> "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 56, 57, 80, 81, 82 -> "🌦️"
            61, 63, 65, 66, 67 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "🌨️"
            95, 96, 99 -> "⛈️"
            else -> "·"
        }

        /** WMO weather codes, as Open-Meteo reports them. */
        fun describe(code: Int): String = when (code) {
            0 -> "Clear"
            1 -> "Mostly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 66 -> "Rain"
            65, 67 -> "Heavy rain"
            71, 73, 75, 77 -> "Snow"
            80, 81 -> "Showers"
            82 -> "Heavy showers"
            85, 86 -> "Snow showers"
            95 -> "Thunderstorms"
            96, 99 -> "Storms with hail"
            else -> ""
        }

        /**
         * The Japanese display form of a [describe] summary. The English text
         * stays the internal key (lots of logic matches on it); only what the
         * user reads is translated, here at the display layer.
         */
        fun summaryJa(summary: String): String = when (summary) {
            "Clear" -> "快晴"
            "Mostly clear" -> "晴れ"
            "Partly cloudy" -> "晴れ時々曇り"
            "Overcast" -> "曇り"
            "Fog" -> "霧"
            "Drizzle" -> "霧雨"
            "Rain" -> "雨"
            "Heavy rain" -> "大雨"
            "Snow" -> "雪"
            "Showers" -> "にわか雨"
            "Heavy showers" -> "強いにわか雨"
            "Snow showers" -> "にわか雪"
            "Thunderstorms" -> "雷雨"
            "Storms with hail" -> "ひょうを伴う嵐"
            else -> summary
        }

        /** Temperatures are stored/fetched in Fahrenheit; convert for display (Japan uses Celsius). */
        fun toC(fahrenheit: Int): Int = Math.round((fahrenheit - 32) * 5.0 / 9.0).toInt()
    }
}

/** One line on the agenda page: a time (free text, e.g. "9:30 AM" or "All day") and what's happening. */
@Serializable
data class AgendaItem(val time: String = "", val title: String = "", val location: String = "")

/** A later day's events, for the agenda page's "Coming up". */
@Serializable
data class UpcomingDay(val date: String = "", val items: List<AgendaItem> = emptyList())

@Serializable
data class AgendaDay(
    val date: String = "",
    val items: List<AgendaItem> = emptyList(),
    val updatedMs: Long = 0,
    val upcoming: List<UpcomingDay> = emptyList(),
)

/** The day's agenda Muse fills in (agenda.set), shown on the page left of the clock. */
class Agenda(file: File) : JsonFileState<AgendaDay>(file, AgendaDay.serializer(), AgendaDay()) {
    fun set(date: String, items: List<AgendaItem>, upcoming: List<UpcomingDay> = emptyList()) = update {
        AgendaDay(date.trim().take(40), clean(items), System.currentTimeMillis(),
            upcoming.map { UpcomingDay(it.date.trim().take(40), clean(it.items).take(8)) }.filter { it.items.isNotEmpty() }.take(7))
    }

    private fun clean(items: List<AgendaItem>) =
        items.map { AgendaItem(it.time.trim().take(20), it.title.trim().take(100), it.location.trim().take(120)) }
            .filter { it.title.isNotEmpty() }.take(20)

    fun clear() = update { AgendaDay() }
}
