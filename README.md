<!-- GLOW-LABS-README-HERO:START -->
<p align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=waving&height=220&section=header&color=0%3A0F172A%2C100%3A16A34A&text=Glow%20Updater&fontSize=54&fontColor=FFFFFF&fontAlignY=36&desc=Find%20updates.%20Verify%20APKs.%20Install%20with%20confidence.&descAlignY=60&animation=fadeIn" alt="Glow Updater banner" />
</p>
<p align="center">
  <a href="https://github.com/Vvixek-Personal/Glow-Updater"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Glow-Updater?style=for-the-badge&logo=github&label=stars" alt="GitHub stars" /></a>
  <img src="https://img.shields.io/github/commit-activity/t/Vvixek-Personal/Glow-Updater?style=for-the-badge&logo=git&label=commit%20activity" alt="Commit activity" />
  <img src="https://img.shields.io/github/forks/Vvixek-Personal/Glow-Updater?style=for-the-badge&logo=github&label=forks" alt="Forks" />
  <img src="https://img.shields.io/github/issues/Vvixek-Personal/Glow-Updater?style=for-the-badge&logo=github&label=issues" alt="Open issues" />
  <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Glow-Updater/main?style=for-the-badge&logo=github&label=last%20commit" alt="Last commit" />
  <img src="https://img.shields.io/github/contributors/Vvixek-Personal/Glow-Updater?style=for-the-badge&logo=github&label=contributors" alt="Contributors" />
  <img src="https://img.shields.io/github/repo-size/Vvixek-Personal/Glow-Updater?style=for-the-badge&label=repository%20size" alt="Repository size" />
  <img src="https://img.shields.io/github/languages/top/Vvixek-Personal/Glow-Updater?style=for-the-badge&label=primary%20language" alt="Primary language" />
</p>
<p align="center">
  <a href="https://github.com/Vvixek-Personal/Glow-Updater"><img src="https://img.shields.io/badge/EXPLORE-REPOSITORY-161B22?style=for-the-badge&logo=github&logoColor=white" alt="Explore repository" /></a>
  <a href="https://github.com/Vvixek-Personal/Glow-Updater/issues"><img src="https://img.shields.io/badge/REPORT-AN_ISSUE-E5322D?style=for-the-badge" alt="Report an issue" /></a>
  <a href="https://github.com/Vvixek-Personal/Glow-Updater/releases"><img src="https://img.shields.io/badge/VIEW-RELEASES-238636?style=for-the-badge&logo=github&logoColor=white" alt="View releases" /></a>
</p>
<p align="center"><strong>Vivek Singh · Glow Labs</strong> &nbsp; <img src="https://img.shields.io/badge/DOCS-26%20DEC%202026-64748B?style=flat-square" alt="Documentation refreshed 26 December 2026" /></p>
<!-- GLOW-LABS-README-HERO:END -->

# Glow Updater

**Author:** Vivek Singh — **Glow Labs**  
**Application ID:** `com.glowlabs.updater`

Glow Updater is a native Android application update manager powered by **GitHub Releases**. It gives users a clean, iOS-inspired update hub for installed Glow Labs applications and any custom public GitHub repository distributing signed APK assets.

> **Install an app once. Glow Updater handles update discovery, verification, and guided installation from then on.**

---

## Features

- **Automatic Installed-App Discovery** — Matches installed packages against a central Glow Labs catalog using targeted Android 11+ (`<queries>`) package visibility.
- **GitHub Releases Integration** — Checks public repositories with conditional HTTP **ETags** (`If-None-Match`), rate-limit header awareness (`X-RateLimit-Remaining`, `X-RateLimit-Reset`), and prerelease channel opt-in.
- **APK Security & Verification Pipeline** — Before launching Android's installer, every downloaded APK is verified for:
  - Valid archive parsing
  - Exact package ID match
  - Downgrade rejection via `versionCode`
  - Signing-certificate SHA-256 compatibility (including API 28+ signing-key rotation lineage)
  - Optional catalog pinned certificate fingerprint
  - Published SHA-256 checksum from release notes or `.sha256` sidecar assets
- **Update All Queue** — Downloads and verifies multiple available updates sequentially with per-app progress, speed, ETA, cancellation, and retry.
- **User-Confirmed Android Installation** — Uses Android's `PackageInstaller` session API with explicit user confirmation. Never installs silently or weakens Android security.
- **Background Update Checks** — Configurable periodic WorkManager scheduling (6h / 12h / Daily / Weekly) respecting network constraints and battery state.
- **Persistent Local Storage** — Room database stores monitored apps, cached releases, download history, activity timeline, and HTTP ETag cache; DataStore manages user preferences.
- **Remote Catalog Management** — Versioned HTTPS JSON catalog with optional SHA-256 integrity verification and safe fallback caching.

---

## Technology Stack

