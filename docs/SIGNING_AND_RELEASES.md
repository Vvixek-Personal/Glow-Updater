# Persistent APK Signing & Certificate Continuity

**Glow Labs — Vivek Singh**

## Why "Signing certificate mismatch" happens

Android enforces a strict security guarantee: an APK update can replace an installed app **only if it is signed by the same signing certificate** (or a valid API 28+ signing-key rotation lineage).

If a GitHub Actions workflow generates a fresh debug keystore on each run, every published APK has a **different certificate fingerprint**, so Glow Updater and Android PackageInstaller both correctly reject it with:

> `Verification Rejected — Signing certificate mismatch.`

---

## Setting Up Persistent Signing for Every App Repo

### 1. Create or locate your app's permanent keystore

Keep **one permanent keystore per app** (or a single documented Glow Labs release keystore with separate key aliases per app). Back it up offline in a password manager.

```bash
keytool -genkeypair -v \
  -keystore release-app.jks \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias upload
```

### 2. Inspect the certificate SHA-256 fingerprint

```bash
keytool -list -v -keystore release-app.jks -alias upload | grep SHA256
# Or inspect an already-published APK:
apksigner verify --print-certs existing-release.apk
```

Strip colons and lowercase when storing in `EXPECTED_SIGNING_CERT_SHA256`.

### 3. Add GitHub Actions Secrets (per repository)

Never commit `.jks` files or passwords to Git. In each repository go to **Settings → Secrets and variables → Actions** and add:

| Secret | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Output of `base64 -w 0 release-app.jks` (or `base64 -i release-app.jks \| tr -d '\n'` on macOS) |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias (e.g., `upload`) |
| `RELEASE_KEY_PASSWORD` | Key password |
| `EXPECTED_SIGNING_CERT_SHA256` | Permanent certificate SHA-256 hex digest |

For multi-app repositories, use app-prefixed secrets (e.g., `LUMA_KEYSTORE_BASE64`, `FINANCER_KEYSTORE_BASE64`) and map them into the same job env variables via a matrix.

### 4. Automated CI Certificate Gate

`.github/workflows/android-ci.yml` refuses to publish a release unless:
1. All persistent keystore secrets exist (it **never** falls back to generating a temporary keystore).
2. The new APK's signer SHA-256 matches `EXPECTED_SIGNING_CERT_SHA256` (when set).
3. The new APK's signer SHA-256 matches the **previously published GitHub Release APK** (when one exists).
4. A matching `.sha256` sidecar checksum file is generated and attached alongside the APK.

---

## Recovery If an App Was Installed With a Temporary Key

If the original signing keystore used to build the currently installed APK is **permanently lost**, Android **cannot** update that installation with a new key—not even with rootless workarounds.

**Recovery options:**
1. **Preferred (if the original keystore still exists):** Locate the original `.jks` file (or local Android Studio `~/.android/debug.keystore` if it was a local debug install), upload it to `RELEASE_KEYSTORE_BASE64`, and re-cut the release.
2. **If the original key is permanently lost:**
   - Configure a permanent release keystore in GitHub Secrets first.
   - Publish a new signed release with that permanent keystore.
   - On affected devices: **back up user data**, uninstall the old incompatible build **once**, and install the new permanently signed build. All future updates will work seamlessly.


## Automatic 15-day release checks

The repository workflow checks for a release on the 1st and 16th of each month. It compares Android source/build files with the latest published GitHub Release and publishes only when source changes exist and at least 15 days have elapsed since that release. Pushes and pull requests still run the normal test/debug build; a scheduled run with no eligible source changes exits without publishing an APK.

A manual workflow run can publish immediately. Leave the release tag blank to let the workflow generate a versioned tag automatically. Every release uses a higher CI-derived `versionCode` and the same persistent signing secrets described above.
