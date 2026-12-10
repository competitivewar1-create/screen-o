package com.example.overlay

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Lightweight transparent trampoline Activity used by [ScreenDrawOverlayService]
 * to obtain user consent for one-shot [android.media.projection.MediaProjection] screen capture
 * or screen + mic lesson video recording.
 */
class OverlayScreenCaptureActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PROJECTION_MODE = "extra_projection_mode"
        const val MODE_CAPTURE = "capture"
        const val MODE_RECORD = "record"
    }

    private var projectionMode: String = MODE_CAPTURE
    private var hasAudioPermission: Boolean = false

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenDrawOverlayService.deliverScreenCapturePermission(
                context = this,
                resultCode = result.resultCode,
                data = data,
                mode = projectionMode,
                audioGranted = hasAudioPermission
            )
        } else {
            ScreenDrawOverlayService.notifyScreenCaptureCancelled(this)
        }
        finishSilently()
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        launchMediaProjectionPrompt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        suppressTransitionAnimation()
        projectionMode = intent?.getStringExtra(EXTRA_PROJECTION_MODE) ?: MODE_CAPTURE
        hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (projectionMode == MODE_RECORD && !hasAudioPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            launchMediaProjectionPrompt()
        }
    }

    private fun launchMediaProjectionPrompt() {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr == null) {
            ScreenDrawOverlayService.notifyScreenCaptureCancelled(this)
            finishSilently()
            return
        }
        runCatching {
            captureLauncher.launch(mgr.createScreenCaptureIntent())
        }.onFailure {
            ScreenDrawOverlayService.notifyScreenCaptureCancelled(this)
            finishSilently()
        }
    }

    private fun finishSilently() {
        suppressTransitionAnimation()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            finishAndRemoveTask()
        } else {
            finish()
        }
    }

    private fun suppressTransitionAnimation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
