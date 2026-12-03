package com.rusty.museecho.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.rusty.museecho.BuildConfig
import com.rusty.museecho.MainActivity
import com.rusty.museecho.gadget.BlePairing
import com.rusty.museecho.gadget.DownloadControl
import com.rusty.museecho.gadget.GadgetService
import com.rusty.museecho.gadget.GadgetState
import com.rusty.museecho.gadget.WatchState
import com.rusty.museecho.gadget.Link
import com.rusty.museecho.gadget.PairingExport
import com.rusty.museecho.gadget.Prefs
import com.rusty.museecho.gadget.QuietHours
import com.rusty.museecho.gadget.TtsEngineChoice
import com.rusty.museecho.gadget.VoiceMood
import com.rusty.museecho.gadget.WakeModel
import com.rusty.museecho.gadget.SenseVoiceModel
import com.rusty.museecho.gadget.WakeModelDownloadState
import com.rusty.museecho.gadget.WakeListenerState
import com.rusty.museecho.gadget.WakeWord
import com.rusty.museecho.integrations.AutoExportFreq
import com.rusty.museecho.integrations.QuickAction
import com.rusty.museecho.integrations.QuickActions
import com.rusty.museecho.protocol.Store
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * The muse-echo settings, exposed to the integrated dashboard page so the
 * dashboard's settings panel can host them (the ミューズエコー tab) instead
 * of switching to the native SetupPanel. Reads and writes go to the exact
 * same stores the SetupPanel uses (Prefs, GadgetState, the gadget service
 * and its file store), so a change made in the page takes effect in the
 * gadget service exactly as if it had been made natively.
 *
 * Called from MuseBridge (DashboardScreen.kt); all methods run on the
 * WebView's JavaBridge thread.
 */
class MuseSettingsBridge(private val context: Context) {

    private val appContext: Context = context.applicationContext

    @Volatile
    private var pendingActionMessage: String = ""

    // Wake-model download started from the page (the transfer runs on
    // bridgeScope so the bridge thread — and with it the page's settings
    // polls — never blocks on 48 MB; the page polls the state back
    // through getSettingsJson).
    private val wakeDownload = WakeModelDownloadState()

    @Volatile
    private var wakeDownloadControl: DownloadControl? = null

    // SenseVoice-model download started from the page: same polling
    // contract as the wake model's, its own success wording.
    private val senseVoiceDownload = WakeModelDownloadState(
        successMessage = "モデルをダウンロードしました。音声が日本語の文字で送られます。",
    )

    @Volatile
    private var senseVoiceDownloadControl: DownloadControl? = null
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun prefs() = Prefs(appContext)
    private fun svc(): GadgetService? = GadgetService.instance

    // -- state shared with MainActivity's UiActions implementations --------

    private fun hasToken(): Boolean = svc()?.hasSdkToken()
        ?: runCatching { Store(appContext.filesDir).sdkToken() != null }.getOrDefault(false)

    private fun isPaired(): Boolean = svc()?.isPaired()
        ?: runCatching { Store(appContext.filesDir).loadPairing() != null }.getOrDefault(false)

    private fun bleName(): String = svc()?.identity()?.bleName ?: "MuseGadget…"
    private fun nodeId(): String = svc()?.identity()?.nodeId ?: ""

    private fun saveToken(token: String): String? =
        svc()?.saveSdkToken(token) ?: runCatching {
            Store(appContext.filesDir).saveSdkToken(token)
            GadgetService.start(appContext)
            null
        }.getOrElse { it.message ?: "ガジェットサービスがまだ起動していません" }

    /** Same writes as MainActivity's UiActions.setWakeWord (minus the mic permission prompt, which a bridge cannot show). */
    private fun setWakeWord(enabled: Boolean, phrase: String): String? {
        val p = prefs()
        p.wakeWordEnabled = enabled
        if (phrase.isNotBlank()) p.wakePhrase = phrase
        return svc()?.applyWakeWord()
    }

    // -- get ----------------------------------------------------------------

