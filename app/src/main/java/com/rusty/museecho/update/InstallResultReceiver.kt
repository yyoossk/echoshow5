package com.rusty.museecho.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log

/**
 * Android reports install progress here; "pending user action" means
 * show its confirmation screen. Used by [GithubUpdater.install] (it
 * lived in the removed echo-hub client before the muse-echo removal;
 * the GitHub updater is now its only user).
 */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Log.i(TAG, "アップデートをインストールしました")
            else -> Log.w(
                TAG,
                "アップデートはインストールされませんでした: " +
                    (intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "キャンセルされました"),
            )
        }
    }

    private companion object {
        const val TAG = "InstallResult"
    }
}
