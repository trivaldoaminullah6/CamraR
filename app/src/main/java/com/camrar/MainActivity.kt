package com.camrar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.camrar.databinding.ActivityMainBinding

/**
 * Tahap 1 MVP: preview, foto JPEG, ganti kamera, flash, grid, timer, rasio, config XML.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraManager: CameraManager
    private lateinit var controls: CameraControls
    private var cameraBound = false
    private var lastPhotoUri: Uri? = null

    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                bindCamera()
            } else {
                Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_LONG).show()
                finish()
            }
        }

    private val importConfig =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            loadConfig(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        cameraManager = CameraManager(this)

        controls = CameraControls(
            flashButton = binding.flashButton,
            timerButton = binding.timerButton,
            gridButton = binding.gridButton,
            ratioButton = binding.ratioButton,
            countdownText = binding.countdownText,
            gridOverlay = binding.gridOverlay
        )

        binding.previewContainer.ratio = controls.aspectRatio.previewRatioFloat

        setupListeners()
        requestCameraIfNeeded()
    }

    private fun setupListeners() {
        binding.flashButton.setOnClickListener {
            val mode = controls.cycleFlash()
            cameraManager.setFlashMode(mode)
        }

        binding.timerButton.setOnClickListener {
            controls.cycleTimer()
        }

        binding.gridButton.setOnClickListener {
            controls.toggleGrid()
        }

        binding.ratioButton.setOnClickListener {
            val ratio = controls.cycleRatio()
            applyRatio(ratio)
        }

        binding.configButton.setOnClickListener {
            importConfig.launch(arrayOf("text/xml", "application/xml", "text/plain", "*/*"))
        }

        binding.thumbnailButton.setOnClickListener {
            val uri = lastPhotoUri
            if (uri == null) {
                Toast.makeText(this, R.string.no_photo_yet, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            openPhoto(uri)
        }

        binding.switchButton.setOnClickListener {
            if (!cameraManager.hasFrontCamera()) {
                Toast.makeText(this, R.string.front_camera_unavailable, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            controls.cancelPending()
            cameraManager.switchCamera(this, binding.previewView) { ok ->
                if (!ok) {
                    Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
                }
                cameraManager.setFlashMode(controls.flashMode)
            }
        }

        binding.shutterButton.setOnClickListener {
            controls.runWithTimer { takePhoto() }
        }
    }

    private fun applyRatio(ratio: AspectRatioOption) {
        binding.previewContainer.ratio = ratio.previewRatioFloat
        cameraManager.setAspect(ratio, this, binding.previewView) { ok ->
            if (!ok) {
                Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
            }
            cameraManager.setFlashMode(controls.flashMode)
        }
    }

    private fun requestCameraIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            bindCamera()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun bindCamera() {
        if (cameraBound) return
        cameraManager.start(this, binding.previewView) { ok ->
            if (ok) {
                cameraBound = true
                cameraManager.setFlashMode(controls.flashMode)
            } else {
                Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun takePhoto() {
        cameraManager.capture(
            ratio = controls.aspectRatio,
            enhance = controls.enhanceSettings,
            onSaved = { uri ->
                lastPhotoUri = uri
                binding.thumbnailButton.setImageURI(uri)
                Toast.makeText(this, R.string.capture_saved, Toast.LENGTH_SHORT).show()
            },
            onError = { e ->
                Toast.makeText(
                    this,
                    getString(R.string.capture_failed) + ": " + (e.message ?: ""),
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    private fun loadConfig(uri: Uri) {
        val result = ConfigLoader.load(this, uri)
        val name = uri.lastPathSegment ?: "config"
        result.onSuccess { settings ->
            controls.setEnhance(settings)
            Toast.makeText(
                this,
                getString(R.string.config_loaded_named, name),
                Toast.LENGTH_SHORT
            ).show()
        }
        result.onFailure { e ->
            Toast.makeText(
                this,
                getString(R.string.config_error) + ": " + (e.message ?: ""),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openPhoto(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/jpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.capture_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::cameraManager.isInitialized) {
            bindCamera()
        }
    }

    override fun onPause() {
        super.onPause()
        controls.cancelPending()
    }
}
