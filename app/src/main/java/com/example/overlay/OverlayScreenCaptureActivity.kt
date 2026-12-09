package com.example.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Lightweight transparent trampoline Activity used by [ScreenDrawOverlayService]
 * to obtain user consent for one-shot [android.media.projection.MediaProjection] screen capture.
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
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr == null) {
            ScreenDrawOverlayService.notifyScreenCaptureCancelled(this)
            finish()
            return
        }
        runCatching {
            captureLauncher.launch(mgr.createScreenCaptureIntent())
        }.onFailure {
            ScreenDrawOverlayService.notifyScreenCaptureCancelled(this)
            finish()
        }
    }
}
