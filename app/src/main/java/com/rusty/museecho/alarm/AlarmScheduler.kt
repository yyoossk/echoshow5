package com.rusty.museecho.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Books the single next weekly alarm occurrence with AlarmManager.
 * Only one weekly PendingIntent is ever outstanding: every
 * reschedule cancels the previous booking first, so a settings
 * change, a firing, a reboot and an app update all converge on the
 * same one next occurrence.
 *
 * Round 76 adds a SECOND, independent booking: the snooze one-shot
 * (its own request code and intent action). Booking, firing or
 * cancelling the snooze never touches the weekly booking, and the
 * weekly chain never touches the snooze.
 */
object AlarmScheduler {
    const val WEEKLY_REQUEST_CODE = 4213
    const val SNOOZE_REQUEST_CODE = 4214
    const val ACTION_WEEKLY = "com.rusty.museecho.ALARM_WEEKLY"
    const val ACTION_SNOOZE = "com.rusty.museecho.ALARM_SNOOZE"

    private fun pendingIntent(context: Context, requestCode: Int, action: String?): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
        if (action != null) intent.action = action
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun weeklyIntent(context: Context): PendingIntent =
        pendingIntent(context, WEEKLY_REQUEST_CODE, ACTION_WEEKLY)

    private fun snoozeIntent(context: Context): PendingIntent =
        pendingIntent(context, SNOOZE_REQUEST_CODE, ACTION_SNOOZE)

    private fun setExact(am: AlarmManager, atMs: Long, pi: PendingIntent) {
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) {
            runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi) }
                .onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi) }
        } else {
            // Android 12+ without the exact-alarm grant: still ring,
            // just at the system's nearest idle window.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    /** Cancel any pending weekly alarm and set the next enabled occurrence, if any. */
    fun reschedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = weeklyIntent(context)
        runCatching { am.cancel(pi) }
        // Bookings made before round 76 carried no intent action,
        // which is a different PendingIntent identity; cancel that
        // shape too so an upgrade cannot leave a stale twin behind.
        runCatching { am.cancel(pendingIntent(context, WEEKLY_REQUEST_CODE, null)) }
        val next = AlarmStore.load(context).nextOccurrence(LocalDateTime.now()) ?: return
        val atMs = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setExact(am, atMs, pi)
    }

    /**
     * Book the one snooze firing, the stored interval from now.
     * Re-booking replaces the previous snooze (the same
     * PendingIntent identity), so at most one snooze is ever
     * outstanding. The weekly booking is not read or changed.
     */
    fun scheduleSnooze(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val atMs = AlarmSnooze.atMs(
            System.currentTimeMillis(),
            AlarmStore.loadSnoozeMinutes(context)
        )
        setExact(am, atMs, snoozeIntent(context))
    }

    /** Drop a pending snooze (the user pressed とめる). */
    fun cancelSnooze(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(snoozeIntent(context)) }
    }
}
