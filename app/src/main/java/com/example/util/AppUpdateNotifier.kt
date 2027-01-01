package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.model.GitHubReleaseInfo

object AppUpdateNotifier {
    private const val CHANNEL_ID = "atelier_app_updates"
    private const val CHANNEL_NAME = "App Updates"
    private const val NOTIFICATION_ID = 7402
    private const val PREFS_NAME = "atelier_update_notifier_prefs"
    private const val KEY_LAST_NOTIFIED_TAG = "last_notified_tag"

    fun resolveSafeHttpsUrl(release: GitHubReleaseInfo): Uri? {
        val candidates = listOf(release.apkDownloadUrl, release.htmlUrl)
        for (raw in candidates) {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) continue
            val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: continue
            if (uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()) {
                return uri
            }
        }
        return null
    }

    fun openReleaseInBrowser(context: Context, release: GitHubReleaseInfo) {
        val safeUri = resolveSafeHttpsUrl(release) ?: return
        val browsableIntent = Intent(Intent.ACTION_VIEW, safeUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(browsableIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, safeUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }

    fun notifyOnceIfAllowed(context: Context, release: GitHubReleaseInfo) {
        val tag = release.tagName.trim()
        if (tag.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED_TAG, "") == tag) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val safeUri = resolveSafeHttpsUrl(release) ?: return
        ensureChannel(context)

        val openIntent = Intent(Intent.ACTION_VIEW, safeUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Mera Safar Update Available ($tag)")
            .setContentText(
                release.releaseName.ifBlank { "Tap to download the latest Mera Safar APK from GitHub." }
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)

        if (posted) {
            prefs.edit().putString(KEY_LAST_NOTIFIED_TAG, tag).apply()
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when a newer Mera Safar APK release is published on GitHub."
            }
            context.getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(channel)
        }
    }
}
