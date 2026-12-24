# Security Policy

## Privacy-by-Design

HyperHeic operates **100% offline** and declares **no `INTERNET` permission** in `AndroidManifest.xml`. Your photos, EXIF data, and GPS coordinates never leave your device.

## Supported Versions

| Version | Supported |
| ------- | --------- |
| `1.0.x` | Yes       |

## Reporting a Vulnerability

If you discover a security vulnerability (for example, a malformed-file crash in the EXIF patcher or ISOBMFF muxer, or unsafe MediaStore handling), please report it privately via [GitHub Security Advisories](https://github.com/macisi/HyperHeic/security/advisories/new) instead of opening a public issue.

Please include:
- Steps to reproduce
- Xiaomi device model, HyperOS version, and Android version
- Sample crash stack trace (strip personal photo metadata if sharing a file)
