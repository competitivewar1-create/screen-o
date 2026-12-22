package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.btmouse.BtMouseProApp
import com.example.btmouse.BtMouseTheme
import com.example.btmouse.BtMouseViewModel

class MainActivity : ComponentActivity() {

    // Retained constants so any legacy unreferenced template classes continue to compile cleanly.
    companion object {
        const val EXTRA_ACTION = "com.example.EXTRA_ACTION"
        const val ACTION_REQUEST_OVERLAY = "request_overlay"
        const val ACTION_OPEN_NOTEBOOKS = "open_notebooks"
        const val ACTION_OPEN_CAPTURE_VAULT = "open_capture_vault"
    }

    private val mouseViewModel: BtMouseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            BtMouseTheme {
                BtMouseProApp(viewModel = mouseViewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (mouseViewModel.handleHardwareVolumeKey(event.keyCode, event.action)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onStop() {
        mouseViewModel.releaseAllButtons()
        super.onStop()
    }
}
