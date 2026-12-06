package com.rusty.museecho.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rusty.museecho.BuildConfig
import com.rusty.museecho.update.GithubRelease
import com.rusty.museecho.update.GithubUpdater
import kotlinx.coroutines.launch

/** Process-level guard: a tag the user put off is not offered again this launch. */
private object UpdateGateState {
    var dismissedTag: String? = null
}

private enum class UpdateStage { NONE, OFFER, NEED_PERMISSION, DOWNLOADING, FAILED }

/** How often the gate re-checks after the launch check (the Echo runs for days). */
private const val UPDATE_RECHECK_MS = 6 * 60 * 60 * 1000L

/**
 * Echo Dashboard's GitHub auto-update prompt. Checks once when the app starts
 * and again every 6 hours while composed (composed at the integrated root,
 * so the offer can appear over the dashboard too). Only releases carrying
 * an EchoDashboard.apk asset are ever offered (see GithubReleasePicker).
 * Silent when offline, up to date, the check fails in any way, or the
 * auto-update setting is off.
 */
@Composable
fun GithubUpdateGate() {
    // On the Amazon Echo the auto-update feature is removed (user's
    // instruction, 2026-12-06): no automatic check ever runs and no
    // offer can appear. The manual check in Setup calls
    // GithubUpdater.checkDetailed() directly and is unaffected, on
    // every device.
    if (com.rusty.museecho.DeviceKind.isEchoDevice()) return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<GithubRelease?>(null) }
    var stage by remember { mutableStateOf(UpdateStage.NONE) }

    // One check attempt (round-9, item 15: only ever invoked on
    // validated connectivity — see UpdateConnectivity).
    suspend fun runCheck() {
        val found = GithubUpdater(ctx.applicationContext).check()
        if (found != null && stage == UpdateStage.NONE &&
            found.tag != UpdateGateState.dismissedTag &&
            found.tag != com.rusty.museecho.update.UpdateSkip.skippedTag(ctx.applicationContext)
        ) {
            release = found
            stage = UpdateStage.OFFER
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            if (com.rusty.museecho.update.UpdatePrefs.autoUpdateEnabled(ctx.applicationContext)) {
                if (com.rusty.museecho.update.UpdateGatePolicy.shouldAttempt(
                        com.rusty.museecho.update.isValidated(ctx.applicationContext)
                    )
                ) {
                    runCheck()
                } else {
                    // No validated connectivity: don't burn a doomed
                    // request — check when validation arrives (the
                    // 6-hourly cycle below re-evaluates regardless).
                    val appCtx = ctx.applicationContext
                    com.rusty.museecho.update.awaitValidated(appCtx) {
                        scope.launch {
                            if (com.rusty.museecho.update.UpdatePrefs.autoUpdateEnabled(appCtx)) runCheck()
                        }
                    }
                }
            }
            kotlinx.coroutines.delay(UPDATE_RECHECK_MS)
        }
    }

    fun startUpdate() {
        val rel = release ?: return
        val updater = GithubUpdater(ctx.applicationContext)
        if (!updater.canInstall()) {
            stage = UpdateStage.NEED_PERMISSION
            return
        }
        stage = UpdateStage.DOWNLOADING
        scope.launch {
            try {
                // Safety net: keep the pre-update settings on the device
                // before the new build goes on (see PreUpdateBackup; the
                // hub install path does the same).
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.rusty.museecho.update.PreUpdateBackup.save(ctx.applicationContext)
                }
                val apk = updater.download(rel)
                updater.install(apk)
                stage = UpdateStage.NONE
            } catch (e: Exception) {
                stage = UpdateStage.FAILED
            }
        }
    }

    when (stage) {
        UpdateStage.OFFER -> {
            val rel = release
            if (rel == null) {
                stage = UpdateStage.NONE
            } else {
                AlertDialog(
                    onDismissRequest = {
                        UpdateGateState.dismissedTag = rel.tag
                        stage = UpdateStage.NONE
                    },
                    title = { Text("新しいバージョンがあります") },
                    text = {
                        androidx.compose.foundation.layout.Column {
                            Text("新しいバージョン（タグ ${rel.tag}）が公開されています。\n" +
                                "今のバージョン: タグ ${BuildConfig.BUILD_TAG}（${BuildConfig.VERSION_NAME}）")
                            TextButton(onClick = {
                                com.rusty.museecho.update.UpdateSkip.skip(ctx.applicationContext, rel.tag)
                                stage = UpdateStage.NONE
                            }) { Text("この版は表示しない") }
                        }
                    },
                    confirmButton = { TextButton(onClick = { startUpdate() }) { Text("更新する") } },
                    dismissButton = {
                        TextButton(onClick = {
                            UpdateGateState.dismissedTag = rel.tag
                            stage = UpdateStage.NONE
                        }) { Text("あとで") }
                    },
                )
            }
        }
        UpdateStage.NEED_PERMISSION -> AlertDialog(
            onDismissRequest = { stage = UpdateStage.NONE },
            title = { Text("インストールの許可が必要です") },
            text = {
                Text("更新をインストールするには、このアプリからのインストールを許可してください。\n" +
                    "設定画面で「このアプリからのインストールを許可」をオンにしてから、もう一度お試しください。")
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { ctx.startActivity(GithubUpdater(ctx.applicationContext).installPermissionIntent()) }
                    stage = UpdateStage.NONE
                }) { Text("設定を開く") }
            },
            dismissButton = { TextButton(onClick = { stage = UpdateStage.NONE }) { Text("キャンセル") } },
        )
        UpdateStage.DOWNLOADING -> AlertDialog(
            onDismissRequest = {},
            title = { Text("更新をダウンロード中…") },
            text = {
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator()
                    Text("  ダウンロードが終わると、インストールの確認画面が出ます。",
                        modifier = androidx.compose.ui.Modifier.padding(start = 12.dp))
                }
            },
            confirmButton = {},
        )
        UpdateStage.FAILED -> AlertDialog(
            onDismissRequest = { stage = UpdateStage.NONE },
            title = { Text("更新に失敗しました") },
            text = { Text("通信状態を確認して、もう一度お試しください。") },
            confirmButton = { TextButton(onClick = { stage = UpdateStage.NONE }) { Text("閉じる") } },
        )
        UpdateStage.NONE -> {}
    }
}