    fun getSettingsJson(): String {
        val p = prefs()
        val out = JSONObject()
        val paired = isPaired()
        out.put("paired", paired)
        out.put("hasToken", hasToken())
        out.put("bleName", bleName())
        out.put("nodeId", nodeId())
        out.put("bleSupported", appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE))
        val link = GadgetState.link.value
        out.put("link", link.name)
        out.put("linkDetail", GadgetState.linkDetail.value)
        out.put("linkText", when {
            paired && link == Link.CONNECTED -> "${GadgetState.museName.value} に接続しました。"
            paired -> GadgetState.linkDetail.value.ifEmpty { "接続中…" }
            else -> ""
        })
        val ble = GadgetState.ble.value
        out.put("ble", ble.name)
        out.put("bleDetail", GadgetState.bleDetail.value)
        out.put("pairHelp", when {
            !out.getBoolean("bleSupported") && !paired ->
                "この Echo のシステムではアプリが Bluetooth LE を使えないため、代わりにノートPCからペアリングしてください。" +
                    "muse-echo プロジェクトの tools/pair-via-linux.sh を実行し、表示される Muse アプリの手順に従ってください。ペアリングは自動でここにコピーされます。"
            paired && ble != BlePairing.ADVERTISING && ble != BlePairing.CONNECTED ->
                "ペアリング済み ✓  " + if (link == Link.CONNECTED) {
                    "${GadgetState.linkDetail.value} に接続しました。"
                } else {
                    GadgetState.linkDetail.value
                }
            else ->
                "スマホで: Muse アプリ → 設定 → デバイス → 開発者モードをオンにして、" +
                    "デバイスを追加（+）で ${bleName()} を選んでください。コミュニティ製デバイスという警告が出ますが続行してください。Wi-Fi を聞かれたら、表示されたネットワークを選んでください（パスワード不要）。"
        })
        out.put("museName", GadgetState.museName.value)
        // Pairing hand-off (export / QR send / QR receive): which of the
        // pairing state files this device holds, for the page's status
        // line. The actions themselves enforce the native panel's guard.
        out.put("pairingFiles", JSONArray(PairingExport.stateFiles(appContext.filesDir).map { it.name }))
        out.put("blobCalled", GadgetState.BlobCalled())
        out.put("blobName", GadgetState.blobName.value)

        // Laptop link.
        val laptop = runCatching { svc()?.laptop }.getOrNull()
        out.put("laptopHost", laptop?.host ?: com.rusty.museecho.integrations.Laptop.DEFAULT_HOST)
        out.put("hasLaptopToken", laptop?.configured == true)

        // Quick actions (the all-day set, as edited in Setup).
        val qa = runCatching { svc()?.quickActions?.value?.value }.getOrNull().orEmpty()
        out.put("quickActions", JSONArray().apply {
            for (i in 0 until 4) {
                val a = qa.getOrNull(i)
                put(JSONObject().put("label", a?.label ?: "").put("prompt", a?.prompt ?: ""))
            }
        })
        out.put("qaDefaults", JSONArray().apply {
            QuickActions.DEFAULTS.forEach {
                put(JSONObject().put("label", it.label).put("prompt", it.prompt))
            }
        })

        // Clock face / photo frame.
        out.put("clockFace", p.clockFace)
        out.put("clockFaces", options(ClockFace.entries.map { it.name to it.label }))
        out.put("frameClock", p.frameClock)
        out.put("frameClocks", options(FrameClock.entries.map { it.name to it.label }))
        out.put("frameDelayMin", p.frameDelayMin)
        out.put("photoCount", runCatching { svc()?.frame?.photos()?.size }.getOrNull() ?: 0)

        // Voice: the system TTS engine only (the built-in neural voice
        // was removed — its Japanese output was incorrect on real
        // hardware). Same Prefs the native SetupPanel's 動作 section
        // writes.
        out.put("voiceLevel", "SYSTEM")
        val voiceOpts = JSONArray()
        voiceOpts.put(JSONObject().put("v", "SYSTEM").put("label", "システム"))
        out.put("voiceOptions", voiceOpts)
        out.put("ttsEngine", p.ttsEngine.name)
        out.put("ttsEngineOptions", options(listOf("AUTO" to "自動", "SYSTEM" to "システム")))
        out.put("systemJapanese", svc()?.speakerJapanese() == true)
        out.put("voiceStatus", when (p.ttsEngine) {
            TtsEngineChoice.SYSTEM -> "システムの声を使用中"
            TtsEngineChoice.AUTO ->
                if (svc()?.speakerJapanese() == true) "システムの声を使用中" else "字幕のみで表示中（日本語の音声がありません）"
        })
        out.put("voiceReady", true)

        // Speech voice / rate and caption size (same Prefs the native
        // SetupPanel's 動作 section writes).
        out.put("ttsVoice", p.ttsVoice)
        out.put("ttsVoices", JSONArray().apply {
            put(JSONObject().put("v", "").put("label", "自動"))
            runCatching { svc()?.speakerVoices() }.getOrNull().orEmpty().forEach { (v, label) ->
                put(JSONObject().put("v", v).put("label", label))
            }
        })
        out.put("ttsRate", p.ttsRate.toDouble())
        out.put("captionSize", p.captionSize.toDouble())

