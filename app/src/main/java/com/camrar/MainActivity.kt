package com.camrar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.camrar.databinding.ActivityMainBinding

/**
 * Tahap 1 MVP: preview, foto JPEG, ganti kamera, flash, grid 3x3, timer.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraManager: CameraManager
    private lateinit var controls: CameraControls
    private var cameraBound = false

    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                bindCamera()
            } else {
                Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_LONG).show()
                finish()
            }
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
            countdownText = binding.countdownText,
            gridOverlay = binding.gridOverlay
        )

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
                // flash mode ikut capture baru
                cameraManager.setFlashMode(controls.flashMode)
            }
        }

        binding.shutterButton.setOnClickListener {
            controls.runWithTimer { takePhoto() }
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
            onSaved = {
                Toast.makeText(this, R.string.capture_saved, Toast.LENGTH_SHORT).show()
            },
            onError = {
                Toast.makeText(this, R.string.capture_failed, Toast.LENGTH_SHORT).show()
            }
        )
    }

    override fun onResume() {
        super.onResume()
        // Provider selesai dimuat setelah onCreate; coba bind ulang bila preview belum ada.
        if (::cameraManager.isInitialized) {
            bindCamera()
        }
    }

    override fun onPause() {
        super.onPause()
        controls.cancelPending()
    }
}
