package com.example.overlay

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.model.CaptureKind
import com.example.model.OverlayCaptureItem
import com.example.model.OverlayPaperStyle
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.max

internal fun ScreenDrawOverlayService.capturePaperToVault() {
    val view = canvasView ?: return
    val paperColor = settingsStore.settings.value.overlayPaperColorArgb
    val bitmap = view.renderPaperBitmap()
    serviceScope.launch {
        val saved = captureRepo.saveCapture(
            bitmap = bitmap,
            kind = CaptureKind.PAPER,
            paperColorArgb = paperColor
        )
        bitmap.recycle()
        if (saved != null) {
            showToast("Paper saved to App Vault (${captureRepo.captures.value.size}) • Ready for PDF")
        } else {
            showToast("Could not save paper capture")
        }
    }
}

internal fun ScreenDrawOverlayService.exportAllOverlaySlidesToPdf() {
    val view = canvasView ?: return
    val bitmaps = view.renderAllSlidesBitmaps()
    if (bitmaps.isEmpty()) {
        showToast("Nothing to export")
        return
    }
    val paperColor = settingsStore.settings.value.overlayPaperColorArgb
    serviceScope.launch {
        val savedItems = mutableListOf<OverlayCaptureItem>()
        bitmaps.forEachIndexed { idx, bmp ->
            val item = captureRepo.saveCapture(
                bitmap = bmp,
                kind = CaptureKind.PAPER,
                paperColorArgb = paperColor,
                customTitle = "Slide ${idx + 1}/${bitmaps.size}"
            )
            bmp.recycle()
            if (item != null) savedItems.add(item)
        }
        val pdfResult = if (savedItems.isNotEmpty()) {
            captureRepo.exportCapturesAsPdf(
                title = "Atelier Slides (${savedItems.size}p)",
                items = savedItems,
                saveToDownloads = true
            )
        } else null
        if (pdfResult != null) {
            showToast("Exported ${savedItems.size} slides to PDF (Downloads/Atelier & Vault)")
        } else {
            showToast("Saved ${savedItems.size} slides to Vault")
        }
    }
}

internal fun ScreenDrawOverlayService.dismissRegionCropOverlay() {
    cropOverlayView?.let { runCatching { windowManager.removeView(it) } }
    cropOverlayView = null
}

internal fun ScreenDrawOverlayService.startRegionCropCapture() {
    if (isScreenCapturing || cropOverlayView != null) {
        showToast("Crop or capture already active")
        return
    }
    controlPill?.visibility = View.GONE
    val cropView = RegionCropOverlayView(
        context = this,
        onConfirmCrop = { rect ->
            dismissRegionCropOverlay()
            controlPill?.visibility = View.VISIBLE
            pendingCropRect = rect
            requestScreenCaptureToVault(OverlayScreenCaptureActivity.MODE_CAPTURE)
        },
        onCancel = {
            dismissRegionCropOverlay()
            controlPill?.visibility = View.VISIBLE
            pendingCropRect = null
            showToast("Region crop cancelled")
        }
    )
    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    )
    cropOverlayView = cropView
    runCatching { windowManager.addView(cropView, params) }
        .onFailure {
            cropOverlayView = null
            controlPill?.visibility = View.VISIBLE
            showToast("Could not open region selector")
        }
}

internal fun ScreenDrawOverlayService.requestScreenCaptureToVault(
    mode: String = OverlayScreenCaptureActivity.MODE_CAPTURE,
) {
    if (mode == OverlayScreenCaptureActivity.MODE_CAPTURE && isScreenCapturing) {
        showToast("Capture already in progress...")
        return
    }
    if (mode == OverlayScreenCaptureActivity.MODE_CAPTURE) {
        isScreenCapturing = true
    }
    runCatching {
        val intent = Intent(this, OverlayScreenCaptureActivity::class.java).apply {
            putExtra(OverlayScreenCaptureActivity.EXTRA_PROJECTION_MODE, mode)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        }
        startActivity(intent)
    }.onFailure {
        if (mode == OverlayScreenCaptureActivity.MODE_CAPTURE) {
            isScreenCapturing = false
            pendingCropRect = null
        }
        showToast("Could not open screen permission prompt")
    }
}

