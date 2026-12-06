package com.rusty.museecho.alarm

import android.content.Context
import android.webkit.JavascriptInterface
import com.rusty.museecho.dashboard.UploadServer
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
        // とめる is the end of this firing: a snooze still pending
        // from an earlier press is dropped too (round 76).
        AlarmScheduler.cancelSnooze(appContext)
    }

    // ---- Round 76: alarm sound choice ----

    /**
     * The picker list: the music files the app has loaded, as
     * {"sounds":[{"id":file name,"name":display name}]} — the same
     * files and names the music screen shows.
     */
    @JavascriptInterface
    fun getAlarmSounds(): String {
        val sounds = JSONArray()
        AlarmSoundFiles.list(appContext).forEach { e ->
            sounds.put(JSONObject().put("id", e.id).put("name", e.name))
        }
        return JSONObject().put("sounds", sounds).toString()
    }

    /**
     * The current selection: {"kind":"ring"} for the default
     * ringtone behaviour, or {"kind":"file","id","name","exists"}
     * for a chosen music file (exists=false when the file has
     * since vanished — the fire-time fallback covers it).
     */
    @JavascriptInterface
    fun getAlarmSoundSel(): String {
        val id = AlarmStore.loadSoundFileId(appContext)
            ?: return JSONObject().put("kind", "ring").put("id", "")
                .put("name", "").put("exists", false).toString()
        val file = AlarmSoundFiles.playable(appContext, id)
        return JSONObject().put("kind", "file").put("id", id)
            .put("name", UploadServer.displayName(id))
            .put("exists", file != null).toString()
    }

    /** kind "file" + a listed id selects that file; anything else selects the ringtone. */
    @JavascriptInterface
    fun setAlarmSound(kind: String, id: String) {
        if (kind == "file" && AlarmSoundFiles.playable(appContext, id) != null) {
            AlarmStore.saveSoundFileId(appContext, id)
        } else {
            AlarmStore.saveSoundFileId(appContext, null)
        }
    }

    // ---- Round 76: snooze ----

    /** The global snooze interval in minutes (5-minute steps, default 10). */
    @JavascriptInterface
    fun getSnoozeMinutes(): Int = AlarmStore.loadSnoozeMinutes(appContext)

    @JavascriptInterface
    fun setSnoozeMinutes(minutes: Int) {
        AlarmStore.saveSnoozeMinutes(appContext, minutes)
    }

    /**
     * The ringing overlay's スヌーズ button: silence this firing
     * and book the one snooze firing, the stored interval from
     * now. The weekly booking is untouched. Pressing it again on
     * the snoozed firing simply re-books from that moment.
     */
    @JavascriptInterface
    fun snooze() {
        AlarmSound.stop()
        AlarmRingState.stop()
        AlarmScheduler.scheduleSnooze(appContext)
    }
}
