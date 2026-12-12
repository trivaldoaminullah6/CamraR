package com.camrar

import android.content.Context
import android.util.Log
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

/**
 * Membungkus logika CameraX: bind Preview + ImageCapture, ganti kamera, flash, capture.
 * Rasio target bisa diubah (4:3, 16:9, 1:1). 9:16 memakai buffer 16:9 lalu di-crop.
 */
class CameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var useFrontCamera = false
    private var pendingRequest: (() -> Unit)? = null

    /** Rasio CameraX target untuk preview + capture. */
    private var targetAspect = AspectRatio.RATIO_4_3

    init {
        val future = ProcessCameraProvider.getInstance(context.applicationContext)
        future.addListener(
            {
                try {
                    cameraProvider = future.get()
                } catch (e: Exception) {
                    Log.e(TAG, "Camera provider gagal dimuat", e)
                }
                pendingRequest?.invoke()
                pendingRequest = null
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    val isFrontCamera: Boolean get() = useFrontCamera

    fun hasFrontCamera(): Boolean {
        val provider = cameraProvider ?: return false
        return provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
    }

    /**
     * Bind kamera ke lifecycle. [onResult] true = sukses.
     */
    fun start(owner: LifecycleOwner, previewView: PreviewView, onResult: (Boolean) -> Unit) {
        val provider = cameraProvider
        if (provider == null) {
            pendingRequest = { start(owner, previewView, onResult) }
            return
        }

        val selector = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        if (!provider.hasCamera(selector)) {
            onResult(false)
            return
        }

        val resolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(
                AspectRatioStrategy(
                    targetAspect,
                    AspectRatioStrategy.FALLBACK_RULE_AUTO
                )
            )
            .build()

        val preview = Preview.Builder()
            .setResolutionSelector(resolutionSelector)
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }

        val capture = ImageCapture.Builder()
            // Kualitas maksimum: lebih lambat sedikit, tapi resolusi JPEG lebih tinggi.
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(resolutionSelector)
            .build()

        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, selector, preview, capture)
        } catch (e: Exception) {
            Log.e(TAG, "bindToLifecycle gagal", e)
            onResult(false)
            return
        }
        imageCapture = capture
        onResult(true)
    }

    fun switchCamera(owner: LifecycleOwner, previewView: PreviewView, onResult: (Boolean) -> Unit) {
        useFrontCamera = !useFrontCamera
        start(owner, previewView) { ok ->
            if (!ok) {
                useFrontCamera = !useFrontCamera
                start(owner, previewView) { }
            }
            onResult(ok)
        }
    }

    /**
     * Ganti rasio target. Perlu bind ulang agar preview ikut berubah.
     */
    fun setAspect(
        option: AspectRatioOption,
        owner: LifecycleOwner,
        previewView: PreviewView,
        onResult: (Boolean) -> Unit
    ) {
        val newAspect = when (option) {
            AspectRatioOption.R9_16 -> AspectRatio.RATIO_16_9
            else -> AspectRatio.RATIO_4_3
        }
        targetAspect = newAspect
        start(owner, previewView, onResult)
    }

    fun setFlashMode(mode: Int): Boolean {
        val capture = imageCapture ?: return false
        capture.flashMode = mode
        return true
    }

    fun capture(
        ratio: AspectRatioOption,
        enhance: EnhanceSettings,
        onSaved: (android.net.Uri) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onError(IllegalStateException("Kamera belum siap"))
            return
        }
        PhotoSaver.takePicture(
            context = context,
            imageCapture = capture,
            targetRatio = ratio.ratioFloat,
            enhance = enhance,
            onSaved = onSaved,
            onError = onError
        )
    }

    companion object {
        private const val TAG = "CameraManager"
    }
}
