# CamraR

Kamera ringan Kotlin + CameraX untuk Tecno Pova 5 (Camera2 FULL).

## Fitur

- Preview kamera, foto JPEG, ganti kamera depan/belakang
- Flash: Off / On / Auto
- Grid 3x3, timer 3/5/10 detik
- Rasio 4:3, 9:16, 1:1, Full (preview + hasil foto)
- Thumbnail foto terakhir, buka hasil dari dalam app
- Simpan ke `Pictures/CamraR` lewat MediaStore (tanpa izin storage)
- Import config XML untuk efek (contrast, saturation, sharpen)

## Config XML

Tombol **Config** di layar kamera membuka pemilih file. Format:

```xml
<?xml version="1.0" encoding="utf-8"?>
<cameraConfig>
    <enhance contrast="1.05" saturation="1.10" sharpen="0.35" />
</cameraConfig>
```

| Atribut | Rentang | Arti |
|---|---|---|
| `contrast` | 0.5 – 2.5 | 1.0 netral, >1 lebih tegas |
| `saturation` | 0 – 3.0 | 1.0 netral, 0 hitam putih |
| `sharpen` | 0 – 2.0 | 0 mati, 0.3–0.8 "HD", >1 agresif |

Template: `app/src/main/assets/config_default.xml`. Efek diterapkan sebelum JPEG ditulis (kualitas 95).

## Build

Otomatis lewat GitHub Actions: push ke `main`, atau push tag `v*` untuk Release.
APK juga tersedia sebagai artifact `camrar-apk`.
Tanpa keystore, APK release ditandatangani debug key (tetap bisa di-install).

## Struktur

```
app/src/main/java/com/camrar/
 ├─ MainActivity.kt        UI, izin, config import
 ├─ CameraManager.kt       bind CameraX, switch kamera, rasio, capture
 ├─ CameraControls.kt      state flash/timer/grid/rasio, countdown
 ├─ PhotoSaver.kt          capture -> rotasi EXIF -> crop -> enhance -> MediaStore
 ├─ ImageEnhancer.kt       contrast/saturation (ColorMatrix), sharpen (unsharp mask)
 ├─ ConfigLoader.kt        parser XML config
 ├─ AspectRatioOption.kt   daftar rasio
 ├─ AspectRatioLayout.kt   frame preview dengan letterbox
 ├─ GridOverlayView.kt     grid 3x3
 └─ IoExecutor.kt          executor tulis file
```
