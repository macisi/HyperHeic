# HyperHeic (澎湃轻图)

<p align="left">
  <a href="README_zh.md">简体中文</a> · <strong>English</strong>
</p>

[![CI](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml/badge.svg)](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-13%2B%20(API%2033%2B)-0D84FF.svg)](https://developer.android.com)
[![HyperOS](https://img.shields.io/badge/Design-HyperOS%204%20(Miuix)-0D84FF.svg)](https://github.com/compose-miuix-ui/miuix)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)](https://kotlinlang.org)

An open-source, **100% offline** Android utility crafted for **Xiaomi HyperOS** users to batch-convert oversized **8K JPEG** photos (such as *Legend Moment / 传奇一瞬* captures) into compact **HEIC** images with flexible resolution scaling, full EXIF/MakerNote preservation, experimental **Ultra HDR** gainmap muxing, and a native **HyperOS 4** design language.

---

## Why HyperHeic?

Xiaomi's default camera mode shoots compact **4K HEIC** images, while special modes like *Legend Moment* output **8K JPEGs** that quickly consume tens of gigabytes of storage. **HyperHeic** brings those captures back in line with your camera gallery—smaller files, same timeline, original EXIF, and zero cloud uploads.

## Key Features

- **Smart Auto-Scan & Manual Picker**: Automatically scans `DCIM/Camera` for large JPEGs (`> 4K`, `≥ 5 MB`, or `All JPEG`), or pick photos manually without granting full storage access.
- **Resolution & Quality Control**: Presets for **4K (4096px)**, **50% scale**, **Original size**, and **Custom long edge (512–16384px)** with even-dimension alignment and HEIC quality (`60–98`). Never upscales smaller photos.
- **Lossless In-Place EXIF & Timeline Preservation**: Patches `Orientation → 1` and image dimensions directly inside the original JPEG APP1 `Exif\0\0` block—keeping Xiaomi/Leica MakerNotes, GPS, lens tags, and `DATE_TAKEN` intact.
- **Experimental Ultra HDR Gainmap Support (Android 14+)**: Encodes ISO/IEC 21496-1 `tmap` derived items via `HeicGainmapMuxer`, verifies decoding with `ImageDecoder`, and automatically falls back to SDR HEIC if unsupported.
- **Safe Original Handling**: Toggle between **Keep originals** and **Move to Trash** (`MediaStore.createTrashRequest`, recoverable from Xiaomi Gallery Trash after new HEIC verification succeeds).
- **Space-Savings Dashboard**: Tracks per-batch and cumulative storage saved, compression ratio, EXIF status, and HDR status.
- **100% Offline & Private**: Zero `INTERNET` permission. All decoding, encoding, and metadata patching run locally on-device.

## HyperOS 4 Design Language

Built purely with [`compose-miuix-ui/miuix`](https://github.com/compose-miuix-ui/miuix) (`0.9.5-rc06`)—no Material 3 mixup:
- **Liquid / Soft Glass**: `GlassTopAppBar` with progressive blur, `GlassIconButton`, `GlassSegmentedTabRow`, `GlassFloatingToolbar`, `GlassBottomSheet`, `GlassDialog`, and `GlassDropdownPreference`.
- **G2 Continuous Squircles**: Smooth continuous rounded corners across cards, photo cells, badges, and sheets.
- **Monet Dynamic Color**: `ColorSchemeMode.MonetSystem` adapts cleanly to your wallpaper and OLED Dark/Light system theme.
- **Collapsing Large Title & Spring Feedback**: `MiuixScrollBehavior` and `PressFeedbackType.Sink` tactile press animations.

## Conversion Pipeline

```text
Source JPEG (MediaStore.setRequireOriginal)
   ├── Raw APP1 EXIF → JpegExifPatcher (Orientation → 1, updated W/H, MakerNote intact)
   ├── ImageDecoder (orientation-corrected, scaled via ResolutionCalculator)
   │      ├── Base Bitmap → Jetpack HeifWriter (hardware HEVC grid + patched EXIF)
   │      └── Gainmap (API 34+) → HeifWriter + Iso21496MetadataEncoder → HeicGainmapMuxer (tmap)
   ├── Self-Verification (ImageDecoder re-decode check; HDR auto-fallback to SDR)
   └── MediaStore Commit (IS_PENDING, original folder, DATE_TAKEN) → Optional Trash Request
```

## Build from Source

### Prerequisites
- JDK 17+
- Android SDK (`compileSdk 37.2`, `build-tools 37.0.0`, `minSdk 33`)

### Commands

```bash
# Run unit tests, lint, and build debug + R8 release APKs
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease --no-daemon

# Install debug build onto a connected Xiaomi device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Release Pipeline

`release.yml` supports both **GitHub Actions manual dispatch** and **`v*` tag pushes**, verifies APK signatures via `apksigner`, extracts release notes from [CHANGELOG.md](CHANGELOG.md), and attaches `HyperHeic-v<version>.apk`, `SHA256SUMS.txt`, and `mapping.txt`. See [docs/RELEASING.md](docs/RELEASING.md) for full details and signing secret setup.

## Acknowledgements

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) — Authentic HyperOS Compose UI library.
- [AndroidX HeifWriter](https://developer.android.com/jetpack/androidx/releases/heifwriter) — Hardware-accelerated HEIF/HEIC encoding.

## Disclaimer

HyperHeic is an independent, community-maintained open-source project and is **not affiliated with, endorsed by, or sponsored by Xiaomi Inc.**

## License

Licensed under the [Apache License 2.0](LICENSE).
