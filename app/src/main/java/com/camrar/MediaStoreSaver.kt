package com.camrar

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Menyimpan JPEG hasil capture ke galeri lewat MediaStore tanpa izin storage.
 * Min SDK 29, jadi RELATIVE_PATH + IS_PENDING aman dipakai.
 */
object MediaStoreSaver {

    fun takePicture(
        context: Context,
        imageCapture: ImageCapture,
        onSaved: () -> Unit,
        onError: (ImageCaptureException) -> Unit
    ) {
        val name = SimpleDateFormat("IMG_yyyyMMdd_HHmmss", Locale.US)
            .format(System.currentTimeMillis()) + ".jpg"
        val pending = "Pictures/CamraR"

        val insertValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, pending)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, insertValues)
            ?: run {
                onError(
                    ImageCaptureException(
                        ImageCapture.ERROR_FILE_IO,
                        "Gagal membuat entri MediaStore",
                        null
                    )
                )
                return
            }

        // ContentValues terpisah: CameraX memakai objek ini selama penulisan,
        // sementara kita butuh satu lagi untuk menandai IS_PENDING = 0.
        val outputValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, pending)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val outputOptions = ImageCapture.OutputFileOptions
            .Builder(resolver, uri, outputValues)
            .build()

        imageCapture.takePicture(
            outputOptions,
            IoExecutor.get(),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val update = ContentValues().apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                        }
                    }
                    resolver.update(uri, update, null, null)
                    onSaved()
                }

                override fun onError(exception: ImageCaptureException) {
                    resolver.delete(uri, null, null)
                    onError(exception)
                }
            }
        )
    }
}
