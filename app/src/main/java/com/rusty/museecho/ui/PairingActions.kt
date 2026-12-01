package com.rusty.museecho.ui

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Requests from the dashboard page's muse settings (flipped by
 * MuseSettingsBridge) for the pairing hand-off UI that only exists
 * natively: the QR receive/send dialogs (PairingQrUi) and the
 * pairing-info export's folder picker. IntegratedRoot hosts all three
 * and reports the export's result back through [exportMessage], which
 * the bridge hands to the page once (see [takeExportMessage]).
 */
object PairingActions {

    /** The QR receive dialog should be showing. */
    val qrReceiveOpen = MutableStateFlow(false)

    /** The QR send scanner dialog should be showing. */
    val qrSendOpen = MutableStateFlow(false)

    /** The export folder picker should be launched (host clears this). */
    val exportRequested = MutableStateFlow(false)

    private val exportMessage = MutableStateFlow("")

    fun openQrReceive() {
        qrReceiveOpen.value = true
    }

    fun closeQrReceive() {
        qrReceiveOpen.value = false
    }

    fun openQrSend() {
        qrSendOpen.value = true
    }

    fun closeQrSend() {
        qrSendOpen.value = false
    }

    fun requestExport() {
        exportMessage.value = ""
        exportRequested.value = true
    }

    fun exportPickerDone() {
        exportRequested.value = false
    }

    fun setExportMessage(message: String) {
        exportMessage.value = message
    }

    /** The export's result line for the page, handed out exactly once. */
    fun takeExportMessage(): String {
        val m = exportMessage.value
        exportMessage.value = ""
        return m
    }
}
