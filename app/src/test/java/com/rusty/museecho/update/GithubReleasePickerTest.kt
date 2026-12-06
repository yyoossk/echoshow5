package com.rusty.museecho.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GithubReleasePickerTest {
    private fun releases(json: String): JsonArray = Json.parseToJsonElement(json) as JsonArray

    private fun release(tag: String, vararg assets: String, draft: Boolean = false, prerelease: Boolean = false): String {
        val assetJson = assets.joinToString(",") {
            """{"name":"$it","browser_download_url":"https://example.com/$tag/$it"}"""
        }
        return """{"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"assets":[$assetJson]}"""
    }

    @Test
    fun picksEchoDashboardReleaseBehindNewerStandaloneOnlyRelease() {
        // The newest release in the repo is the standalone Echo Show app's
        // (no EchoDashboard.apk asset); the Echo Dashboard release behind it must
        // still be picked.
        val list = releases(
            "[" +
                release("20261202-0900", "EchoShow5.apk") + "," +
                release("20261201-1200", "EchoDashboard.apk") +
                "]",
        )
        val found = GithubReleasePicker.select(list, "20261201-0806", GithubUpdater.APK_ASSET)
        assertEquals("20261201-1200", found?.tag)
        assertEquals("https://example.com/20261201-1200/EchoDashboard.apk", found?.apkUrl)
    }

    @Test
    fun nullWhenNewestEchoDashboardReleaseIsNotNewer() {
        val list = releases("[" + release("20261201-0806", "EchoDashboard.apk") + "]")
        assertNull(GithubReleasePicker.select(list, "20261201-0806", GithubUpdater.APK_ASSET))
        val older = releases("[" + release("20261130-2359", "EchoDashboard.apk") + "]")
        assertNull(GithubReleasePicker.select(older, "20261201-0806", GithubUpdater.APK_ASSET))
    }

    @Test
    fun picksNewestOfSeveralEchoDashboardReleases() {
        val list = releases(
            "[" +
                release("20261201-1000", "EchoDashboard.apk") + "," +
                release("20261203-1000", "EchoDashboard.apk") + "," +
                release("20261202-1000", "EchoDashboard.apk") +
                "]",
        )
        val found = GithubReleasePicker.select(list, "20261201-0806", GithubUpdater.APK_ASSET)
        assertEquals("20261203-1000", found?.tag)
    }

    @Test
    fun skipsDraftsAndPrereleases() {
        val list = releases(
            "[" +
                release("20261205-1000", "EchoDashboard.apk", prerelease = true) + "," +
                release("20261204-1000", "EchoDashboard.apk", draft = true) + "," +
                release("20261201-1200", "EchoDashboard.apk") +
                "]",
        )
        val found = GithubReleasePicker.select(list, "20261201-0806", GithubUpdater.APK_ASSET)
        assertEquals("20261201-1200", found?.tag)
    }

    @Test
    fun ignoresNonTagReleasesAndReleasesWithoutTheAsset() {
        val list = releases(
            "[" +
                release("v1.2.3", "EchoDashboard.apk") + "," +
                release("20261202-1000", "SomethingElse.apk") + "," +
                release("20261202-1100") +
                "]",
        )
        assertNull(GithubReleasePicker.select(list, "20261201-0806", GithubUpdater.APK_ASSET))
    }

    @Test
    fun emptyListIsNull() {
        assertNull(GithubReleasePicker.select(releases("[]"), "20261201-0806", GithubUpdater.APK_ASSET))
    }
}
