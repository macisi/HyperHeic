# Changelog

All notable changes to this project will be documented in this file.

## [1.1.0] - 2026-12-24

### Added
- **Redesigned HyperOS 4 App Icon (Direction A)**: Layered liquid-glass double-card silhouette on a vibrant diagonal HyperBlue gradient with ambient specular glow, organic curved horizon, inward-compression emblem, refined monochrome icon, and matching notification status icon.
- **Motion Photo (Live Photo) Protection**: Detects Xiaomi/Android Motion Photo JPEGs (`GCamera:MotionPhoto`, `MicroVideo`, `MiCamera:LivePhoto`, `MVIMG_`/`LIVE_` prefixes), marks them with a `Live` badge, and safely skips them by default so embedded videos are never lost.
- **Display P3 Wide-Gamut ICC Preservation**: Extracts multi-chunk `APP2 ICC_PROFILE` segments and injects `colr(prof)` boxes into both SDR and Ultra HDR HEIC outputs to prevent desaturated Leica tones.
- **Background Foreground Service & Live Updates**: Runs batch conversions inside a `dataSync` foreground service with Android 16/17 `Notification.ProgressStyle` Live Updates promotion and compact HyperOS Super Island metadata (`miui.focus.param`), surviving app switches and screen locks.
- **Xiaomi Gallery Share Intake**: Registers `ACTION_SEND` and `ACTION_SEND_MULTIPLE` (`image/*`) so users can share directly from Gallery into HyperHeic, plus an "Open in Gallery" action on completion.
- **Sort, Duplicate Detection & Photo Details**: Sort by date or largest size, mark JPEGs that already have matching `.heic` outputs, skip already-converted/Live items during Select All, show estimated space savings on the floating toolbar, and long-press any thumbnail to inspect metadata & estimated HEIC output.
- **About & Privacy Card**: Displays version, offline zero-network guarantee, Apache-2.0 repo link, and editable Leica watermark note inside Settings.
- **Baseline Profile Installer & Pure 64-bit ABI**: Bundles `androidx.profileinstaller` and restricts native libs to 16KB-aligned `arm64-v8a`.

### Changed
- **Adaptive Layout & Freeform Support**: Uses `GridCells.Adaptive`, bounded `680.dp` readable width on tablets/foldables, compact non-expanding top bar when window height < `540.dp`, and `rememberSaveable` for modal state continuity.
- **Fair Memory Optimization**: Immediately recycles full-size bitmaps before Gainmap encoding/muxing, downsamples HEIC verification before fallback, sizes thumbnail LRU dynamically, and evicts caches on `onTrimMemory` / `onLowMemory`.
- **Dark Mode Cold Start**: Added `values-night/themes.xml` (`#000000` window background) to eliminate white launch flash in dark mode.
- **Lifecycle & Haptics**: Re-checks gallery permissions on `ON_RESUME`, enforces tabular numerals (`tnum`), adds `AnimatedContent` hero stat transitions, and integrates HyperOS-friendly tactile feedback.
- Replaced deprecated string-based `TextField` in Settings with `TextFieldState` and added quick long-edge preset chips (`2560 / 3072 / 3840 / 4096 / 6144`).

### Fixed
- Pre-checks free storage space via `StatFs` before starting large batch conversions.
- Added `android:enableOnBackInvokedCallback="true"` and `android:resizeableActivity="true"` for Android 15–17 predictive back and multi-window compliance.

## [1.0.0] - 2026-12-24

### Added
- Batch JPEG → HEIC conversion tailored for Xiaomi HyperOS 8K captures (including *Legend Moment / 传奇一瞬*).
- Auto-scan with filters (`> 4K`, `≥ 5 MB`, `All JPEG`, `Camera only`) plus manual Photo Picker support.
- Resolution presets (`4K (4096px)`, `50% scale`, `Original size`, `Custom long edge`) with even-dimension alignment and HEIC quality slider (`60–98`).
- Lossless in-place APP1 EXIF patcher (`II`/`MM` TIFF) updating orientation and dimensions while preserving Xiaomi/Leica MakerNotes, GPS, and capture timestamps.
- Experimental ISO/IEC 21496-1 `tmap` Ultra HDR gainmap preservation (Android 14+) with decode verification and automatic SDR fallback.
- Safe original handling switch (`Move to Trash` via `MediaStore.createTrashRequest` or `Keep originals`).
- Per-batch and cumulative space-savings statistics.
- Authentic HyperOS 4 UI powered by `compose-miuix-ui/miuix` `0.9.5-rc06` (Liquid Glass, G2 squircles, collapsing large title, SurfaceFlinger hardware blur).
- Full English and Simplified Chinese localization (`en` / `zh-rCN`).
- R8 release minification, Gradle Version Catalog, Apache-2.0 license, community templates, and GitHub Actions CI/CD workflows.
