package com.example.overlay

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Lightweight transparent trampoline Activity used by [ScreenDrawOverlayService]
 * to obtain user consent for one-shot [android.media.projection.MediaProjection] screen capture.
 * Runs in its own empty-affinity singleInstance task so granting or cancelling never pulls
 * ScreenInk's MainActivity Home task to the foreground.
 */
class OverlayScreenCaptureActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenDrawOverlayService.deliverScreenCapturePermission(this, result.resultCode, data)
        } else {
            ScreenDrawOverlayService.notifyScreenCaptureCancelled(this)
        }
        finishSilently()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        suppressTransitionAnimation()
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