- **Kotlin** + **Jetpack Compose** (Material 3 customized with an iOS-inspired design system)
- **Bundled Typography:** Inter & JetBrains Mono
- **Networking:** Retrofit 2, OkHttp 4, Moshi (KSP codegen)
- **Persistence:** Room 2.7 (KSP), DataStore Preferences
- **Background Work:** AndroidX WorkManager
- **Platform APIs:** `PackageManager`, `PackageInstaller`, `FileProvider`, `NotificationManager`

---

## Initial Catalog Configuration

The bundled catalog (`app/src/main/assets/default_catalog.json`) prepares entries for:
- **LUMA**
- **Financer Pro**
- **WideQR Scanner**
- **Glow Updater**

> **Glow Updater self-update is configured:** `com.glowlabs.updater` → `Vvixek-Personal/Glow-Updater`. The LUMA, Financer Pro, and WideQR entries are still marked with `"verifiedIdentifiers": false`; verify their real package IDs and repository slugs before relying on those entries. You can also edit or add repositories directly inside the app via **Apps → +**.

---

## Architecture

See [ARCHITECTURE.md](ARCHITECTURE.md) for the module overview and security verification flow.

---

## Building & Release Signing

```bash
# Debug APK
./gradlew :app:assembleDebug

# Unit & Robolectric Tests
./gradlew :app:testDebugUnitTest

# Signed Release APK (supply credentials via environment variables)
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD=... \
KEY_PASSWORD=... \
./gradlew :app:assembleRelease
```

## Repository-First Auto Discovery

Paste any GitHub repository URL (`https://github.com/owner/repo` or `owner/repo`) from the Dashboard or Apps screen. Glow Updater automatically:
1. Detects Android project structure (`build.gradle(.kts)`, `AndroidManifest.xml`, APK release assets).
2. Extracts `applicationId`, `app_name`, `versionCode`, `versionName`, icon, and latest GitHub Release details.
3. Prompts for a **GitHub Personal Access Token** (encrypted with Android Keystore AES-256-GCM) if the repository is private.
4. Shows a confirmation sheet with any missing fields editable inline.

## Release signing and certificate continuity

See **[docs/SIGNING_AND_RELEASES.md](docs/SIGNING_AND_RELEASES.md)** for guidance on keeping a permanent APK signing key, checking certificate fingerprints and avoiding update failures caused by signing-key changes.

The current GitHub Actions workflow is a verification and debug-build workflow only. It does not read release-signing secrets, sign a distributable release APK or publish GitHub Releases. The guide explains the local signing configuration for a release build; keep keystores and passwords outside the repository.

Never commit keystores or signing passwords to GitHub.

---

## Security & Distribution Notes

- **Encrypted optional tokens:** Private repo PATs are encrypted locally via Android Keystore AES-256-GCM and sent exclusively to GitHub HTTPS hosts.
- **Package visibility:** Uses targeted `<queries>` declarations in `AndroidManifest.xml` rather than `QUERY_ALL_PACKAGES` by default.
- **`REQUEST_INSTALL_PACKAGES`:** Required for direct third-party APK update handoff via `PackageInstaller`. If distributing on Google Play, review Play's restricted-permission policy for self-updating/app-installer apps.
- **WorkManager timing:** Periodic checks are best-effort and may be deferred by Android Doze and battery optimization.

---

## License

Copyright © Glow Labs — Vivek Singh.


---

## Continuous integration and releases

The workflow at [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) runs on pushes to `main`, pull requests targeting `main`, and manual **workflow_dispatch** runs. It:

1. Sets up JDK 17 and Gradle.
2. Runs unit and Robolectric tests with `./gradlew :app:testDebugUnitTest`.
3. Builds a debug APK with `./gradlew :app:assembleDebug`.
4. Uploads the APK as the `glow-updater-debug-apk` workflow artifact for 14 days.

This CI workflow does **not** run on a schedule, create version tags, build a signed release APK or publish GitHub Releases. Previously published releases are not changed by CI or by this README update. For a manually signed release build, supply the persistent signing credentials locally and run:

```bash
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD='your-keystore-password' \
KEY_PASSWORD='your-key-password' \
./gradlew :app:assembleRelease
```

The release signing configuration uses the `upload` key alias. Verify the output APK's certificate before distributing it, and keep the same signing key for every update to an installed app.

## Maintainer & project links

> **Documentation refreshed:** 26 December 2026. This README was checked against the current `main` branch; use the linked Releases page to confirm which packaged builds are published.

Maintained by **Vivek Singh** · **Glow Labs**.

- **Repository:** [Glow-Updater](https://github.com/Vvixek-Personal/Glow-Updater)
- **Issues and feedback:** [Open an issue](https://github.com/Vvixek-Personal/Glow-Updater/issues)
- **Releases:** [View all releases](https://github.com/Vvixek-Personal/Glow-Updater/releases)
- **GitHub profile:** [@Vvixek-Personal](https://github.com/Vvixek-Personal)

© 2026 Vivek Singh · Glow Labs.

## Connect with me

- **GitHub:** [@Vvixek-Personal](https://github.com/Vvixek-Personal)
- **Studio:** Glow Labs
