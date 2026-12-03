package com.rusty.museecho.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.rusty.museecho.BuildConfig
import com.rusty.museecho.integrations.InstallResultReceiver
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Release-tag comparison for the GitHub auto-update. Release tags are
 * "yyyyMMdd-HHmm", so for two valid tags a plain string comparison is also
 * the chronological one.
 */
object ReleaseTag {
    private val PATTERN = Regex("""\d{8}-\d{4}""")

    fun isTag(s: String): Boolean = PATTERN.matches(s.trim())

    /**
     * True when [latest] is a release tag newer than [current]. A [current]
     * that is not a tag at all ("dev", or a build from before the tag was
     * embedded) counts as older than any real tag, so those builds are
     * offered the update once.
     */
    fun isNewer(latest: String, current: String): Boolean {
        val l = latest.trim()
        if (!isTag(l)) return false
        val c = current.trim()
        if (!isTag(c)) return true
        return l > c
    }
}

/** A newer release on GitHub: its tag and the direct APK download URL. */
data class GithubRelease(val tag: String, val apkUrl: String)

/**
 * The release tag the user chose never to be prompted about again
 * ("この版は表示しない"). Persisted, unlike the per-session "あとで"; a
 * newer tag still prompts.
 */
object UpdateSkip {
    private const val KEY = "github_update_skipped_tag"

    fun skippedTag(context: Context): String? =
        context.getSharedPreferences("museecho", Context.MODE_PRIVATE).getString(KEY, null)

    fun skip(context: Context, tag: String) {
        context.getSharedPreferences("museecho", Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
    }
}

/** The outcome of a detailed update check, for surfaces that report back to the user. */
sealed interface GithubCheckResult {
    /** A Muse Home release newer than the running build exists. */
    data class Newer(val release: GithubRelease) : GithubCheckResult

    /** No newer Muse Home release (or none at all) in the releases list. */
    object UpToDate : GithubCheckResult

    /** The check itself failed (offline, HTTP error, unparsable response). */
    data class Failed(val message: String?) : GithubCheckResult
}

/**
 * Picks the update out of a GitHub releases list, as a pure function so it
 * can be unit-tested. The Muse Home repository (yyoossk/echoshow5) also
 * hosts the standalone Echo Show app's releases, which never carry a
 * MuseHome.apk asset — so the /releases/latest endpoint alone is not
 * enough: a newer standalone-only release would shadow a Muse Home one.
 * A release qualifies when it is neither a draft nor a prerelease, its tag
 * is a release tag newer than [currentTag], and it has an asset named
 * [assetName] with a download URL. Of the qualifying releases the one with
 * the greatest tag (tags compare chronologically) wins.
 */
object GithubReleasePicker {
    fun select(releases: JsonArray, currentTag: String, assetName: String): GithubRelease? {
        var best: GithubRelease? = null
        for (el in releases) {
            val root = el as? JsonObject ?: continue
            if ((root["draft"] as? JsonPrimitive)?.content == "true") continue
            if ((root["prerelease"] as? JsonPrimitive)?.content == "true") continue
            val tag = (root["tag_name"] as? JsonPrimitive)?.content ?: continue
            if (!ReleaseTag.isNewer(tag, currentTag)) continue
            if (best != null && tag <= best.tag) continue
            val assets = root["assets"] as? JsonArray ?: continue
            val apk = assets.mapNotNull { it as? JsonObject }
                .firstOrNull { (it["name"] as? JsonPrimitive)?.content == assetName } ?: continue
            val url = (apk["browser_download_url"] as? JsonPrimitive)?.content ?: continue
            best = GithubRelease(tag, url)
        }
        return best
    }
}

/**
 * Muse Home's own GitHub auto-update (the echo-hub update flow in Hub.kt
 * is separate and untouched). Checks this app's releases in
 * yyoossk/echoshow5 — only releases carrying a MuseHome.apk asset count,
 * see [GithubReleasePicker] — downloads the APK and hands it to Android's
 * PackageInstaller, exactly like the hub flow does. The automatic check
 * treats every failure as silent: offline or rate-limited just means no
 * prompt.
 */
class GithubUpdater(private val context: Context) {
    // Round-6 lightweighting: the client now derives from the
    // app's shared pool (see SharedHttp) — same timeouts, same
    // update behaviour, only the pool/dispatcher are shared.
    private val http = com.rusty.museecho.gadget.SharedHttp.client(connectSeconds = 10, readSeconds = 60)

    /** The newer release, or null when up to date / unreachable / unparsable. */
    suspend fun check(currentTag: String = BuildConfig.BUILD_TAG): GithubRelease? =
        (checkDetailed(currentTag) as? GithubCheckResult.Newer)?.release

    /** Like [check], but says WHY there is nothing to offer. */
    suspend fun checkDetailed(currentTag: String = BuildConfig.BUILD_TAG): GithubCheckResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$REPO/releases?per_page=10")
                    .header("User-Agent", "MuseHome/${BuildConfig.VERSION_NAME} (auto-update check)")
                    .header("Accept", "application/vnd.github+json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use GithubCheckResult.Failed("HTTP ${resp.code}")
                    val root = Json.parseToJsonElement(resp.body!!.string()) as? JsonArray
                        ?: return@use GithubCheckResult.Failed("応答を読み取れませんでした")
                    // A successful check warms the update host's
                    // DNS for the next one (round-11, item 10, see
                    // HostWarmer): best-effort, off this thread's
                    // result path.
                    com.rusty.museecho.gadget.HostWarmer.warm(com.rusty.museecho.gadget.HostWarmer.UPDATE_HOST)
                    val found = GithubReleasePicker.select(root, currentTag, APK_ASSET)
                    if (found != null) GithubCheckResult.Newer(found) else GithubCheckResult.UpToDate
                }
            }.getOrElse { GithubCheckResult.Failed(it.message) }
        }

    /** Download the release APK into the cache; throws on any failure. */
    suspend fun download(release: GithubRelease): File = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "github-update.apk")
        val req = Request.Builder().url(release.apkUrl)
            .header("User-Agent", "MuseHome/${BuildConfig.VERSION_NAME} (auto-update)")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body ?: error("応答が空でした")
            body.byteStream().use { input -> file.outputStream().use { input.copyTo(it) } }
        }
        if (file.length() == 0L) {
            file.delete()
            error("ダウンロードが空でした")
        }
        file
    }

    /** Whether Android currently lets this app start an install. */
    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** The system settings page where the user allows installs from this app. */
    fun installPermissionIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /** Hand the APK to Android's installer (its own confirmation appears). */
    fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { setAppPackageName(context.packageName) }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("musehome.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
            val pending = android.app.PendingIntent.getBroadcast(context, id, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE)
            session.commit(pending.intentSender)
        }
    }

    companion object {
        /** Muse Home's own releases live in the Echo Show 5 repository. */
        const val REPO = "yyoossk/echoshow5"
        const val APK_ASSET = "MuseHome.apk"
    }
}
