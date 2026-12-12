package com.camrar

/**
 * Pilihan rasio foto. App terkunci portrait, jadi rasio dinyatakan
 * sebagai lebar/tinggi pada hasil akhir (portrait).
 *
 * [ratioFloat] = target crop file (lebar/tinggi); null = tanpa crop (Full).
 * [previewRatioFloat] = rasio bingkai preview di layar; 0 = isi penuh.
 */
enum class AspectRatioOption(val label: String) {
    R4_3("4:3"),
    R9_16("9:16"),
    R1_1("1:1"),
    FULL("Full");

    /** 4:3 portrait = 3:4. */
    val ratioFloat: Float?
        get() = when (this) {
            R4_3 -> 3f / 4f
            R9_16 -> 9f / 16f
            R1_1 -> 1f
            FULL -> null
        }

    val previewRatioFloat: Float
        get() = ratioFloat ?: 0f
}
