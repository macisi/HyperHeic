# HyperHeic (澎湃轻图)

<p align="left">
  <a href="README_zh.md">简体中文</a> · <strong>English</strong>
</p>

[![CI](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml/badge.svg)](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-13%2B%20(API%2033%2B)-0D84FF.svg)](https://developer.android.com)
[![HyperOS](https://img.shields.io/badge/Design-HyperOS%204%20(Miuix)-0D84FF.svg)](https://github.com/compose-miuix-ui/miuix)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)](https://kotlinlang.org)

<p align="center">
  <img src="docs/screenshots/hero-banner.png" alt="HyperHeic Hero Banner" width="100%" />
</p>

An open-source, **100% offline** Android utility crafted for **Xiaomi HyperOS** users to batch-convert oversized **8K JPEG** photos (such as *Legend Moment / 传奇一瞬* captures) into compact **HEIC** images with flexible resolution scaling, full EXIF/MakerNote & **Display P3** preservation, **Motion Photo** protection, **Ultra HDR** gainmap muxing, background Live Updates, and a native **HyperOS 4** design language.

---

## Screenshots

| Light Mode & Selection | OLED Dark & Liquid Toast | Photo Details & P3 Check | Summary & Ultra HDR ✓ |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/main-light.png" width="200" /> | <img src="docs/screenshots/main-dark.png" width="200" /> | <img src="docs/screenshots/photo-detail.png" width="200" /> | <img src="docs/screenshots/conversion-summary.png" width="200" /> |

<p align="center">
  <img src="docs/screenshots/settings-sheet.png" alt="HyperOS 4 Settings Sheet" width="260" />
</p>

---

## Why HyperHeic?

Xiaomi's default camera mode shoots compact **4K HEIC** images, while special modes like *Legend Moment* output **8K JPEGs** that quickly consume tens of gigabytes of storage. **HyperHeic** brings those captures back in line with your camera gallery—real-world **33.7 MB → 1.6 MB (-95%)** on Xiaomi 18 Pro Max, same timeline, original EXIF/P3/HDR, and zero cloud uploads.

## Key Features

- **Smart Auto-Scan, Sort & Duplicate Detection**: Scans `DCIM/Camera` for large JPEGs (`> 4K`, `≥ 5 MB`, or `All JPEG`, `Camera only`), sorts by **Newest** or **Largest**, marks JPEGs that already have matching `.heic`/`.avif` outputs, and supports manual Photo Picker + **Xiaomi Gallery share intake** (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`).
- **Progressive-Disclosure Settings & Scenarios**: 3 one-tap scenarios (**Balanced** 4K·Q90, **Full-res HQ** Orig·Q92, **Max savings** 4K·Q82), 3 everyday controls with contextual quality labels (`512–16384px` even-aligned, never upscaled), and a collapsible **Pro & imaging options** panel (Hardware Fast vs. Software HQ encoder, experimental full-range **AVIF** output, Motion/EXIF/P3/HDR switches).
- **A/B Synchronized Zoom Compare & On-Device SSIM/PSNR**: Tap any converted result row (or its `Compare` pill) before trashing originals to inspect original JPEG vs. HEIC/AVIF with split-curtain drag or hold-to-compare, synchronized `1×–4×` pinch-to-zoom, and human-readable perceptual tier + BT.709 SSIM/PSNR metrics.
- **Full-Range Color Accuracy & Display P3**: Streaming Full-Range BT.601 (`0–255`) YUV420 pipeline (`YuvConverter`) matching Xiaomi native camera HEIC without Display P3→sRGB gamut wash-out, plus `essential` Display P3 `colr(prof)` binding across the primary grid, base tiles, and Ultra HDR `tmap`.
- **Anti-Bloat Safety Valve**: Automatically skips committing outputs that are equal to or larger than the source JPEG, leaving originals untouched and excluded from Trash.
- **Motion Photo (Live Photo) Protection**: Detects embedded-video JPEGs (`GCamera:MotionPhoto`, `MicroVideo`, `MiCamera:LivePhoto`, `MVIMG_`/`LIVE_` prefixes), tags them with a `Live` badge, and skips them by default so moving moments are never lost.
- **Lossless EXIF & Timeline Preservation**: Patches `Orientation → 1` and image dimensions directly inside the original APP1 `Exif\0\0` block (keeping Xiaomi/Leica MakerNotes, GPS, and `DATE_TAKEN`).
- **Ultra HDR Gainmap Support (Android 14+)**: Encodes ISO/IEC 21496-1 `tmap` derived items via `HeicGainmapMuxer`, verifies decoding with downsampled `ImageDecoder` checks, and safely falls back to SDR if unsupported.
- **Background Foreground Service & Live Updates**: Runs large batches in a `dataSync` foreground service with Android 16/17 `Notification.ProgressStyle` Live Updates promotion and compact HyperOS Super Island metadata (`miui.focus.param`).
- **Safe Original Handling & Details**: Toggle between **Keep originals** and **Move to Trash** (`MediaStore.createTrashRequest`, recoverable in Gallery Trash). Long-press any photo to inspect dimensions, megapixels, P3/HDR/Live tags, and estimated output size.
- **100% Offline, Lean & 16 KB Ready**: Zero `INTERNET` permission, pure `arm64-v8a`, **16 KB page-aligned** native libs, dynamic `LruCache` with `onTrimMemory` eviction, and **`~4.0 MB`** signed release APK.

## HyperOS 4 Design Language

Built purely with [`compose-miuix-ui/miuix`](https://github.com/compose-miuix-ui/miuix) (`0.9.5-rc06`)—no Material 3 mixup:
- **Liquid Glass & Hardware Blur**: `GlassTopAppBar` with progressive blur, `GlassIconButton`, `GlassSegmentedTabRow`, `GlassFloatingToolbar`, `HyperGlassToast`, plus `WindowDialog` / `WindowBottomSheet` with SurfaceFlinger `FLAG_BLUR_BEHIND`.
- **Clean HyperOS 4 Palette**: Crisp `#F7F7F7` Light and `#000000` OLED Dark themes with `#3482FF` HyperBlue accents and dark cold-start splash theme (`values-night/themes.xml`).
- **G2 Continuous Squircles, Iconography & Sculpted Glass Icon**: Custom `HyperSquircleShape` across cards/cells/badges, native HyperOS 4 (`MiuixIcons.Symbol`) iconography across Settings, Stats, toolbar, details, and compare views, tactile haptic feedback, adaptive foldable/tablet/freeform layout, and a sculptural luminous layered-glass launcher icon with monochrome companion.

## Conversion Pipeline

```text
Source JPEG (MediaStore.setRequireOriginal)
   ├── Single-pass JpegMetadataInspector → APP1 EXIF, XMP Motion Photo / HDR check, APP2 ICC (Display P3)
   ├── ImageDecoder (orientation-corrected, scaled via ResolutionCalculator, mutable P3 raw-channel safe)
   │      ├── Base Bitmap → YuvConverter (Full-Range BT.601 I420) → HeifWriter / AvifWriter + patched EXIF → recycle()
   │      └── Gainmap (API 34+) → Full-Range I420 → Iso21496MetadataEncoder → HeicGainmapMuxer (tmap + essential colr/prof)
   ├── Downsampled Self-Verification (ImageDecoder) + Anti-Bloat Check (skip if output >= source)
   └── MediaStore Commit (IS_PENDING, original folder, DATE_TAKEN) → Optional A/B SSIM Compare → Trash Request
```

## Build from Source

### Prerequisites
- JDK 17+
- Android SDK (`compileSdk 37.2`, `build-tools 37.0.0`, `minSdk 33`)

```bash
# Run unit tests, lint, and build R8 signed release APK
./gradlew testDebugUnitTest lintDebug assembleRelease -PreleaseVersion=1.2.0 --no-daemon

# Install release build onto a connected Xiaomi device
adb install -r app/build/outputs/apk/release/app-release.apk
```

See [docs/RELEASING.md](docs/RELEASING.md) for CI/CD release automation and [CHANGELOG.md](CHANGELOG.md) for version history.

## Acknowledgements

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) — Authentic HyperOS Compose UI library.
- [AndroidX HeifWriter](https://developer.android.com/jetpack/androidx/releases/heifwriter) — Hardware-accelerated HEIF/HEIC encoding.

## Disclaimer

HyperHeic is an independent, community-maintained open-source project and is **not affiliated with, endorsed by, or sponsored by Xiaomi Inc.**

## License

Licensed under the [Apache License 2.0](LICENSE).
