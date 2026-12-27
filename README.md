# PureCompressor

Ad-free, 100% offline Android photo/video compressor and format converter with Liquid Glass UI.

## Features (v0.1.0 MVP)

- **Photo Compressor:** Batch compress picked photos (`PickMultipleVisualMedia`) or whole folders (`OpenDocumentTree`). Supports Quality slider (10–95%) and **Target File Size** mode (KB/MB via binary search + smart downscaling), EXIF orientation normalization, and optional EXIF preservation/stripping.
- **Video Compressor:** Native hardware-accelerated **AndroidX Media3 Transformer** (H.264 / H.265, zero FFmpeg bloat) with Light (1080p), Balanced (720p), and Messenger (480p) presets, progress %, and cancel support.
- **Format Converter:** Batch convert photos or folders to JPG, PNG, or WebP with lossy quality control.
- **Liquid Glass UI:** AirShare PC aesthetic with Dark, Light, and System themes, zero ads, zero bloat.
- **Play-Store-Safe Permissions:** Strictly **no** `INTERNET`, `MANAGE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, or `READ_MEDIA_VIDEO`. Saves via scoped MediaStore into `Pictures/PureCompressor` and `Movies/PureCompressor` without touching originals.

## Stack

- Kotlin `2.0.21` + Jetpack Compose (Material 3)
- AGP `8.9.1`, Gradle `8.14+`, JDK `17`
- `minSdk = 26`, `targetSdk = 36`
- `applicationId = "com.purecompressor.app"`

## Localization

- **Complete:** English (default), Russian (`values-ru`). In-app switcher available under **Settings → Language** (`System / English / Русский`).
- **Pending (TODO):** Ukrainian (`values-uk`), German (`values-de`), Spanish (`values-es`), and Lithuanian (`values-lt`) — empty stub files are in place and currently fall back to English.

## Debug Signing

A persistent `app/debug.keystore` is committed (whitelisted via `!app/debug.keystore` in `.gitignore`) so Debug APKs update in-place cleanly without uninstalling.

---
Crafted by JackBrownUA • Powered by Gemini