internal fun ScreenDrawOverlayService.toggleLessonRecording() {
    if (isRecording) {
        stopLessonRecording()
    } else {
        requestScreenCaptureToVault(OverlayScreenCaptureActivity.MODE_RECORD)
    }
}

internal fun ScreenDrawOverlayService.startLessonRecordingWithProjection(
    resultCode: Int,
    data: Intent,
    audioGranted: Boolean,
) {
    if (isRecording) return
    val hasMicPerm = audioGranted && ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
    recordingHasAudio = hasMicPerm

    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fgTypes = if (hasMicPerm) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(ScreenDrawOverlayService.NOTIFICATION_ID, buildOverlayNotification(), fgTypes)
        }

        val projMgr = getSystemService(Service.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            ?: throw IllegalStateException("MediaProjectionManager unavailable")
        val projection = projMgr.getMediaProjection(resultCode, data)
            ?: throw IllegalStateException("Projection null")
        recordingProjection = projection

        val metrics = resources.displayMetrics
        val rawW = metrics.widthPixels.coerceAtLeast(360)
        val rawH = metrics.heightPixels.coerceAtLeast(640)
        val scale = minOf(1f, 1280f / max(rawW, rawH).toFloat())
        val recW = ((rawW * scale).toInt() / 2 * 2).coerceAtLeast(360)
        val recH = ((rawH * scale).toInt() / 2 * 2).coerceAtLeast(360)
        val densityDpi = metrics.densityDpi.coerceAtLeast(160)

        val outFile = captureRepo.createRecordingOutputFile()
        recordingOutputFile = outFile

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder.apply {
            if (hasMicPerm) {
                setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (hasMicPerm) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
            }
            setVideoEncodingBitRate(3_500_000)
            setVideoFrameRate(30)
            setVideoSize(recW, recH)
            setOutputFile(outFile.absolutePath)
            prepare()
        }
        mediaRecorder = recorder

        val vd = projection.createVirtualDisplay(
            "AtelierLessonRec",
            recW,
            recH,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            recorder.surface,
            null,
            null
        )
        recordingVirtualDisplay = vd
        recorder.start()

        isRecording = true
        recordingStartMs = System.currentTimeMillis()
        recordingElapsedSec = 0L
        showRecordingBanner()
        refreshNotification()

        recordingTickJob?.cancel()
        recordingTickJob = serviceScope.launch {
            while (isRecording) {
                delay(1000L)
                recordingElapsedSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).coerceAtLeast(0L)
                recordingBannerText?.text = "● REC ${formatTimer(recordingElapsedSec * 1000L)}"
                refreshNotification()
            }
        }
        showToast(if (hasMicPerm) "Lesson recording started (Screen + Mic)" else "Screen recording started")
    } catch (_: Exception) {
        stopLessonRecording(silent = true)
        showToast("Could not start lesson recording")
    }
}

