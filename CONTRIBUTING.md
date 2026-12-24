# Contributing to HyperHeic

Thank you for contributing to HyperHeic (澎湃轻图)!

## Getting Started

1. Fork and clone the repository.
2. Install JDK 17+ and Android SDK (`compileSdk 37.2`, `build-tools 37.0.0`).
3. Verify your environment passes:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon
   ```

## Guidelines

- **Design Language**: Follow Xiaomi HyperOS 4 design patterns via `compose-miuix-ui/miuix` components. Avoid mixing `androidx.compose.material3` widgets into screens.
- **Localization**: Keep all user-visible text in `res/values/strings.xml` (English) and `res/values-zh-rCN/strings.xml` (Simplified Chinese).
- **Privacy First**: Do not add `INTERNET` or telemetry SDKs. HyperHeic is 100% offline by design.
- **Tests**: Add or update unit tests under `app/src/test/java/io/github/macisi/hyperheic/` when changing resolution math, EXIF patching, ISO 21496-1 encoding, or ISOBMFF muxing.
- **Commits**: Use Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`).
