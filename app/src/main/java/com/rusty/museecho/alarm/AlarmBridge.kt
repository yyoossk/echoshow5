package com.rusty.museecho.alarm

import android.content.Context
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject

/**
 * The dashboard page's alarm bridge (`window.AlarmBridge`): the
 * native side owns the weekly schedule — the page reads it whole
 * ([getAlarmState]) and writes one weekday at a time ([setDay]).
 * Every write persists and reschedules immediately. A named public
 * class — an anonymous @JavascriptInterface class is invisible to JS.
 */
class AlarmBridge(context: Context) {
    private val appContext: Context = context.applicationContext

    /** The whole week as JSON: {"days":[{"on":bool,"hour":int,"minute":int} ×7]}, index 0 = Monday. */
    @JavascriptInterface
    fun getAlarmState(): String {
        val days = JSONArray()
        AlarmStore.load(appContext).days.forEach { d ->
            days.put(
                JSONObject()
                    .put("on", d.enabled)
                    .put("hour", d.hour)
                    .put("minute", d.minute),
            )
        }
        return JSONObject().put("days", days).toString()
    }

    /** One weekday edited in the page: persist it and rebook the next occurrence. */
    @JavascriptInterface
    fun setDay(index: Int, enabled: Boolean, hour: Int, minute: Int) {
        if (index !in 0..6) return
        AlarmStore.saveDay(appContext, index, AlarmDay(enabled, hour, minute))
        AlarmScheduler.reschedule(appContext)
    }

    /**
     * The editor's registered times as JSON: {"times":[minutes of
     * day, sorted]}. Reading seeds the set from the week's times on
     * first use (see [AlarmStore.loadPresets]).
     */
    @JavascriptInterface
    fun getAlarmPresets(): String {
        val times = JSONArray()
        AlarmStore.loadPresets(appContext).forEach { times.put(it) }
        return JSONObject().put("times", times).toString()
    }

    /** The editor's register button also files the time as a preset. */
    @JavascriptInterface
    fun addAlarmPreset(hour: Int, minute: Int) {
        AlarmStore.addPreset(appContext, hour, minute)
    }

    /**
     * The preset list's delete: removes the preset only. No
     * weekday's already-set time changes, and nothing reschedules.
     */
    @JavascriptInterface
    fun removeAlarmPreset(hour: Int, minute: Int) {
        AlarmStore.removePreset(appContext, hour, minute)
    }

    /** The ringing overlay's stop button: silence the sound and drop the overlay state. */
    @JavascriptInterface
    fun stopRinging() {
        AlarmSound.stop()
        AlarmRingState.stop()
    }
}
