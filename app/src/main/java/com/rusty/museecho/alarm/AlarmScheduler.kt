package com.rusty.museecho.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Books the single next alarm occurrence with AlarmManager. Only one
 * PendingIntent is ever outstanding: every reschedule cancels the
 * previous booking first, so a settings change, a firing, a reboot
 * and an app update all converge on the same one next occurrence.
 */
object AlarmScheduler {
    private const val REQUEST_CODE = 4213

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Cancel any pending alarm and set the next enabled occurrence, if any. */
    fun reschedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context)
        runCatching { am.cancel(pi) }
        val next = AlarmStore.load(context).nextOccurrence(LocalDateTime.now()) ?: return
        val atMs = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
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
}
