package com.example.data

import com.example.BuildConfig
import com.example.model.GitHubReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class UpToDate(val latestTag: String? = null) : UpdateCheckResult
    data object RepoNotConfigured : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object GitHubUpdateChecker {

    fun resolveRepoSlug(configuredSlug: String): String {
        val cleanConfigured = cleanRepoSlug(configuredSlug)
        if (cleanConfigured.isNotBlank()) return cleanConfigured
        return cleanRepoSlug(BuildConfig.GITHUB_REPO)
    }

    fun cleanRepoSlug(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = trimmed.split('/')
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            "${parts[0]}/${parts[1]}"
        } else {
            ""
        }
    }

    suspend fun checkForUpdate(
        configuredSlug: String,
        installedBuildNumber: Int = BuildConfig.CI_BUILD_NUMBER,
        installedVersionName: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = resolveRepoSlug(configuredSlug)
        if (repo.isBlank()) return@withContext UpdateCheckResult.RepoNotConfigured

        try {
            val latestJson = fetchJson("https://api.github.com/repos/$repo/releases/latest")
                ?: fetchLatestFromList("https://api.github.com/repos/$repo/releases?per_page=1")
                ?: return@withContext UpdateCheckResult.Error("No GitHub releases found for $repo yet.")

            val info = parseReleaseJson(latestJson, repo)
                ?: return@withContext UpdateCheckResult.Error("Could not parse latest release metadata.")

            if (isRemoteNewer(info, installedBuildNumber, installedVersionName)) {
                UpdateCheckResult.UpdateAvailable(info)
            } else {
                UpdateCheckResult.UpToDate(info.tagName)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Network error while checking updates")
        }
    }

    fun parseReleaseJson(obj: JSONObject, repoSlug: String): GitHubReleaseInfo? {
        val tag = obj.optString("tag_name").trim()
        if (tag.isBlank()) return null
        val releaseName = obj.optString("name").ifBlank { tag }
        val body = obj.optString("body", "").trim()
        val htmlUrl = obj.optString("html_url").ifBlank { "https://github.com/$repoSlug/releases/tag/$tag" }
        val publishedAt = obj.optString("published_at", "")

        var apkUrl = ""
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val dl = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                    apkUrl = dl
                    break
                }
            }
        }
        val buildNumber = extractBuildNumber(tag).takeIf { it > 0 } ?: extractBuildNumber(releaseName)

        return GitHubReleaseInfo(
            tagName = tag,
            releaseName = releaseName,
            body = body,
            apkDownloadUrl = apkUrl.ifBlank { htmlUrl },
            htmlUrl = htmlUrl,
            buildNumber = buildNumber,
            publishedAt = publishedAt
        )
    }

    fun isRemoteNewer(
        remote: GitHubReleaseInfo,
        installedBuildNumber: Int,
        installedVersionName: String,
    ): Boolean {
        val remoteSemver = extractSemverParts(remote.tagName)
        val localSemver = extractSemverParts(installedVersionName)
        val semverCmp = compareSemver(remoteSemver, localSemver)
        if (semverCmp > 0) return true
        if (semverCmp < 0) return false
        return remote.buildNumber > installedBuildNumber
    }

    fun extractBuildNumber(text: String): Int {
        val buildRegex = Regex("""(?i)(?:\+build|build\s*)(\d+)""")
        val match = buildRegex.find(text)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    fun extractSemverParts(versionText: String): List<Int> {
        val cleaned = versionText.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
            .substringBefore("-")
        return cleaned.split(".")
            .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    }

    private fun compareSemver(a: List<Int>, b: List<Int>): Int {
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    private fun fetchJson(urlString: String): JSONObject? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Atelier-Android-Updater")
        }
        return try {
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(text)
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchLatestFromList(urlString: String): JSONObject? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Atelier-Android-Updater")
        }
        return try {
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(text)
                if (arr.length() > 0) arr.optJSONObject(0) else null
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
