package com.rusty.museecho.alarm

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Whether the alarm is ringing right now, and the "H:mm" label the
 * page's ringing overlay shows. MainActivity collects [ringing] and
 * pushes the overlay into the dashboard page; the page's stop button
 * comes back through [AlarmBridge.stopRinging].
 */
object AlarmRingState {
    val ringing = MutableStateFlow(false)

    @Volatile
    var label: String = ""
        private set

    fun start(label: String) {
        this.label = label
        ringing.value = true
    }

    fun stop() {
        ringing.value = false
    }
}
