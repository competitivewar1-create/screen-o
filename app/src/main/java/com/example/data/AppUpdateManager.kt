package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateRelease(
    val versionCode: Int,
    val versionName: String,
    val apkDownloadUrl: String,
    val changelog: String,
    val releasePageUrl: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppUpdateRelease) : UpdateCheckResult
    data class UpToDate(val latestVersionName: String?) : UpdateCheckResult
}

@JsonClass(generateAdapter = true)
internal data class VersionManifestDto(
    val versionCode: Int? = null,
    val versionName: String? = null,
    val apkUrl: String? = null,
    val changelog: String? = null,
    val releaseUrl: String? = null,
)

@JsonClass(generateAdapter = true)
internal data class GitHubAssetDto(
    val name: String? = null,
    val browser_download_url: String? = null,
)

@JsonClass(generateAdapter = true)
internal data class GitHubReleaseDto(
    val tag_name: String? = null,
    val name: String? = null,
    val body: String? = null,
    val html_url: String? = null,
    val assets: List<GitHubAssetDto>? = null,
)

object AppUpdateVersionMatcher {
    fun normalizeSourceToEndpoint(rawInput: String): String {
        val trimmed = rawInput.trim()
        require(trimmed.isNotEmpty()) {
            "Enter your GitHub repo (e.g. username/ScreenInk) or version.json HTTPS URL."
        }
        if (trimmed.startsWith("https://api.github.com/", ignoreCase = true)) {
            return trimmed
        }
        if (trimmed.startsWith("https://github.com/", ignoreCase = true)) {
            val cleanedPath = trimmed
                .removePrefix("https://github.com/")
                .removePrefix("https://GITHUB.COM/")
                .trim('/')
                .removeSuffix(".git")
            val parts = cleanedPath.split('/').filter { it.isNotBlank() }
            require(parts.size >= 2) {
                "Enter a valid GitHub repo URL like https://github.com/owner/repo"
            }
            return "https://api.github.com/repos/${parts[0]}/${parts[1]}/releases/latest"
        }
        if (trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        require(!trimmed.startsWith("http://", ignoreCase = true)) {
            "Only secure HTTPS update URLs are supported."
        }
        val slugParts = trimmed.trim('/').split('/').filter { it.isNotBlank() }
        require(slugParts.size == 2 && slugParts.all { it.matches(Regex("[A-Za-z0-9_.-]+")) }) {
            "Enter GitHub repo as owner/repo or a full https:// URL."
        }
        return "https://api.github.com/repos/${slugParts[0]}/${slugParts[1]}/releases/latest"
    }

    private val moshi: Moshi = Moshi.Builder().build()
    private val versionManifestAdapter = moshi.adapter(VersionManifestDto::class.java)
    private val gitHubReleaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)

    fun parseVersionJson(
        rawJson: String,
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateCheckResult {
        val dto = requireNotNull(versionManifestAdapter.fromJson(rawJson)) {
            "Invalid version.json format."
        }
        val remoteCode = dto.versionCode ?: -1
        val remoteName = dto.versionName.orEmpty().trim()
        val apkUrl = dto.apkUrl.orEmpty().trim()
        val changelog = dto.changelog?.trim().orEmpty().ifBlank { "New ScreenInk update ready." }
        val releaseUrl = dto.releaseUrl?.trim()?.takeIf { it.isNotBlank() }

        require(remoteCode > 0 || remoteName.isNotEmpty()) {
            "version.json must include versionCode or versionName."
        }
        val isNewer = isNewerVersion(remoteCode, remoteName, currentVersionCode, currentVersionName)
        if (!isNewer) {
            return UpdateCheckResult.UpToDate(remoteName.ifEmpty { "Build $remoteCode" })
        }
        require(apkUrl.startsWith("https://", ignoreCase = true)) {
            "Update found, but apkUrl must be a valid https:// APK download link."
        }
        return UpdateCheckResult.UpdateAvailable(
            AppUpdateRelease(
                versionCode = if (remoteCode > 0) remoteCode else currentVersionCode + 1,
                versionName = remoteName.ifEmpty { "Build $remoteCode" },
                apkDownloadUrl = apkUrl,
                changelog = changelog,
                releasePageUrl = releaseUrl
            )
        )
    }

    fun parseGitHubReleaseJson(
        rawJson: String,
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateCheckResult {
        val dto = requireNotNull(gitHubReleaseAdapter.fromJson(rawJson)) {
            "Invalid GitHub Release JSON response."
        }
        val tagName = dto.tag_name.orEmpty().trim()
        val releaseName = dto.name.orEmpty().trim().ifEmpty { tagName }
        val body = dto.body.orEmpty().trim().ifBlank { "New GitHub release $tagName available." }
        val htmlUrl = dto.html_url?.trim()?.takeIf { it.isNotBlank() }

        val apkAssetUrl = dto.assets.orEmpty()
            .firstOrNull { asset ->
                asset.name.orEmpty().endsWith(".apk", ignoreCase = true) &&
                    asset.browser_download_url.orEmpty().startsWith("https://", ignoreCase = true)
            }
            ?.browser_download_url
            .orEmpty()

        val parsedBuildCode = Regex("\\+build(\\d+)", RegexOption.IGNORE_CASE)
            .find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
        val cleanVersionName = tagName
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
            .trim()
            .ifEmpty { releaseName }

        val isNewer = isNewerVersion(parsedBuildCode, cleanVersionName, currentVersionCode, currentVersionName)
        if (!isNewer) {
            return UpdateCheckResult.UpToDate(cleanVersionName.ifEmpty { tagName })
        }
        require(apkAssetUrl.isNotEmpty()) {
            "Release $tagName was found, but no .apk file is attached to its GitHub Release assets."
        }
        return UpdateCheckResult.UpdateAvailable(
            AppUpdateRelease(
                versionCode = if (parsedBuildCode > 0) parsedBuildCode else currentVersionCode + 1,
                versionName = cleanVersionName,
                apkDownloadUrl = apkAssetUrl,
                changelog = body,
                releasePageUrl = htmlUrl
            )
        )
    }

    fun isNewerVersion(
        remoteCode: Int,
        remoteName: String,
        currentCode: Int,
        currentName: String,
    ): Boolean {
        if (remoteCode > 0 && remoteCode > currentCode) {
            return true
        }
        if (remoteCode > 0 && remoteCode < currentCode) {
            return false
        }
        val remoteParts = parseSemverParts(remoteName)
        val currentParts = parseSemverParts(currentName)
        if (remoteParts.isNotEmpty() && currentParts.isNotEmpty()) {
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
        }
        return false
    }

    private fun parseSemverParts(raw: String): List<Int> {
        val numericPrefix = raw.trim().removePrefix("v").removePrefix("V")
            .takeWhile { it.isDigit() || it == '.' }
        if (numericPrefix.isBlank()) return emptyList()
        return numericPrefix.split('.').mapNotNull { it.toIntOrNull() }
    }
}

class AppUpdateRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSavedSource(): String =
        prefs.getString(KEY_UPDATE_SOURCE, DEFAULT_UPDATE_SOURCE)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_UPDATE_SOURCE

    fun saveSource(source: String) {
        val cleaned = source.trim().ifBlank { DEFAULT_UPDATE_SOURCE }
        prefs.edit().putString(KEY_UPDATE_SOURCE, cleaned).apply()
    }

    fun isAutoCheckEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)

