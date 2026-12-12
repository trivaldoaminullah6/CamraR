package com.camrar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

/**
 * Efek ringan dari config XML: contrast, saturation, sharpen.
 * Tanpa dependensi eksternal.
 */
data class EnhanceSettings(
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val sharpen: Float = 0.0f
) {
    val isActive: Boolean
        get() = contrast != 1.0f || saturation != 1.0f || sharpen > 0f
}

object ImageEnhancer {

    fun apply(source: Bitmap, settings: EnhanceSettings): Bitmap {
        if (!settings.isActive) return source

        var bitmap = source

        if (settings.contrast != 1.0f || settings.saturation != 1.0f) {
            val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildMatrix(settings))
            }
            canvas.drawBitmap(bitmap, 0f, 0f, paint)
            if (bitmap !== source) bitmap.recycle()
            bitmap = result
        }

        if (settings.sharpen > 0f) {
            val sharpened = unsharpMask(bitmap, settings.sharpen)
            if (sharpened !== bitmap) {
                bitmap.recycle()
                bitmap = sharpened
            }
        }
        return bitmap
    }

    private fun buildMatrix(settings: EnhanceSettings): ColorMatrix {
        val contrast = settings.contrast
        val translate = (1f - contrast) * 127.5f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val satMatrix = ColorMatrix().apply { setSaturation(settings.saturation) }
        val result = ColorMatrix()
        result.set(contrastMatrix)
        result.postConcat(satMatrix)
        return result
    }

    /** Unsharp mask 3x3 per kanal: hasil = sumber + amount * (sumber - blur). */
    private fun unsharpMask(source: Bitmap, amount: Float): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 3 || h < 3) return source

        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val a = amount.coerceIn(0f, 2f)

        // Baris tepi disalin apa adanya.
        for (x in 0 until w) {
            out[x] = src[x]
            out[(h - 1) * w + x] = src[(h - 1) * w + x]
        }

        for (y in 1 until h - 1) {
            val row = y * w
            out[row] = src[row]
            out[row + w - 1] = src[row + w - 1]
            for (x in 1 until w - 1) {
                val i = row + x
                val c = src[i]

                val rDelta = channel(c, 16) - avgChannel(src, i, w, 16)
                val gDelta = channel(c, 8) - avgChannel(src, i, w, 8)
                val bDelta = channel(c, 0) - avgChannel(src, i, w, 0)

                val r = clamp8(channel(c, 16) + (rDelta * a).toInt())
                val g = clamp8(channel(c, 8) + (gDelta * a).toInt())
                val b = clamp8(channel(c, 0) + (bDelta * a).toInt())
                val alpha = (c ushr 24) and 0xFF
                out[i] = (alpha shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun channel(color: Int, shift: Int): Int = (color shr shift) and 0xFF

    private fun avgChannel(src: IntArray, i: Int, w: Int, shift: Int): Int {
        val sum = channel(src[i - w - 1], shift) + channel(src[i - w], shift) +
            channel(src[i - w + 1], shift) + channel(src[i - 1], shift) +
            channel(src[i], shift) + channel(src[i + 1], shift) +
            channel(src[i + w - 1], shift) + channel(src[i + w], shift) +
            channel(src[i + w + 1], shift)
        return sum / 9
    }

    private fun clamp8(v: Int): Int = if (v < 0) 0 else if (v > 255) 255 else v
}
