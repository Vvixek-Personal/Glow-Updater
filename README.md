<!-- GLOW-LABS-README:START -->
<div align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=rect&height=220&color=0%3A052E16%2C55%3A166534%2C100%3A22C55E&text=GLOW%20UPDATER&fontSize=56&fontColor=FFFFFF&fontAlignY=42&desc=Know%20what%E2%80%99s%20new.%20Install%20with%20confidence.&descAlignY=68&animation=fadeIn" alt="Glow Updater — Know what's new. Install with confidence." />

  <h3>A repository-powered Android app update manager.</h3>
  <p>Connect an app to its GitHub repository, check Releases, verify APKs, and hand installation back to Android.</p>

  <p>
    <a href="https://github.com/Vvixek-Personal/Glow-Updater"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Glow-Updater?style=flat-square&logo=github&label=stars" alt="Stars"></a>
    <img src="https://img.shields.io/github/commit-activity/t/Vvixek-Personal/Glow-Updater?style=flat-square&logo=git&label=commits" alt="Commit activity">
    <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Glow-Updater?style=flat-square&logo=github&label=updated" alt="Last commit">
    <img src="https://img.shields.io/badge/ANDROID-API_24%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android API 24 and newer">
  </p>
  <p>
    <a href="https://github.com/Vvixek-Personal/Glow-Updater">Repository</a> ·
    <a href="https://github.com/Vvixek-Personal/Glow-Updater/blob/main/ARCHITECTURE.md">Architecture</a> ·
    <a href="https://github.com/Vvixek-Personal/Glow-Updater/issues">Issues</a>
  </p>
  <sub><strong>Vivek Singh · Glow Labs</strong></sub>
</div>
<!-- GLOW-LABS-README:END -->

---

## Why Glow Updater?

Glow Updater is designed to make GitHub-hosted Android app updates easier to manage without bypassing Android's installation protections.

You choose which apps to track and connect each one to a GitHub repository that publishes APK assets through Releases. Glow Updater checks for a compatible release, downloads the APK, performs verification checks, and then asks Android to handle the installation.

## The update flow

1. **Add an app** — enter its display name, Android package ID, and GitHub repository. You can type a repository as `owner/repo` or paste its GitHub URL.
2. **Optionally select an installed app** — the app picker can prefill the app name and package ID for a visible installed app. It does not silently add every installed app.
3. **Choose a release channel** — track stable releases or opt into prereleases.
4. **Check for updates** — Glow Updater reads the repository's GitHub Releases and compares the published version with the installed app.
5. **Download and verify** — the APK is checked before the install action is made available.
6. **Confirm installation** — Android's Package Installer presents the user confirmation. Glow Updater does not silently install APKs.

## Built for safer APK updates

### Verification checks

Before offering the install action, the verification pipeline can check:

- APK archive parsing and package identity
- Version code and downgrade protection
- Signing-certificate SHA-256 compatibility with the installed app, including supported signing-key rotation lineage
- An optional pinned certificate fingerprint from the app entry
- A published SHA-256 checksum in release notes or a `.sha256` sidecar asset, when provided

A failed verification blocks the install handoff and records the rejection reason.

### Download and release handling

- GitHub Releases integration with conditional ETag requests
- GitHub rate-limit header awareness
- Stable and prerelease channel selection
- Sequential multi-app update queue
- Per-app progress, transfer speed, ETA, cancellation, and retry
- Optional background checks scheduled through WorkManager

### Local app management

- Search and filter tracked apps
- Separate installed apps from catalog-only entries
- View app details and release history
- Activity timeline and download history
- Room-backed local records and DataStore preferences

## Technology

| Layer | Technology |
|---|---|
| Language and UI | Kotlin · Jetpack Compose · Material 3 |
| Navigation and state | Navigation Compose · ViewModel · StateFlow |
| Networking | Retrofit · OkHttp · Moshi |
| Local database | Room |
| Preferences | DataStore |
| Background work | WorkManager |
| Images | Coil |
| Platform integration | PackageManager · PackageInstaller · FileProvider |
| Tests | JUnit · Robolectric · Compose UI tests |

The interface includes an iOS-inspired light, dark, and system theme, with Inter and JetBrains Mono typography.

## Build locally

### Requirements

