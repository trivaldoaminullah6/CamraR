package com.camrar

import android.content.Context
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

/**
 * Membaca config XML dari file yang diimpor user.
 *
 * Format:
 * <cameraConfig>
 *     <enhance contrast="1.1" saturation="1.2" sharpen="0.5" />
 * </cameraConfig>
 *
 * Kontras/saturasi 1.0 = netral; sharpen 0.0 = mati.
 */
object ConfigLoader {

    const val NODE_ROOT = "cameraConfig"
    const val NODE_ENHANCE = "enhance"

    fun load(context: Context, uri: Uri): Result<EnhanceSettings> = try {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("File config tidak bisa dibuka")
        stream.use { Result.success(parse(it)) }
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun parse(inputStream: InputStream): EnhanceSettings {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)

        var contrast = 1.0f
        var saturation = 1.0f
        var sharpen = 0.0f
        var seenRoot = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name.lowercase()) {
                    NODE_ROOT.lowercase() -> seenRoot = true
                    NODE_ENHANCE -> {
                        contrast = parser.getAttributeValue(null, "contrast")
                            ?.toFloatOrNull() ?: contrast
                        saturation = parser.getAttributeValue(null, "saturation")
                            ?.toFloatOrNull() ?: saturation
                        sharpen = parser.getAttributeValue(null, "sharpen")
                            ?.toFloatOrNull() ?: sharpen
                    }
                }
            }
            event = parser.next()
        }

        if (!seenRoot) throw IllegalArgumentException("Root <$NODE_ROOT> tidak ditemukan")
        return EnhanceSettings(
            contrast = contrast.coerceIn(0.5f, 2.5f),
            saturation = saturation.coerceIn(0.0f, 3.0f),
            sharpen = sharpen.coerceIn(0.0f, 2.0f)
        )
    }
}
