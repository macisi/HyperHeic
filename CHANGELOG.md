# Changelog

All notable changes to this project will be documented in this file.

## [1.2.0] - 2026-12-24

### Added
- **A/B Synchronized Zoom Compare (`PhotoCompareDialog`)**: Tap any converted result row (or its `Compare` pill) before trashing originals to inspect original JPEG vs. converted HEIC/AVIF with split-curtain drag or hold-to-compare, synchronized `1×–4×` pinch-to-zoom & pan, and quick zoom chips.
- **On-Device Objective Quality Metrics (`QualityMetricsCalculator`)**: Computes BT.709 luminance **SSIM (8×8 block)** and **PSNR (dB)** directly inside the compare dialog with perceptual tier badges (`Near-lossless` / `High fidelity` / `Balanced`).
- **One-Tap Quality Scenarios**: Added `Full-res HQ` (Original · Q92 · Hardware), `Balanced` (4K · Q90 · Hardware), and `Max savings` (4K · Q82 · Hardware) scenario cards at the top of Settings, keeping `Software HQ` decoupled in Pro options.
- **Anti-Bloat Safety Valve**: Automatically skips committing an output if the encoded file is equal to or larger than the source JPEG, keeping the original untouched and excluded from Trash.
- **Encoder Engine Switch (`EncoderPreference`)**: Choose between `Hardware (Fast)` and `Software HQ` (`SOFTWARE_ENCODER_PREFERRED` + `CONSTANT_QUALITY_MODE_PREFERRED`) for improved shadow & fine-texture retention.
- **Experimental Full-Range AVIF Output (`AvifWriter`)**: Zero-extra-dependency full-range AVIF encoding (matching Display P3 / SDR without `BT.2020 PQ` shifts), automatic `.avif` dedup scanning, and dynamic MIME handling for `Open in Gallery`.

### Fixed
- **Color Accuracy Fix (Full-Range YUV420 + Complete `colr(prof)` Binding)**: Switched `HeifWriter` / `AvifWriter` from TV-range (`16–235`) `INPUT_MODE_BITMAP` to streaming full-range BT.601 (`0–255` `pc`) `INPUT_MODE_BUFFER` matching Xiaomi native camera HEIC, and bound Display P3 `colr(prof)` with `essential = true` to the primary grid, all base tiles, and Ultra HDR `tmap` items so wide-gamut & HDR renders accurately.

### Changed
- **Progressive-Disclosure Settings & Plain-Language Copy**: Reorganized Settings into 3 layers — plain-language scenario cards, 3 everyday essentials with dynamic quality labels (e.g. `90 · Near-lossless`), and a collapsible `Pro & imaging options` card whose expanded state persists across sessions. Inverted `PhotoCompareDialog` hierarchy to lead with the human-readable quality tier above `SSIM / PSNR`, and decluttered `StatsCard` summary to eliminate mid-word truncation.
- **Native HyperOS 4 Iconography Refresh**: Added consistent `MiuixIcons.Symbol` iconography across Settings rows/scenarios/about card, `StatsCard`, main toolbar & floating action button, photo grid badges, `PhotoDetailDialog`, and `PhotoCompareDialog`.
- Updated `FormatUtils.estimateHeicOutputBytes` to reflect AVIF compression efficiency and show engine/format badges across `StatsCard` and `BatchSummaryDialog`.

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