    fun setAutoCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_ENABLED, enabled).apply()
    }

    fun markApkInstallLaunched(apkDownloadUrl: String) {
        prefs.edit().putString(KEY_LAST_INSTALLED_APK_URL, apkDownloadUrl).apply()
    }

    fun dismissReleasePrompt(apkDownloadUrl: String) {
        prefs.edit().putString(KEY_DISMISSED_APK_URL, apkDownloadUrl).apply()
    }

    fun isReleaseSuppressedForAutoPrompt(apkDownloadUrl: String): Boolean {
        val installedUrl = prefs.getString(KEY_LAST_INSTALLED_APK_URL, null)
        val dismissedUrl = prefs.getString(KEY_DISMISSED_APK_URL, null)
        return apkDownloadUrl == installedUrl || apkDownloadUrl == dismissedUrl
    }

    suspend fun checkForUpdates(rawSource: String = getSavedSource()): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        try {
            val endpoint = AppUpdateVersionMatcher.normalizeSourceToEndpoint(rawSource)
            saveSource(rawSource)

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json, application/json")
                setRequestProperty("User-Agent", "ScreenInk-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = conn.responseCode
            val body = try {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } finally {
                conn.disconnect()
            }

            if (code !in 200..299) {
                val msg = when (code) {
                    404 -> "No published release or version.json found at that GitHub URL (HTTP 404)."
                    403 -> "GitHub API rate limit reached (HTTP 403). Try again later or use a direct version.json link."
                    else -> "Update server returned HTTP $code."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val result = if (endpoint.contains("api.github.com/repos/", ignoreCase = true)) {
                AppUpdateVersionMatcher.parseGitHubReleaseJson(
                    rawJson = body,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME
                )
            } else {
                AppUpdateVersionMatcher.parseVersionJson(
                    rawJson = body,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME
                )
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        apkUrl: String,
        versionName: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            require(apkUrl.startsWith("https://", ignoreCase = true)) {
                "APK download URL must use HTTPS."
            }
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val safeVer = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(updatesDir, "ScreenInk-$safeVer.apk")

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ScreenInk-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("Failed to download APK (HTTP $code)"))
            }

            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            conn.disconnect()

            // Verify APK ZIP magic header ('PK') so an HTML redirect error page isn't launched.
            val header = ByteArray(2)
            val headerLen = targetFile.inputStream().use { it.read(header) }
            require(headerLen == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()) {
                runCatching { targetFile.delete() }
                "Downloaded file is not a valid Android APK archive."
            }

            onProgress(1f)
            Result.success(targetFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun canInstallPackages(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun buildInstallPermissionIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    companion object {
        private const val PREFS_NAME = "screenink_updates_prefs"
        private const val KEY_UPDATE_SOURCE = "github_or_json_source"
        private const val KEY_AUTO_CHECK_ENABLED = "auto_check_updates_enabled"
        private const val KEY_LAST_INSTALLED_APK_URL = "last_installed_apk_url"
        private const val KEY_DISMISSED_APK_URL = "dismissed_apk_url"
        const val DEFAULT_UPDATE_SOURCE = "competitivewar1-create/screen-o"

        const val SAMPLE_VERSION_JSON = """{
  "versionCode": 2,
  "versionName": "1.1",
  "apkUrl": "https://github.com/competitivewar1-create/screen-o/releases/download/v1.1/ScreenInk-1.1.apk",
  "changelog": "New brushes and performance fixes."
}"""
    }
}
