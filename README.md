<p align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=waving&height=190&section=header&color=0%3A052E16%2C100%3A22C55E&text=Glow%20Updater&fontSize=52&fontColor=FFFFFF&fontAlignY=38&desc=Find%20Android%20updates.%20Verify%20APKs.%20Install%20with%20confidence.&descAlignY=60&animation=fadeIn" alt="Glow Updater banner">
</p>
<p align="center"><a href="https://github.com/Vvixek-Personal/Glow-Updater"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Glow-Updater?style=flat-square&logo=github&label=stars" alt="GitHub stars"></a>
  <img src="https://img.shields.io/github/commit-activity/m/Vvixek-Personal/Glow-Updater?style=flat-square&logo=git&label=commit%20activity" alt="Monthly commit activity">
  <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Glow-Updater?style=flat-square&logo=github&label=last%20updated" alt="Last commit">
  <a href="https://github.com/Vvixek-Personal/Glow-Updater">Repository</a> · <a href="https://github.com/Vvixek-Personal/Glow-Updater/issues">Issues and feedback</a>
</p>

<div align="center">

# Glow Updater

### Find Android updates. Verify APKs. Install with confidence.

**Vivek Singh · Glow Labs**

</div>

---

## Overview

Glow Updater is a repository-powered Android app update manager. Connect an app to a GitHub repository that publishes APK assets through Releases, check for compatible versions, download the selected APK and hand installation to Android.

You choose which apps to track. The app picker can help prefill details for an installed app, but Glow Updater does not silently add every installed app.

## Update flow

1. **Add an app:** enter its display name, Android package ID and GitHub repository.
2. **Choose a source:** enter an <code>owner/repo</code> value or paste a GitHub repository URL.
3. **Select a channel:** track stable releases or opt into prereleases.
4. **Check for updates:** compare release information with the installed app.
5. **Download and verify:** inspect the APK before enabling the install action.
6. **Confirm installation:** Android's Package Installer asks the user to approve the installation.

## Safety and verification

Before offering the install action, the verification pipeline can check:

- APK archive parsing and package identity.
- Version code and downgrade protection.
- Signing-certificate SHA-256 compatibility with the installed app, including supported signing-key rotation lineage.
- An optional pinned certificate fingerprint configured for an app.
- A published SHA-256 checksum in release notes or a <code>.sha256</code> sidecar asset, when provided.

A failed verification blocks the install handoff and records the rejection reason. Glow Updater does not silently install or replace apps; Android's installer remains in control.

## App management and downloads

- Search and filter tracked apps.
- Separate installed apps from catalog-only entries.
- View app details and release history.
- Review activity and download history.
- Select sequential multi-app update queues.
- Track download progress, speed and estimated time.
- Cancel or retry transfers.
- Optionally schedule background update checks through WorkManager.

GitHub release requests account for ETags and rate-limit headers. Background work is best-effort and may be deferred by Android power and network policies.

## Technology

| Layer | Technology |
|---|---|
| Language and UI | Kotlin · Jetpack Compose · Material 3 |
| Navigation and state | Navigation Compose · ViewModel · StateFlow |
| Networking | Retrofit · OkHttp · Moshi |
| Local database | Room |
| Preferences | DataStore |
| Background work | WorkManager |
| Platform integration | PackageManager · PackageInstaller · FileProvider |
| Tests | JUnit · Robolectric · Compose UI tests |

The interface includes light, dark and system themes, with Inter and JetBrains Mono typography.

## Build locally

### Requirements

- Android Studio with Android SDK Platform 36.
- JDK 17.
- Android 7.0 (API 24) or newer for installation.

~~~bash
git clone https://github.com/Vvixek-Personal/Glow-Updater.git
cd Glow-Updater
./gradlew :app:assembleDebug
~~~

Run unit tests:

~~~bash
./gradlew :app:testDebugUnitTest
~~~

The debug APK is generated under <code>app/build/outputs/apk/debug/</code>.

## Continuous integration and releases

The Android CI workflow runs for pushes to <code>main</code>, pull requests targeting <code>main</code> and manual workflow dispatch. It runs tests, builds a debug APK and uploads an Actions artifact with a 14-day retention period.

**CI is not release automation.** It does not run on a schedule, create version tags, sign a distributable APK or publish GitHub Releases. Existing releases are not changed by this workflow.

## Security notes

- APK installation is handed to Android's PackageInstaller and requires user confirmation.
- Optional repository tokens are stored using Android Keystore-backed encryption.
- Installed-app visibility follows Android package visibility rules.
- Periodic checks may be delayed by Doze, battery optimisation or network constraints.
- A matching checksum or signing certificate improves confidence but does not replace reviewing the source and release publisher.

For the module map and verification sequence, see [ARCHITECTURE.md](ARCHITECTURE.md).

---

## Connect with me

- **Developer:** Vivek Singh
- **Studio:** Glow Labs
- **GitHub:** [@Vvixek-Personal](https://github.com/Vvixek-Personal)
- **Project:** [Glow-Updater](https://github.com/Vvixek-Personal/Glow-Updater)

_No LICENSE file is currently included in this repository._

