package com.rusty.museecho.gadget

import com.rusty.museecho.integrations.WeatherNow
import java.io.File
import kotlinx.serialization.json.Json

/**
 * Round-7 lightweighting (item 11): the last PARSED weather result,
 * persisted. The native weather surfaces (the slideshow's clock
 * overlay, the blob's weather reactions, the offline assistant's
 * weather line) all read GadgetState.weather, which used to start
 * empty at every cold start and stay empty until the first fetch
 * landed — on a slow network, minutes of "no weather" after every
 * restart. Now a successful fetch is written here (the parsed
 * [WeatherNow], whose [WeatherNow.atMs] is its own timestamp), and
 * startup restores it immediately and refreshes in the background
 * as before. Staleness is explicit: [isStale] judges the stored
 * timestamp, the restore path logs when what it shows is stale,
 * and a stale entry is only ever a placeholder until the refresh
 * lands — it is never presented as a fresh fetch (its atMs is the
 * fetch time, unchanged). Pure encode/decode/staleness, unit-tested.
 *
 * News note: this app has no native news surface — news lives in
 * the dashboard PAGE (Yahoo! RSS fetched by the page itself), so
 * there is nothing native to persist for news.
 */
object ParsedWeatherStore {
    const val FILE_NAME = "weather-parsed.json"

    /** Older than this, a stored result is stale (the live refresh cadence is 30 min). */
    const val STALE_MS = 60L * 60_000L

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(weather: WeatherNow): String = json.encodeToString(WeatherNow.serializer(), weather)

    /** Parse a stored result; null on any junk (a torn write, an old shape). */
    fun decode(text: String?): WeatherNow? =
        text?.takeIf { it.isNotBlank() }?.let { runCatching { json.decodeFromString(WeatherNow.serializer(), it) }.getOrNull() }

    /** Whether a result fetched at [atMs] counts as stale at [nowMs]. */
    fun isStale(atMs: Long, nowMs: Long): Boolean = nowMs - atMs > STALE_MS

    fun load(file: File): WeatherNow? = runCatching { decode(file.takeIf { it.isFile }?.readText()) }.getOrNull()

    fun store(file: File, weather: WeatherNow) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(encode(weather))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }
}
