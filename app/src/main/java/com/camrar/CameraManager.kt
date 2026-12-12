package com.camrar

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

/**
 * Membungkus logika CameraX: bind Preview + ImageCapture, ganti kamera, flash, capture.
 * Provider diambil async (tidak memblokir main thread).
 */
class CameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var useFrontCamera = false
    private var pendingRequest: (() -> Unit)? = null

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
     * Bind kamera ke lifecycle. Bila provider belum siap, tunggu lalu bind.
     * [onResult] dipanggil setelah percobaan bind: true = sukses.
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

        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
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
                // rollback ke kamera sebelumnya
                useFrontCamera = !useFrontCamera
                start(owner, previewView) { }
            }
            onResult(ok)
        }
    }

    fun setFlashMode(mode: Int): Boolean {
        val capture = imageCapture ?: return false
        capture.flashMode = mode
        return true
    }

    fun capture(onSaved: () -> Unit, onError: (ImageCaptureException) -> Unit) {
        val capture = imageCapture ?: run {
            onError(
                ImageCaptureException(
                    ImageCapture.ERROR_UNKNOWN,
                    "Kamera belum siap",
                    null
                )
            )
            return
        }
        MediaStoreSaver.takePicture(context, capture, onSaved, onError)
    }

    companion object {
        private const val TAG = "CameraManager"
    }
}
