package com.rusty.museecho.gadget

/**
 * State of a wake-model download started from the dashboard page's muse
 * settings (through MuseSettingsBridge), kept as pure logic so the
 * page's polling contract can be unit-tested. The bridge runs the
 * transfer and reports into this holder; the settings JSON the page
 * polls reads it back out.
 *
 * Lifecycle: [begin], then any number of [onProgress] / [onDetail]
 * reports, then [finish] with the download's problem string (null =
 * success, [DownloadControl.CANCELLED_MESSAGE] = cancelled). The result
 * message is one-shot: [takeMessage] hands it out exactly once, so a
 * page that polls every few seconds shows it a single time.
 */
class WakeModelDownloadState(
    private val successMessage: String = SUCCESS_MESSAGE,
) {

    @Volatile
    var active: Boolean = false
        private set

    /** Percent downloaded, 0-100; -1 while no download is running. */
    @Volatile
    var progress: Int = -1
        private set

    /** Speed / time-remaining line for the current download. */
    @Volatile
    var detail: String = ""
        private set

    private var message: String? = null

    @Synchronized
    fun begin() {
        active = true
        progress = 0
        detail = ""
        message = null
    }

    fun onProgress(p: Int) {
        if (active) progress = p
    }

    fun onDetail(d: String) {
        if (active) detail = d
    }

    @Synchronized
    fun finish(problem: String?) {
        active = false
        progress = -1
        detail = ""
        message = problem ?: successMessage
    }

    /** The finished download's message, once; null when there is none. */
    @Synchronized
    fun takeMessage(): String? {
        val m = message
        message = null
        return m
    }

    companion object {
        const val SUCCESS_MESSAGE = "モデルをダウンロードしました。ウェイクワードが使えます。"
    }
}