        // Rounds 6-42 additions, same Prefs the native SetupPanel writes:
        // the speech rate, pitch, mood presets, sentence pause, barge-in,
        // ambient volume, and the timer volume.
        out.put("ttsRateSystem", p.ttsRateSystem.toDouble())
        out.put("ttsPitch", p.ttsPitch.toDouble())
        out.put("voiceMood", VoiceMood.match(p.ttsRateSystem, p.ttsPitch)?.name ?: "CUSTOM")
        out.put("voiceMoodOptions", options(listOf("CUSTOM" to "カスタム") + VoiceMood.entries.map { it.name to it.label }))
        out.put("ttsSentencePauseMs", p.ttsSentencePauseMs)
        out.put("bargeIn", p.bargeIn)
        out.put("ttsAutoVolume", p.ttsAutoVolume)
        out.put("timerVolume", p.timerVolume.toDouble())
        out.put("timerCountdownVoice", p.timerCountdownVoice)

        // Still.
        val stillUntil = GadgetState.stillUntil.value
        val stillOn = stillUntil > System.currentTimeMillis()
        out.put("stillOn", stillOn)
        out.put("stillText", when {
            !stillOn -> ""
            stillUntil == Long.MAX_VALUE -> "オフにするまで静止しています。（反応・会話・ゲーム・訪問では動きます）"
            else -> "${SimpleDateFormat("H:mm", Locale.JAPANESE).format(Date(stillUntil))} まで静止しています。（反応・会話・ゲーム・訪問では動きます）"
        })

        // Blob energy / sounds.
        out.put("blobEnergy", p.blobEnergy.toDouble())
        out.put("blobSounds", p.blobSounds)

        // Wake word.
        out.put("wakeSensitivity", p.wakeSensitivity.name)
        out.put("wakeSensitivities", options(WakeWord.Sensitivity.entries.map { it.name to it.label }))
        out.put("wakeEnabled", p.wakeWordEnabled)
        out.put("micOff", p.micOff)
        out.put("wakePhrase", p.wakePhrase)
        out.put("wakePhrase2", p.wakePhrase2)
        out.put("wakeLowMemory", p.wakeLowMemory)
        out.put("wakeAutoSensitivity", p.wakeAutoSensitivity)
        out.put("wakeModel", svc()?.wakeModelPresent() == true)
        // Wake-model download started from this page (see runAction):
        // the page polls these to draw its two-line progress display.
        out.put("wakeModelDownloading", wakeDownload.active)
        out.put("wakeModelProgress", wakeDownload.progress)
        out.put("wakeModelDetail", wakeDownload.detail)
        out.put("wakeModelMessage", wakeDownload.takeMessage() ?: "")
        out.put("senseVoiceModel", svc()?.senseVoiceModelPresent() == true)
        // SenseVoice-model download started from this page (see
        // runAction): the page polls these for its two-line progress.
        out.put("senseVoiceDownloading", senseVoiceDownload.active)
        out.put("senseVoiceProgress", senseVoiceDownload.progress)
        out.put("senseVoiceDetail", senseVoiceDownload.detail)
        out.put("senseVoiceMessage", senseVoiceDownload.takeMessage() ?: "")
        // On-device transcription on/off (off = speed priority: notes
        // go as audio). Same device-local Prefs the native SetupPanel
        // writes; see Prefs.transcribeOnDevice.
        out.put("transcribeOnDevice", p.transcribeOnDevice)
        // Reduce screen-transition animations (round-3
        // lightweighting): same device-local Prefs the native
        // SetupPanel writes; see Prefs.reduceAnimations.
        out.put("reduceAnimations", p.reduceAnimations)
        // Why the wake listener is or isn't running ("" while listening),
        // for the status line next to the model controls above.
        val wakeStatus = GadgetState.wakeListener.value
        out.put("wakeListening", wakeStatus.state == WakeListenerState.LISTENING)
        out.put("wakeListenText", wakeStatus.text)
        val presets = listOf("ねえ ミューズ", "ミューズ", "ねえ ${GadgetState.museName.value.lowercase()}").distinct()
        out.put("wakePresets", JSONArray(presets))

        // Behaviour toggles.
        out.put("speakReplies", p.speakReplies)
        out.put("comeToFront", p.comeToFront)
        out.put("autoBrightness", p.autoBrightness)
        // Screen brightness: "system" (default — the device's own
        // brightness, adaptive included), "auto" (the app's room
        // sensor) or "manual" (the slider level below, in percent).
        out.put("brightnessMode", p.brightnessMode)
        out.put("brightnessModes", options(listOf("system" to "システムに任せる", "auto" to "部屋の明るさで自動", "manual" to "手動")))
        out.put("brightnessLevel", if (p.manualBrightness >= 0f) Math.round(p.manualBrightness * 100) else 50)
        // GitHub auto-update (Muse Home's own releases). Default on.
        out.put("autoUpdate", p.autoUpdateEnabled)
        out.put("guestOn", GadgetState.guestUntil.value > System.currentTimeMillis())
        out.put("laptopNotifications", p.laptopNotifications)
        val muted = p.laptopMutedApps
        out.put("laptopApps", JSONArray().apply {
            p.laptopKnownApps.sorted().forEach { app ->
                put(JSONObject().put("name", app).put("on", app !in muted))
            }
        })
        out.put("returnToFront", p.returnToFront)
        out.put("followUp", p.followUp)
        out.put("showMuseInitiated", p.showMuseInitiated)
        out.put("showServerPill", p.showServerPill)
        out.put("showGadgetAlerts", p.showGadgetAlerts)

