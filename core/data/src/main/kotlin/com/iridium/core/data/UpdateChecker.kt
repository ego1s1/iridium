package com.iridium.core.data

import com.iridium.core.common.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/** Result of one latest-release probe. Pure data so ViewModels stay dumb. */
data class LatestRelease(
    /** Tag without the leading `v`, e.g. `1.2.0`. */
    val version: String,
    /** Release page, e.g. `https://github.com/ego1s1/iridium/releases/tag/v1.2.0`. */
    val htmlUrl: String,
    /** First `.apk` asset download URL, or null when the release ships none. */
    val apkUrl: String?,
)

/** Outcome of [UpdateChecker.check]. */
sealed interface UpdateCheckResult {
    /** A release newer than the installed version exists. */
    data class Available(val release: LatestRelease) : UpdateCheckResult

    /** The probe succeeded; nothing newer is published. */
    data object UpToDate : UpdateCheckResult

    /** The probe could not complete (offline, HTTP error, bad payload). */
    data object Failed : UpdateCheckResult
}

/**
 * One-shot checker for the newest stable GitHub release of this app.
 *
 * Poteto mode: no Retrofit/OkHttp. A single `HttpURLConnection` GET against
 * `releases/latest` (which by definition excludes drafts and prereleases)
 * plus two regexes over the JSON body. Parsing lives in [parseLatestRelease]
 * so tests never touch the network.
 *
 * Channel gating: callers pass [allowGithub] = false for Play builds (see
 * the flavored `UpdateChannel` bindings) so a store build never nags about
 * a GitHub APK it cannot use. The check then short-circuits to
 * [UpdateCheckResult.UpToDate] without touching the network.
 */
@Singleton
class UpdateChecker @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val channel: UpdateChannel = UpdateChannel.GITHUB,
) {

    suspend fun check(currentVersion: String): UpdateCheckResult {
        if (!channel.allowGithub) return UpdateCheckResult.UpToDate
        return withContext(ioDispatcher) {
            val body = fetchLatestReleaseBody() ?: return@withContext UpdateCheckResult.Failed
            val release = parseLatestRelease(body) ?: return@withContext UpdateCheckResult.Failed
            if (isNewer(release.version, currentVersion)) {
                UpdateCheckResult.Available(release)
            } else {
                UpdateCheckResult.UpToDate
            }
        }
    }

    private fun fetchLatestReleaseBody(): String? {
        val connection = (URL("https://api.github.com/repos/$REPO/releases/latest")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "iridium-updater")
        }
        return try {
            if (connection.responseCode !in 200..299) {
                null
            } else {
                connection.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val REPO = "ego1s1/iridium"
        const val RELEASES_URL = "https://github.com/ego1s1/iridium/releases"

        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000

        private val TAG_NAME = Regex(""""tag_name"\s*:\s*"([^"]+)"""")
        private val HTML_URL = Regex(""""html_url"\s*:\s*"([^"]+)"""")
        private val APK_URL = Regex(""""browser_download_url"\s*:\s*"([^"]+\.apk)"""")

        /**
         * Extracts tag/version, release page, and the first APK asset from a
         * `releases/latest` payload. Null when the tag is missing or
         * unparseable. The html_url regex anchors on the first match, which
         * in GitHub payloads is the release's own URL.
         */
        fun parseLatestRelease(body: String): LatestRelease? {
            val tag = TAG_NAME.find(body)?.groupValues?.get(1) ?: return null
            val version = tag.removePrefix("v").trim()
            if (!isParseableVersion(version)) return null
            val htmlUrl = HTML_URL.find(body)?.groupValues?.get(1)
                ?: "https://github.com/$REPO/releases/tag/${tag}"
            return LatestRelease(
                version = version,
                htmlUrl = htmlUrl,
                apkUrl = APK_URL.find(body)?.groupValues?.get(1),
            )
        }

        /** True when [candidate] parses and is strictly newer than [current]. */
        fun isNewer(candidate: String, current: String): Boolean {
            val cand = parseVersion(candidate) ?: return false
            val curr = parseVersion(current) ?: return false
            for (i in 0 until maxOf(cand.size, curr.size)) {
                val c = cand.getOrElse(i) { 0 }
                val u = curr.getOrElse(i) { 0 }
                if (c != u) return c > u
            }
            return false
        }

        fun isParseableVersion(version: String): Boolean = parseVersion(version) != null

        /**
         * `1.2.3` -> [1, 2, 3]. Suffixes are dropped at the first `-`/`+`
         * (so `1.2.3-beta` and `1.2.3+5` both parse as [1, 2, 3] — releases
         * here are stable-only, so a prerelease suffix only ever appears on
         * dev builds). At least two numeric components are required.
         * Returns null on anything non-numeric.
         */
        private fun parseVersion(raw: String): List<Int>? {
            val core = raw.trim().removePrefix("v").substringBefore('-').substringBefore('+')
            if (core.isEmpty()) return null
            val parts = core.split('.')
            if (parts.size < 2) return null
            val numbers = parts.map { it.toIntOrNull() ?: return null }
            return if (numbers.isEmpty()) null else numbers
        }
    }
}

/** Publishing channel gate for the update check. */
enum class UpdateChannel(val allowGithub: Boolean) {
    /** GitHub / sideload builds: the checker may probe releases/latest. */
    GITHUB(true),

    /** Play builds: updates come from the store, never GitHub. */
    PLAY(false),
}
