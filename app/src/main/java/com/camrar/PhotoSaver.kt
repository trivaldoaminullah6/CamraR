package com.camrar

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Capture ke file cache -> decode -> rotasi EXIF -> crop rasio -> enhance -> tulis MediaStore.
 * Semua callback dikirim ke main thread; tidak ada UI call di thread IO.
 */
object PhotoSaver {

    private val mainHandler = Handler(Looper.getMainLooper())
    private const val MAX_DIMENSION = 4096

    fun takePicture(
        context: Context,
        imageCapture: ImageCapture,
        targetRatio: Float?,
        enhance: EnhanceSettings,
        onSaved: (android.net.Uri) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val tempFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        imageCapture.takePicture(
            outputOptions,
            IoExecutor.get(),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    try {
                        val uri = processAndSave(context, tempFile, targetRatio, enhance)
                        postMain { onSaved(uri) }
                    } catch (e: Exception) {
                        postMain { onError(e) }
                    } finally {
                        tempFile.delete()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    postMain { onError(exception) }
                }
            }
        )
    }

    private fun processAndSave(
        context: Context,
        file: File,
        targetRatio: Float?,
        enhance: EnhanceSettings
    ): android.net.Uri {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Gambar tidak valid")
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options)
            ?: throw IOException("Gagal decode gambar")

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        var bitmap = applyExifOrientation(decoded, orientation)
        if (bitmap === decoded && decoded.config != Bitmap.Config.ARGB_8888) {
            val copy = decoded.copy(Bitmap.Config.ARGB_8888, true)
            if (copy != null && copy !== decoded) {
                decoded.recycle()
                bitmap = copy
            }
        }

        if (targetRatio != null) {
            val cropped = cropToRatio(bitmap, targetRatio)
            if (cropped !== bitmap) {
                bitmap.recycle()
                bitmap = cropped
            }
        }

        val enhanced = ImageEnhancer.apply(bitmap, enhance)
        if (enhanced !== bitmap) bitmap.recycle()

        val uri = saveToGallery(context, enhanced)
        enhanced.recycle()
        return uri
    }

    private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return source
        }
        val result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (result !== source) source.recycle()
        return result
    }

    private fun calculateSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (width / sample > maxDim || height / sample > maxDim) {
            sample *= 2
        }
        return sample
    }

    private fun cropToRatio(bitmap: Bitmap, target: Float): Bitmap {
        if (target <= 0f) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val current = w.toFloat() / h.toFloat()

        val cropW: Int
        val cropH: Int
        if (current > target) {
            cropH = h
            cropW = (h * target).toInt().coerceAtMost(w)
        } else {
            cropW = w
            cropH = (w / target).toInt().coerceAtMost(h)
        }
        if (cropW == w && cropH == h) return bitmap
        val x = (w - cropW) / 2
        val y = (h - cropH) / 2
        return Bitmap.createBitmap(bitmap, x, y, cropW, cropH)
    }

    private fun saveToGallery(context: Context, bitmap: Bitmap): android.net.Uri {
        val name = SimpleDateFormat("IMG_yyyyMMdd_HHmmss", Locale.US)
            .format(System.currentTimeMillis()) + ".jpg"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CamraR")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: throw IOException("Gagal membuat entri MediaStore")

        try {
            val out: OutputStream = resolver.openOutputStream(uri)
                ?: throw IOException("Gagal membuka output MediaStore")
            out.use {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) {
                    throw IOException("compress JPEG gagal")
                }
            }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }

        val update = ContentValues().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
        }
        resolver.update(uri, update, null, null)
        return uri
    }

    private fun postMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else mainHandler.post(action)
    }
}