        // Weather location.
        out.put("weatherLat", "%.4f".format(p.weatherLat))
        out.put("weatherLon", "%.4f".format(p.weatherLon))
        // Whether the muse-side location was ever chosen (the dashboard
        // page adopts it into its own store only then; see weatherIsSet).
        out.put("weatherSet", p.weatherIsSet)

        // Update / backup.
        out.put("hubHost", runCatching { svc()?.hub?.host }.getOrNull() ?: com.rusty.museecho.integrations.Hub.DEFAULT_HOST)
        out.put("versionName", BuildConfig.VERSION_NAME)
        out.put("pendingUpdate", GadgetState.update.value?.versionName ?: "")
        out.put("lastBackupMs", runCatching { svc()?.chores?.lastBackupMs() }.getOrNull() ?: 0L)
        // Scheduled auto-export (the folder itself is picked natively).
        out.put("autoExportFreq", p.autoExportFreq.name)
        out.put("autoExportFreqOptions", options(AutoExportFreq.entries.map { it.name to it.label }))
        out.put("autoExportLastMs", p.autoExportLastMs)
        out.put("autoExportFolderSet", p.autoExportTreeUri.isNotBlank())
        out.put("autoExportKeep", p.autoExportKeep)
        out.put("autoRestartWeekly", p.autoRestartWeekly)

        // Theme / background.
        out.put("theme", p.theme)
        out.put("themes", options(AppTheme.entries.map { it.name to it.label }))
        out.put("background", p.background)
        out.put("backgrounds", JSONArray().apply {
            AppBackground.entries.forEach {
                put(JSONObject().put("v", it.name).put("label", it.label).put("blurb", it.blurb))
            }
        })
        out.put("backgroundBlurb", AppBackground.of(p.background).blurb)

        // Pages (order + visibility).
        val order = HomePage.ordered(p.pageOrder)
        val hidden = p.pagesHidden
        out.put("pages", JSONArray().apply {
            order.forEach { pg ->
                put(
                    JSONObject().put("name", pg.name)
                        .put("label", if (pg == HomePage.BLOB) GadgetState.BlobCalled() else pg.label)
                        .put("hidden", pg.name in hidden),
                )
            }
        })

        // Home & room toggles.
        out.put("roomSense", p.roomSense)
        out.put("blobRoom", p.blobRoom)
        out.put("blobFriend", p.blobFriend)
        out.put("laptopBreak", p.laptopBreak)
        out.put("warmEvenings", p.warmEvenings)
        out.put("dayNightLook", p.dayNightLook)
        out.put("ambience", p.ambience)
        out.put("weatherAccents", p.weatherAccents)
        out.put("uiSounds", p.uiSounds)
        out.put("thinkingCue", p.thinkingCue)
        out.put("errorCue", p.errorCue)
        out.put("pairingCue", p.pairingCue)
        out.put("bedtimeHint", p.bedtimeHint)

        // Wellness.
        out.put("wellnessWater", p.wellnessWater)
        out.put("wellnessStretch", p.wellnessStretch)
        out.put("wellnessEyes", p.wellnessEyes)
        out.put("wellnessStart", p.wellnessStart)
        out.put("wellnessEnd", p.wellnessEnd)

        // Night scene.
        out.put("nightScene", p.nightScene)
        out.put("nightScenes", JSONArray().apply {
            NightScene.entries.forEach {
                put(
                    JSONObject().put("v", it.name).put("label", it.label)
                        .put("blurb", it.blurb.replace("{name}", GadgetState.BlobCalled())),
                )
            }
        })
        out.put("nightBlurb", NightScene.of(p.nightScene).blurb.replace("{name}", GadgetState.BlobCalled()))

        // Quiet hours.
        out.put("quietEnabled", p.quietEnabled)
        out.put("quietStart", p.quietStart)
        out.put("quietEnd", p.quietEnd)
        out.put("quietStartWeekend", p.quietStartWeekend)
        out.put("quietEndWeekend", p.quietEndWeekend)
        out.put("quietDim", p.quietDim)
        out.put("nightOffMin", p.nightOffMin)

        // Log (newest first, like the native panel's right column).
        out.put("log", JSONArray(GadgetState.log.value.asReversed().take(80)))

