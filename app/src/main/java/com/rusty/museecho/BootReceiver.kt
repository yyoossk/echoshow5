package com.rusty.museecho

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rusty.museecho.alarm.AlarmScheduler

/**
 * Rebooks the weekly alarm after a reboot and after the app itself
 * is updated (an update clears AlarmManager bookings). Nothing else
 * needs to come back at boot: Echo Dashboard is dashboard-only now, and
 * the dashboard starts when the user opens the app.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            AlarmScheduler.reschedule(context)
        }
    }
}
