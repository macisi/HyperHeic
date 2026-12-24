# Changelog

All notable changes to this project will be documented in this file.

## [1.0.0] - 2026-12-24

### Added
- Batch JPEG → HEIC conversion tailored for Xiaomi HyperOS 8K captures (including *Legend Moment / 传奇一瞬*).
- Auto-scan with filters (`> 4K`, `≥ 5 MB`, `All JPEG`, `Camera only`) plus manual Photo Picker support.
- Resolution presets (`4K (4096px)`, `50% scale`, `Original size`, `Custom long edge`) with even-dimension alignment and HEIC quality slider (`60–98`).
- Lossless in-place APP1 EXIF patcher (`II`/`MM` TIFF) updating orientation and dimensions while preserving Xiaomi/Leica MakerNotes, GPS, and capture timestamps.
- Experimental ISO/IEC 21496-1 `tmap` Ultra HDR gainmap preservation (Android 14+) with decode verification and automatic SDR fallback.
- Safe original handling switch (`Move to Trash` via `MediaStore.createTrashRequest` or `Keep originals`).
- Per-batch and cumulative space-savings statistics.
- Authentic HyperOS 4 UI powered by `compose-miuix-ui/miuix` `0.9.5-rc06` (Liquid Glass, G2 squircles, Monet dynamic color, collapsing large title).
- Full English and Simplified Chinese localization (`en` / `zh-rCN`).
- R8 release minification, Gradle Version Catalog, Apache-2.0 license, community templates, and GitHub Actions CI/CD workflows.
