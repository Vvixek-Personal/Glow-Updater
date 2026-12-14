# Persistent APK Signing & Certificate Continuity

**Glow Labs — Vivek Singh**

## Why "Signing certificate mismatch" happens

Android enforces a strict security guarantee: an APK update can replace an installed app **only if it is signed by the same signing certificate** (or a valid API 28+ signing-key rotation lineage).

If a GitHub Actions workflow generates a fresh debug keystore on each run, every published APK has a **different certificate fingerprint**, so Glow Updater and Android PackageInstaller both correctly reject it with:

> `Verification Rejected — Signing certificate mismatch.`

---

## Preparing a persistent release key

### 1. Create or locate the permanent keystore

Keep one permanent keystore for this app and back it up securely outside the repository.

```bash
keytool -genkeypair -v \
  -keystore release-app.jks \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias upload
```

Do not generate a new key for each update. Losing the original key can prevent Android from accepting a future APK as an in-place update.

### 2. Inspect the certificate fingerprint

```bash
keytool -list -v -keystore release-app.jks -alias upload | grep SHA256
# Or inspect an APK that has already been published:
apksigner verify --print-certs existing-release.apk
```

Keep a record of the SHA-256 certificate fingerprint so every future release can be checked against it.

### 3. Configure a local release build

The app's Gradle release signing configuration reads these environment variables:

| Variable | Purpose |
| --- | --- |
| `KEYSTORE_PATH` | Path to the persistent `.jks` or `.keystore` file |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Password for the `upload` key alias |

Keep these values in a password manager or a secure local environment. Do not commit signing credentials or keystore files to GitHub.

### 4. Verify the APK before distribution

Build the signed APK with the local release configuration, then verify it:

```bash
KEYSTORE_PATH=/path/to/release-app.jks \
STORE_PASSWORD='your-keystore-password' \
KEY_PASSWORD='your-key-password' \
./gradlew :app:assembleRelease

apksigner verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

Compare the reported certificate fingerprint with the one used by the previously distributed version. Do not distribute an APK signed with a different key as an in-place update.

---

## Current GitHub Actions behavior

The active workflow is `.github/workflows/android-ci.yml`. It runs on pushes to `main`, pull requests targeting `main`, and manual workflow-dispatch events. It runs unit and Robolectric tests, assembles a debug APK, and uploads the `glow-updater-debug-apk` artifact for 14 days.

The current workflow does **not** run on a schedule, create version tags, access release-signing secrets, verify a release certificate or publish GitHub Releases. Previously published releases and assets are not modified by this CI workflow.

A CI debug APK is a test build. Do not use it as an update to an installed release-signed copy of the app.