internal fun ScreenDrawOverlayService.stopLessonRecording(silent: Boolean = false) {
    val elapsedMs = if (recordingStartMs > 0L) (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(1000L) else 1000L
    val outFile = recordingOutputFile
    val hadAudio = recordingHasAudio
    isRecording = false
    recordingTickJob?.cancel()
    recordingTickJob = null
    hideRecordingBanner()

    runCatching { mediaRecorder?.stop() }
    runCatching { mediaRecorder?.reset() }
    runCatching { mediaRecorder?.release() }
    mediaRecorder = null
    runCatching { recordingVirtualDisplay?.release() }
    recordingVirtualDisplay = null
    runCatching { recordingProjection?.stop() }
    recordingProjection = null
    recordingOutputFile = null
    recordingStartMs = 0L
    recordingElapsedSec = 0L

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        runCatching {
            startForeground(
                ScreenDrawOverlayService.NOTIFICATION_ID,
                buildOverlayNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        }
    }
    refreshNotification()

    if (!silent && outFile != null && outFile.exists() && outFile.length() > 0L) {
        serviceScope.launch {
            val saved = captureRepo.registerRecording(
                file = outFile,
                durationMs = elapsedMs,
                hasAudio = hadAudio
            )
            if (saved != null) {
                showToast("Lesson video saved to Vault (${formatTimer(elapsedMs)})")
            }
        }
    } else {
        runCatching { outFile?.delete() }
    }
}

internal fun ScreenDrawOverlayService.showRecordingBanner() {
    hideRecordingBanner()
    val banner = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(6), dp(10), dp(6))
        background = GradientDrawable().apply {
            setColor(0xEE111827.toInt())
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), 0xFFEF4444.toInt())
        }
        elevation = dp(10).toFloat()
    }
    val label = TextView(this).apply {
        text = "● REC 00:00"
        setTextColor(0xFFFCA5A5.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.MONOSPACE
        setPadding(0, 0, dp(10), 0)
    }
    recordingBannerText = label
    val stopChip = TextView(this).apply {
        text = "■ Stop"
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(10), dp(4), dp(10), dp(4))
        background = GradientDrawable().apply {
            setColor(0xFFDC2626.toInt())
            cornerRadius = dp(12).toFloat()
        }
        setOnClickListener { stopLessonRecording() }
    }
    banner.addView(label)
    banner.addView(stopChip)

    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = dp(36)
    }
    recordingBannerView = banner
    runCatching { windowManager.addView(banner, params) }
}

internal fun ScreenDrawOverlayService.hideRecordingBanner() {
    recordingBannerView?.let { runCatching { windowManager.removeView(it) } }
    recordingBannerView = null
    recordingBannerText = null
}

internal fun ScreenDrawOverlayService.captureScreenFrameWithProjection(
    resultCode: Int,
    data: Intent,
    cropRect: Rect? = null,
) {
    serviceScope.launch {
        var prevControlVis = View.VISIBLE
        var prevLassoVis = View.GONE
        var prevTimerVis = View.VISIBLE
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    ScreenDrawOverlayService.NOTIFICATION_ID,
                    buildOverlayNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            }

            dismissAllPopups()
            prevControlVis = controlPill?.visibility ?: View.VISIBLE
            prevLassoVis = lassoActionBar?.visibility ?: View.GONE
            prevTimerVis = timerOverlayView?.visibility ?: View.VISIBLE

            controlPill?.visibility = View.INVISIBLE
            lassoActionBar?.visibility = View.INVISIBLE
            timerOverlayView?.visibility = View.INVISIBLE

            delay(380L)

            val metrics = resources.displayMetrics
            val width = metrics.widthPixels.coerceAtLeast(320)
            val height = metrics.heightPixels.coerceAtLeast(320)
            val densityDpi = metrics.densityDpi.coerceAtLeast(160)

            val capturedBitmap = withContext(Dispatchers.Default) {
                acquireSingleScreenFrame(resultCode, data, width, height, densityDpi)
            }

            controlPill?.visibility = prevControlVis
            lassoActionBar?.visibility = prevLassoVis
            timerOverlayView?.visibility = prevTimerVis
            wakeSmartToolbar()

            if (capturedBitmap != null) {
                val finalBmp = if (cropRect != null) {
                    val l = cropRect.left.coerceIn(0, max(0, capturedBitmap.width - 16))
                    val t = cropRect.top.coerceIn(0, max(0, capturedBitmap.height - 16))
                    val w = cropRect.width().coerceIn(16, capturedBitmap.width - l)
                    val h = cropRect.height().coerceIn(16, capturedBitmap.height - t)
                    Bitmap.createBitmap(capturedBitmap, l, t, w, h).also {
                        if (it !== capturedBitmap) capturedBitmap.recycle()
                    }
                } else {
                    capturedBitmap
                }
                val saved = captureRepo.saveCapture(
                    bitmap = finalBmp,
                    kind = CaptureKind.SCREEN,
                    paperColorArgb = if (activePaperStyle != OverlayPaperStyle.TRANSPARENT) {
                        settingsStore.settings.value.overlayPaperColorArgb
                    } else null,
                    customTitle = if (cropRect != null) "Region Crop" else null
                )
                finalBmp.recycle()
                if (saved != null) {
                    val label = if (cropRect != null) "Cropped region saved" else "Screen captured"
                    showToast("$label to App Vault (${captureRepo.captures.value.size}) • Ready for PDF")
                } else {
                    showToast("Could not store screen capture")
                }
            } else {
                showToast("Screen capture timed out — try again")
            }
        } catch (_: SecurityException) {
            showToast("Screen capture permission denied by system")
        } catch (_: Exception) {
            showToast("Screen capture failed")
        } finally {
            controlPill?.visibility = prevControlVis
            lassoActionBar?.visibility = prevLassoVis
            timerOverlayView?.visibility = prevTimerVis
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !isRecording) {
                runCatching {
                    startForeground(
                        ScreenDrawOverlayService.NOTIFICATION_ID,
                        buildOverlayNotification(),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                }
            }
            isScreenCapturing = false
        }
    }
}