        // Result of a long-running action (update install / restore).
        val msg = pendingActionMessage
        if (msg.isNotEmpty()) {
            out.put("actionMessage", msg)
            pendingActionMessage = ""
        } else {
            out.put("actionMessage", "")
        }
        // Result of the pairing-info export (one-shot, like actionMessage).
        out.put("pairingExportMessage", PairingActions.takeExportMessage())
        return out.toString()
    }

    /**
     * ALL muse settings as one JSON object (round-7 lightweighting,
     * item 17): the batched read the embedded muse settings panel
     * opens with. It is the same payload as [getSettingsJson] —
     * that method already built the whole object in one call; this
     * name states the contract the page should rely on, so the
     * panel-open path makes ONE bridge call instead of any per-key
     * reads. (Writes stay per-key through [setSetting]: they are
     * user edits, not reads.)
     */
    fun getAllSettingsJson(): String = getSettingsJson()

    /**
     * The mic-off state alone, for the dashboard home's mic button.
     * (A full [getSettingsJson] read consumes one-shot messages meant
     * for the settings tab, so the button polls this instead.)
     */
    fun micOff(): Boolean = prefs().micOff

    private fun options(pairs: List<Pair<String, String>>): JSONArray = JSONArray().apply {
        pairs.forEach { (v, label) -> put(JSONObject().put("v", v).put("label", label)) }
    }

    // -- set ------------------------------------------------------------------

    /** Writes one setting; returns a message for the page ("" = silent success). */
    fun setSetting(key: String, value: String): String {
        val p = prefs()
        fun b() = value == "1" || value == "true"
        when (key) {
            // Toggles stored straight in Prefs.
            "speakReplies" -> p.speakReplies = b()
            "comeToFront" -> p.comeToFront = b()
            "autoBrightness" -> p.autoBrightness = b()
            "brightnessMode" -> p.brightnessMode = value
            // The slider (percent, 5-100). Writing a level switches the
            // mode to manual via the Prefs setter, like the panels do.
            "brightnessLevel" -> value.toIntOrNull()?.let { p.manualBrightness = it.coerceIn(5, 100) / 100f }
            "autoUpdate" -> p.autoUpdateEnabled = b()
            "returnToFront" -> p.returnToFront = b()
            "followUp" -> p.followUp = b()
            "showMuseInitiated" -> p.showMuseInitiated = b()
            "showGadgetAlerts" -> p.showGadgetAlerts = b()
            "laptopNotifications" -> p.laptopNotifications = b()
            "blobSounds" -> p.blobSounds = b()
            "roomSense" -> p.roomSense = b()
            "blobFriend" -> p.blobFriend = b()
            "laptopBreak" -> p.laptopBreak = b()
            "uiSounds" -> p.uiSounds = b()
            "thinkingCue" -> p.thinkingCue = b()
            "errorCue" -> p.errorCue = b()
            "pairingCue" -> p.pairingCue = b()
            "bedtimeHint" -> p.bedtimeHint = b()
            "wellnessWater" -> p.wellnessWater = b()
            "wellnessStretch" -> p.wellnessStretch = b()
            "wellnessEyes" -> p.wellnessEyes = b()
            "quietEnabled" -> { p.quietEnabled = b(); svc()?.refreshQuiet() }
            "quietDim" -> p.quietDim = b()
            // Toggles that also poke live state, mirroring SetupPanel.
            "showServerPill" -> { p.showServerPill = b(); WatchState.setServerPill(b()) }
            // The dashboard home's mic button: same write the native
            // panels make (Prefs + live wake-word re-apply via the
            // service's setMicOff).
            "micOff" -> {
                val s = svc()
                if (s != null) s.setMicOff(b()) else { p.micOff = b(); GadgetState.setMicOff(b()) }
            }
            // On-device transcription on/off for THIS device (off =
            // speed priority). Plain Prefs write, like the native
            // panel's toggle; the next voice turn reads it.
            "transcribeOnDevice" -> p.transcribeOnDevice = b()
            // Reduce animations: Prefs + the live state mirror the
            // native screens read (same pair the native panel writes).
            "reduceAnimations" -> { p.reduceAnimations = b(); GadgetState.setReduceAnimations(b()) }
            "blobRoom" -> { p.blobRoom = b(); runCatching { svc()?.life?.loadRoom() } }
            "warmEvenings" -> { p.warmEvenings = b(); if (!b()) GadgetState.setWarmth(0f) }
            "dayNightLook" -> { p.dayNightLook = b(); GadgetState.setLooks(p); if (!b()) Palette.lift = 0.5f }
            "ambience" -> { p.ambience = b(); GadgetState.setLooks(p) }
            "weatherAccents" -> { p.weatherAccents = b(); GadgetState.setLooks(p) }
            "guestMode" -> svc()?.setGuestMode(value.toIntOrNull() ?: 0)
            // Choices.
            "clockFace" -> { GadgetState.setClockFace(value); p.clockFace = value }
            "frameClock" -> { GadgetState.setFrameClock(value); p.frameClock = value }
            "frameDelayMin" -> p.frameDelayMin = value.toIntOrNull() ?: p.frameDelayMin
            "nightOffMin" -> p.nightOffMin = value.toIntOrNull() ?: p.nightOffMin
            "wellnessStart" -> p.wellnessStart = value.toIntOrNull() ?: p.wellnessStart
            "wellnessEnd" -> p.wellnessEnd = value.toIntOrNull() ?: p.wellnessEnd
            "voiceLevel" -> p.voiceLevel = "SYSTEM"
            "ttsEngine" -> p.ttsEngine = TtsEngineChoice.fromName(value)
            "autoExportFreq" -> p.autoExportFreq = AutoExportFreq.fromName(value)
            "ttsVoice" -> { p.ttsVoice = value; svc()?.applySpeakerVoice() }
            "ttsRate" -> p.ttsRate = value.toFloatOrNull() ?: p.ttsRate
            "ttsRateSystem" -> p.ttsRateSystem = value.toFloatOrNull() ?: p.ttsRateSystem
            "ttsPitch" -> { p.ttsPitch = value.toFloatOrNull() ?: p.ttsPitch; svc()?.applySpeakerVoice() }
            "voiceMood" -> {
                VoiceMood.entries.firstOrNull { it.name == value }?.let { mood ->
                    p.ttsRateSystem = mood.rate
                    p.ttsPitch = mood.pitch
                    svc()?.applySpeakerVoice()
                }
            }
            "ttsSentencePauseMs" -> p.ttsSentencePauseMs = value.toIntOrNull() ?: p.ttsSentencePauseMs
            "bargeIn" -> p.bargeIn = b()
            "ttsAutoVolume" -> p.ttsAutoVolume = b()
            "timerVolume" -> p.timerVolume = value.toFloatOrNull() ?: p.timerVolume
            "timerCountdownVoice" -> p.timerCountdownVoice = b()
            "wakePhrase2" -> { p.wakePhrase2 = value; svc()?.applyWakeWord() }
            "wakeLowMemory" -> { p.wakeLowMemory = b(); svc()?.applyWakeWord() }
            "wakeAutoSensitivity" -> p.wakeAutoSensitivity = b()
            "autoExportKeep" -> p.autoExportKeep = value.toIntOrNull() ?: p.autoExportKeep
            "autoRestartWeekly" -> p.autoRestartWeekly = b()
            "captionSize" -> {
                val f = value.toFloatOrNull() ?: return ""
                p.captionSize = f
                GadgetState.setCaptionScale(f)
            }
            "stillMin" -> svc()?.setStill(value.toIntOrNull() ?: 0)
            "blobEnergy" -> {
                val f = value.toFloatOrNull() ?: return ""
                GadgetState.setBlobEnergy(f)
                p.blobEnergy = f
            }
            "wakeSensitivity" -> {
                val s = runCatching { WakeWord.Sensitivity.valueOf(value) }.getOrNull() ?: return ""
                svc()?.setWakeSensitivity(s)
            }
            "theme" -> { GadgetState.setTheme(value); p.theme = value }
            "background" -> { GadgetState.setBackground(value); p.background = value }
            "nightScene" -> { GadgetState.setNightScene(value); p.nightScene = value }
            // Wake word (returns the service's message, e.g. mic permission).
            "wakeEnabled" -> return setWakeWord(b(), p.wakePhrase) ?: ""
            "wakePhrase" -> return setWakeWord(p.wakeWordEnabled, value) ?: ""
            // Text / grouped saves.
            "token" -> return saveToken(value.trim()) ?: "保存しました"
            "museName" -> {
                val name = value.trim()
                if (name.isBlank()) return ""
                p.museName = name
                GadgetState.setMuseName(name)
                return "保存しました"
            }
            "blobName" -> {
                p.blobName = value
                GadgetState.setBlobName(p.blobName)
                return "保存しました"
            }
            "hubHost" -> {
                runCatching { svc()?.hub?.host = value.trim() }
                // Hub.host is backed by this SharedPreferences entry; write it
                // directly too so the value survives even if the service is down.
                runCatching {
                    context.getSharedPreferences("museecho", Context.MODE_PRIVATE)
                        .edit().putString("hub_host", value.trim()).apply()
                }
                return "保存しました"
            }
            "laptop" -> {
                val o = runCatching { JSONObject(value) }.getOrNull() ?: return ""
                val laptop = runCatching { svc()?.laptop }.getOrNull() ?: return "サービスが動いていません"
                val host = o.optString("host", "")
                val token = o.optString("token", "")
                if (host.isNotBlank()) laptop.host = host
                if (token.isNotBlank()) laptop.token = token
                return "保存しました"
            }
            "laptopApp" -> {
                val o = runCatching { JSONObject(value) }.getOrNull() ?: return ""
                val app = o.optString("app", "")
                if (app.isNotEmpty()) {
                    p.laptopMutedApps = if (o.optBoolean("on", true)) p.laptopMutedApps - app else p.laptopMutedApps + app
                }
            }
            "quickActions" -> {
                val arr = runCatching { JSONArray(value) }.getOrNull() ?: return ""
                val list = (0 until arr.length()).map { i ->
                    val o = arr.optJSONObject(i) ?: JSONObject()
                    QuickAction(o.optString("label", "").take(18), o.optString("prompt", "").take(500))
                }
                runCatching { svc()?.quickActions?.set(list) }
                return "保存しました"
            }
            "weather" -> {
                val o = runCatching { JSONObject(value) }.getOrNull() ?: return ""
                val la = o.optString("lat", "").trim().toDoubleOrNull()
                val lo = o.optString("lon", "").trim().toDoubleOrNull()
                if (la == null || lo == null || la !in -90.0..90.0 || lo !in -180.0..180.0) {
                    return "小数で入力してください。例: 35.6812 と 139.7671"
                }
                p.weatherLat = la
                p.weatherLon = lo
                svc()?.reloadWeather()
                return "保存しました"
            }
            "quietTimes" -> {
                val o = runCatching { JSONObject(value) }.getOrNull() ?: return ""
                val s1 = QuietHours.parse(o.optString("start", ""))
                val e1 = QuietHours.parse(o.optString("end", ""))
                if (s1 == null || e1 == null) return "22:00 のような24時間表記で入力してください"
                // Weekend window: blank clears it (falls back to the weekday
                // window); a non-blank value must parse, like the native panel.
                val swText = o.optString("startWeekend", "")
                val ewText = o.optString("endWeekend", "")
                val s2 = if (swText.isBlank()) null else QuietHours.parse(swText)
                val e2 = if (ewText.isBlank()) null else QuietHours.parse(ewText)
                if ((swText.isNotBlank() && s2 == null) || (ewText.isNotBlank() && e2 == null)) {
                    return "22:00 のような24時間表記で入力してください"
                }
                p.quietStart = "%02d:%02d".format(s1.hour, s1.minute)
                p.quietEnd = "%02d:%02d".format(e1.hour, e1.minute)
                if (o.has("startWeekend")) p.quietStartWeekend = s2?.let { "%02d:%02d".format(it.hour, it.minute) } ?: ""
                if (o.has("endWeekend")) p.quietEndWeekend = e2?.let { "%02d:%02d".format(it.hour, it.minute) } ?: ""
                svc()?.refreshQuiet()
                return "保存しました"
            }
            "pageMove" -> {
                val o = runCatching { JSONObject(value) }.getOrNull() ?: return ""
                val name = o.optString("name", "")
                val dir = o.optInt("dir", 0)
                val order = HomePage.ordered(p.pageOrder).toMutableList()
                val i = order.indexOfFirst { it.name == name }
                val j = i + dir
                if (i >= 0 && j in order.indices) {
                    order.add(j, order.removeAt(i))
                    p.pageOrder = order.map { it.name }
                    GadgetState.setPages(p.pageOrder, p.pagesHidden)
                }
            }
            "pageHidden" -> {
                val o = runCatching { JSONObject(value) }.getOrNull() ?: return ""
                val name = o.optString("name", "")
                if (name.isNotEmpty()) {
                    p.pagesHidden = if (o.optBoolean("hidden", false)) p.pagesHidden + name else p.pagesHidden - name
                    GadgetState.setPages(p.pageOrder, p.pagesHidden)
                }
            }
            else -> return ""
        }
        return ""
    }

    // -- actions --------------------------------------------------------------

    /** Runs an action; returns a message for the page ("" = none). */
    fun runAction(action: String, arg: String): String {
        when (action) {
            "openTokenPage" -> {
                runCatching {
                    appContext.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://gadgets.muse.ai"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                return ""
            }
            "pair" -> { GadgetService.start(appContext, GadgetService.ACTION_PAIR); return "" }
            "cancelPair" -> { GadgetService.start(appContext, GadgetService.ACTION_STOP_PAIR); return "" }
            "reconnect" -> { GadgetService.start(appContext, GadgetService.ACTION_RECONNECT); return "" }
            "unpair" -> { svc()?.unpair(); return "" }
            "pinToHome" -> return pinToHomeScreen()
            "testSpeak" -> {
                val s = svc() ?: return "サービスが動いていません"
                return s.testSpeak() ?: ""
            }
            "downloadWakeModel" -> return startWakeModelDownload()
            "cancelWakeModel" -> { wakeDownloadControl?.cancel(); return "" }
            "downloadSenseVoice" -> return startSenseVoiceDownload()
            "cancelSenseVoice" -> { senseVoiceDownloadControl?.cancel(); return "" }
            // Pairing hand-off: the dialogs and the export's folder
            // picker are native (PairingActions, hosted by
            // IntegratedRoot); the guards are the native panel's own.
            "exportPairing" -> {
                if (PairingExport.stateFiles(appContext.filesDir).isEmpty()) {
                    return "まだ書き出すペアリング情報がありません。先にこの端末でペアリングしてください。"
                }
                PairingActions.requestExport()
                return "書き出し先のフォルダを選んでください"
            }
            "qrSendPairing" -> {
                if (PairingExport.stateFiles(appContext.filesDir).isEmpty()) {
                    return "まだ送るペアリング情報がありません。先にこの端末でペアリングしてください。"
                }
                PairingActions.openQrSend()
                return ""
            }
            "qrReceivePairing" -> { PairingActions.openQrReceive(); return "" }
            "checkUpdate" -> return runBlocking { svc()?.checkForUpdate() ?: "動いていません" }
            "backupNow" -> {
                val s = svc() ?: return "サービスが動いていません"
                return runBlocking { runCatching { s.chores.backupNow() }.getOrNull() ?: "バックアップしました。" }
            }
            "syncPhotos" -> {
                val n = runBlocking { runCatching { svc()?.chores?.syncPhotos() }.getOrNull() ?: 0 }
                return if (n == 0) "最新です。" else "${n}枚追加しました。"
            }
            "installUpdate" -> {
                val s = svc() ?: return "動いていません"
                s.installUpdate { pendingActionMessage = it }
                return "ダウンロード中…"
            }
            "restoreBackup" -> {
                val s = svc() ?: return "サービスが動いていません"
                s.restoreFromBackup { pendingActionMessage = it }
                return "復元中…"
            }
            else -> return ""
        }
    }

    /**
     * Starts the wake-model download on a background scope and returns
     * at once; progress and the result are polled back through
     * getSettingsJson (wakeModelDownloading / wakeModelProgress /
     * wakeModelDetail / wakeModelMessage). Same transfer the native
     * SetupPanel row runs, including the service hand-off on success.
     */
    private fun startWakeModelDownload(): String {
        if (wakeDownload.active) return "ダウンロード中です"
        val control = DownloadControl()
        wakeDownloadControl = control
        wakeDownload.begin()
        bridgeScope.launch {
            val problem = runCatching {
                WakeModel.download(
                    appContext, control,
                    onProgress = { p -> wakeDownload.onProgress(p) },
                    onDetail = { d -> wakeDownload.onDetail(d) },
                )
            }.getOrElse { it.message ?: "ダウンロードに失敗しました" }
            if (problem == null) svc()?.onWakeModelDownloaded()
            wakeDownload.finish(problem)
        }
        return "ダウンロードを始めました"
    }

    /**
     * Starts the SenseVoice-model download on the bridge scope and
     * returns at once; progress and the result are polled back through
     * getSettingsJson (senseVoiceDownloading / senseVoiceProgress /
     * senseVoiceDetail / senseVoiceMessage). Same transfer the native
     * SetupPanel row runs.
     */
    private fun startSenseVoiceDownload(): String {
        if (senseVoiceDownload.active) return "ダウンロード中です"
        val control = DownloadControl()
        senseVoiceDownloadControl = control
        senseVoiceDownload.begin()
        bridgeScope.launch {
            val problem = runCatching {
                SenseVoiceModel.download(
                    appContext, control,
                    onProgress = { p -> senseVoiceDownload.onProgress(p) },
                    onDetail = { d -> senseVoiceDownload.onDetail(d) },
                )
            }.getOrElse { it.message ?: "ダウンロードに失敗しました" }
            senseVoiceDownload.finish(problem)
            // A finished download leaves a ready recogniser behind, so
            // the first note after it doesn't pay the model load.
            if (problem == null) svc()?.preloadSenseVoice()
        }
        return "ダウンロードを始めました"
    }

    /** Same behaviour as MainActivity's UiActions.pinToHomeScreen. */
    private fun pinToHomeScreen(): String {
        if (!androidx.core.content.pm.ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) {
            return "ホーム画面アプリがショートカット追加に対応していません。アプリ一覧から Muse Echo を探してください。"
        }
        val info = androidx.core.content.pm.ShortcutInfoCompat.Builder(appContext, "open-museecho")
            .setShortLabel("Muse Echo")
            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(appContext, com.rusty.museecho.R.mipmap.ic_launcher))
            .setIntent(Intent(appContext, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
            .build()
        androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(appContext, info, null)
        return "ホーム画面に Muse Echo の追加をお願いしました。そちらで確認してください。"
    }
}
