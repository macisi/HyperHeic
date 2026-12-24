# Releasing HyperHeic

This guide documents how signed releases of **HyperHeic (澎湃轻图)** are built, verified, and published.

## Version Format

Release versions are passed via `-PreleaseVersion` (default `1.0.0`):

| Format | Example | `versionCode` | Pre-release |
| --- | --- | --- | --- |
| `X.Y.Z` | `1.0.0` | `10000` | No |
| `X.Y.Z-(alpha\|beta\|rc).N` | `1.1.0-rc.1` | `10100` | Yes |
| `preview-Y.Z` | `preview-1.2` | `102` | Yes |

## Required GitHub Secrets

Configure these secrets under **Settings → Secrets and variables → Actions**:

- `SIGNING_KEYSTORE_BASE64`: Base64-encoded PKCS12/JKS keystore
- `SIGNING_STORE_PASSWORD`: Keystore password
- `SIGNING_KEY_ALIAS`: Signing key alias
- `SIGNING_KEY_PASSWORD`: Signing key password

## Publishing via GitHub Actions

### Option A: Manual UI (`workflow_dispatch`)
1. Open **Actions → Release → Run workflow**.
2. Enter `version` (e.g. `1.0.0`).
3. Optionally provide custom Markdown `notes`; otherwise the workflow extracts `## [<version>]` from [CHANGELOG.md](../CHANGELOG.md) (or falls back to GitHub auto-generated notes).

### Option B: Git Tag (`v*`)
1. Update [CHANGELOG.md](../CHANGELOG.md) with a `## [X.Y.Z]` section and commit to `main`.
2. Push a matching tag:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

The `release.yml` workflow automatically:
- Runs `testDebugUnitTest`, `lintDebug`, and `assembleRelease` with R8 minification.
- Verifies the APK signature fingerprint via `apksigner` and package/version metadata via `aapt2`.
- Generates `SHA256SUMS.txt` and attaches `HyperHeic-v<version>.apk`, `SHA256SUMS.txt`, and `mapping.txt` to the GitHub Release.
- Marks `alpha`, `beta`, `rc`, and `preview-*` builds as pre-releases.

## Local Signed Build

Create a gitignored `keystore.properties` in the project root:

```properties
storeFile=/path/to/release.jks
storePassword=***
keyAlias=***
keyPassword=***
```

Then run:

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease -PreleaseVersion=1.0.0 --no-daemon
```

Verify the signature and package metadata:

```bash
"$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
"$ANDROID_HOME/build-tools/37.0.0/aapt2" dump badging app/build/outputs/apk/release/app-release.apk | head -n 3
```