internal suspend fun ScreenDrawOverlayService.acquireSingleScreenFrame(
    resultCode: Int,
    data: Intent,
    width: Int,
    height: Int,
    densityDpi: Int,
): Bitmap? {
    val projectionManager = getSystemService(Service.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager ?: return null
    val projection: MediaProjection = runCatching {
        projectionManager.getMediaProjection(resultCode, data)
    }.getOrNull() ?: return null

    val thread = HandlerThread("AtelierCaptureThread").apply { start() }
    val handler = Handler(thread.looper)
    var imageReader: ImageReader? = null
    var virtualDisplay: VirtualDisplay? = null
    val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            runCatching { virtualDisplay?.release() }
            runCatching { imageReader?.close() }
        }
    }

    return try {
        projection.registerCallback(projectionCallback, handler)
        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = projection.createVirtualDisplay(
            "AtelierCapture",
            width,
            height,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )

        withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine<Bitmap?> { cont ->
                val captured = AtomicBoolean(false)
                reader.setOnImageAvailableListener({ imgReader ->
                    if (captured.get()) return@setOnImageAvailableListener
                    val image = runCatching { imgReader.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                    try {
                        if (captured.compareAndSet(false, true)) {
                            val plane = image.planes.firstOrNull()
                            if (plane != null) {
                                val buffer = plane.buffer
                                val pixelStride = plane.pixelStride
                                val rowStride = plane.rowStride
                                val rowPadding = (rowStride - pixelStride * width).coerceAtLeast(0)
                                val paddedWidth = width + rowPadding / pixelStride
                                val rawBitmap = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                                rawBitmap.copyPixelsFromBuffer(buffer)
                                val cropped = if (paddedWidth != width) {
                                    Bitmap.createBitmap(rawBitmap, 0, 0, width, height).also {
                                        rawBitmap.recycle()
                                    }
                                } else {
                                    rawBitmap
                                }
                                if (cont.isActive) cont.resume(cropped)
                            } else {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    } finally {
                        runCatching { image.close() }
                    }
                }, handler)
                cont.invokeOnCancellation {
                    runCatching { reader.setOnImageAvailableListener(null, null) }
                }
            }
        }
    } finally {
        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { projection.unregisterCallback(projectionCallback) }
        runCatching { projection.stop() }
        runCatching { thread.quitSafely() }
    }
}

internal fun ScreenDrawOverlayService.openCaptureVaultInApp() {
    runCatching {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_OPEN_CAPTURE_VAULT)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }
}

internal fun ScreenDrawOverlayService.saveOverlayPng() {
    val view = canvasView ?: return
    val bitmap = view.renderPaperBitmap()
    serviceScope.launch {
        val saved = ImageUtils.saveBitmapToGallery(this@saveOverlayPng, bitmap)
        bitmap.recycle()
        showToast(if (saved) "Saved PNG to Pictures/Atelier" else "Could not save overlay PNG")
    }
}