- Android Studio with Android SDK Platform 36
- JDK 17 for the Gradle build
- Android 7.0 (API 24) or newer for installation

### Clone

~~~bash
git clone https://github.com/Vvixek-Personal/Glow-Updater.git
cd Glow-Updater
~~~

### Run tests

~~~bash
./gradlew :app:testDebugUnitTest
~~~

### Build a debug APK

~~~bash
./gradlew :app:assembleDebug
~~~

The debug APK is generated under:

~~~text
app/build/outputs/apk/debug/
~~~

## Release signing

A release build uses a persistent signing key. Supply the signing values through environment variables rather than committing the keystore or passwords:

| Environment variable | Purpose |
|---|---|
| `KEYSTORE_PATH` | Path to the upload keystore |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |

The configured key alias is `upload`. Keep the same signing identity for future app updates and verify the certificate of any APK before distributing it.

## Continuous integration

The workflow at [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) runs on pushes to `main`, pull requests targeting `main`, and manual workflow dispatch.

It:

1. Sets up JDK 17 and Gradle.
2. Runs unit and Robolectric tests.
3. Builds a debug APK.
4. Uploads the APK as the `glow-updater-debug-apk` Actions artifact for 14 days.

**This workflow is CI only.** It does not run on a schedule, create version tags, sign a distributable release APK, or publish GitHub Releases. It does not change existing releases.

## Security and platform behaviour

- APK installation is handed to Android's PackageInstaller and requires user confirmation.
- Optional repository tokens are stored using Android Keystore-backed encryption; keep tokens private and use the minimum required GitHub permissions.
- Package visibility follows Android's package visibility rules. The optional installed-app picker can only show apps visible to the application.
- Periodic WorkManager jobs are best-effort. Android may defer them due to Doze, battery optimisation, or network constraints.
- A matching checksum or signing certificate improves confidence but does not replace reviewing the source and release publisher.

## Architecture

The application is organised into distinct layers:

| Layer | Responsibility |
|---|---|
| **Domain** | App/release models, version comparison, checksum extraction, input validation |
| **Data** | Room database, DataStore preferences, GitHub API, remote catalog and repository orchestration |
| **Platform** | Installed-app discovery, APK download, APK verification, Android install handoff, notifications |
| **Background** | WorkManager update checks with network constraints and retry/backoff |
| **UI** | Onboarding, Updates, Apps, App Details, Activity, Settings, shared components and theme |

For the detailed module map and verification sequence, see **[ARCHITECTURE.md](ARCHITECTURE.md)**.

## Repository map

~~~text
app/src/main/java/com/example/
├── domain/       # Models, version rules, checksums and validation
├── data/         # Local database, preferences, remote API and repository
├── platform/     # Discovery, download, verification and installation
├── worker/       # Background update checks
└── ui/
    ├── screens/  # Onboarding, Updates, Apps, Details, Activity, Settings
    ├── components/
    └── theme/
~~~

## Project status and scope

Glow Updater is intended to work with Android apps distributed as APK assets in GitHub Releases. The repository contains a default catalog as a starting point, but users can add and manage their own repository entries in the app.

For each app, make sure the configured package ID and signing identity match the APK publisher's actual release. A wrong package ID, changed signing key, missing release asset, or invalid checksum can prevent an update from being offered.

---

<div align="center">
  <strong>Built by Vivek Singh · Glow Labs</strong><br>
  <a href="https://github.com/Vvixek-Personal">GitHub profile</a> ·
  <a href="https://github.com/Vvixek-Personal/Glow-Updater">Glow Updater repository</a> ·
  <a href="https://github.com/Vvixek-Personal/Glow-Updater/issues">Feedback and issues</a>
  <br><sub>README reviewed against the main branch · 26 December 2026</sub>
</div>

---

## Additional update workflow guidance

A user-directed update flow should let people select an installed app, enter or choose its update source, review release information and decide whether to download or install the APK. Compare package identifiers and version information before presenting an update as compatible. Android also requires a compatible signing certificate; matching app names alone are not sufficient.

Test unavailable releases, invalid APKs, interrupted downloads, cancellation and Android install-permission restrictions. Show the source and release details before installation, never silently replace apps, and keep repository credentials out of the client. Explain clearly when network checks occur.
