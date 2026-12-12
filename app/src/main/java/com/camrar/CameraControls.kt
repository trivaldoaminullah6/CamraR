package com.camrar

import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.camera.core.ImageCapture

/**
 * State kontrol kamera (flash, timer, grid, rasio) dan logika countdown.
 * Dipasangkan ke UI di MainActivity.
 */
class CameraControls(
    private val flashButton: TextView,
    private val timerButton: TextView,
    private val gridButton: TextView,
    private val ratioButton: TextView,
    private val countdownText: TextView,
    private val gridOverlay: GridOverlayView
) {

    /** Flash: OFF -> ON -> AUTO -> OFF */
    var flashMode: Int = ImageCapture.FLASH_MODE_OFF
        private set

    /** Timer dalam milidetik; 0 berarti nonaktif. */
    var timerDelayMs: Long = 0L
        private set

    /** Rasio aktif. */
    var aspectRatio: AspectRatioOption = AspectRatioOption.R4_3
        private set

    /** Config enhance hasil import XML. */
    var enhanceSettings: EnhanceSettings = EnhanceSettings()
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var countdownRunnable: Runnable? = null

    fun cycleFlash(): Int {
        flashMode = when (flashMode) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
        flashButton.text = when (flashMode) {
            ImageCapture.FLASH_MODE_ON -> flashButton.context.getString(R.string.flash_on)
            ImageCapture.FLASH_MODE_AUTO -> flashButton.context.getString(R.string.flash_auto)
            else -> flashButton.context.getString(R.string.flash_off)
        }
        return flashMode
    }

    /** Timer: Off -> 3 -> 5 -> 10 -> Off */
    fun cycleTimer(): Long {
        timerDelayMs = when (timerDelayMs) {
            0L -> 3_000L
            3_000L -> 5_000L
            5_000L -> 10_000L
            else -> 0L
        }
        timerButton.text = when (timerDelayMs) {
            3_000L -> timerButton.context.getString(R.string.timer_3s)
            5_000L -> timerButton.context.getString(R.string.timer_5s)
            10_000L -> timerButton.context.getString(R.string.timer_10s)
            else -> timerButton.context.getString(R.string.timer_off)
        }
        return timerDelayMs
    }

    fun cycleRatio(): AspectRatioOption {
        val all = AspectRatioOption.values()
        val next = all[(aspectRatio.ordinal + 1) % all.size]
        setRatio(next)
        return next
    }

    fun setRatio(option: AspectRatioOption) {
        aspectRatio = option
        ratioButton.text = when (option) {
            AspectRatioOption.R4_3 -> ratioButton.context.getString(R.string.ratio_4_3)
            AspectRatioOption.R9_16 -> ratioButton.context.getString(R.string.ratio_9_16)
            AspectRatioOption.R1_1 -> ratioButton.context.getString(R.string.ratio_1_1)
            AspectRatioOption.FULL -> ratioButton.context.getString(R.string.ratio_full)
        }
    }

    fun setEnhance(settings: EnhanceSettings) {
        enhanceSettings = settings
    }

    fun toggleGrid(): Boolean {
        gridOverlay.showGrid = !gridOverlay.showGrid
        gridButton.text = if (gridOverlay.showGrid) {
            gridButton.context.getString(R.string.grid_on)
        } else {
            gridButton.context.getString(R.string.grid_off)
        }
        return gridOverlay.showGrid
    }

    /**
     * Jalankan capture dengan delay timer. Bila timer nonaktif, langsung capture.
     */
    fun runWithTimer(action: () -> Unit) {
        cancelPending()
        val delay = timerDelayMs
        if (delay <= 0L) {
            action()
            return
        }

        var remaining = (delay / 1000L).toInt()
        countdownText.visibility = View.VISIBLE
        countdownText.text = remaining.toString()

        val tick = object : Runnable {
            override fun run() {
                remaining -= 1
                if (remaining <= 0) {
                    countdownText.visibility = View.GONE
                    countdownRunnable = null
                    action()
                } else {
                    countdownText.text = remaining.toString()
                    handler.postDelayed(this, 1000L)
                }
            }
        }
        countdownRunnable = tick
        handler.postDelayed(tick, 1000L)
    }

    fun cancelPending() {
        countdownRunnable?.let { handler.removeCallbacks(it) }
        countdownRunnable = null
        countdownText.visibility = View.GONE
    }
}
