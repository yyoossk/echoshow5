package com.rusty.museecho.update

import android.content.Context

/**
 * The one muse-echo-era preference the dashboard still needs: the
 * GitHub auto-update switch. Read from the same SharedPreferences
 * file ("museecho") and key ("github_auto_update", default on) the
 * removed gadget Prefs used, so an existing install keeps the choice
 * it had before the muse-echo removal.
 */
object UpdatePrefs {
    fun autoUpdateEnabled(context: Context): Boolean =
        context.getSharedPreferences("museecho", Context.MODE_PRIVATE)
            .getBoolean("github_auto_update", true)
}
