package com.rusty.museecho.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rusty.museecho.MainActivity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The alarm fired: book the next occurrence first (so a crash later
 * in this receiver can never lose the schedule), then start the
 * sound and bring the app forward — MainActivity pushes the ringing
 * overlay into the dashboard page from [AlarmRingState].
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // A snooze firing (round 76) rings exactly like a weekly
        // one but must NOT reschedule: the weekly booking is a
        // separate slot and stays exactly as it was. Weekly (and
        // legacy no-action) firings rebook the next occurrence
        // first, as before.
        if (intent.action != AlarmScheduler.ACTION_SNOOZE) {
            AlarmScheduler.reschedule(context)
        }
        val label = LocalDateTime.now().format(DateTimeFormatter.ofPattern("H:mm"))
        AlarmRingState.start(label)
        AlarmSound.start(context)
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
    }
}
