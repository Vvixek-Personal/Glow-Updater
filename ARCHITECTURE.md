# Glow Updater — Architecture

**Vivek Singh — Glow Labs**

## Layers

1. **Domain (`com.example.domain`)**
   - `Models.kt`: Pure domain enums, verification/download/install state models, and catalog types.
   - `VersionComparator.kt`: Defensive semantic version & `versionCode` comparator with prerelease and downgrade protection.
   - `ChecksumExtractor.kt`: Extracts and normalizes SHA-256 digests from release notes or `.sha256` assets.
   - `Formatters.kt`: Byte/speed/ETA/date formatting and strict URL/package/repo validation.

2. **Data (`com.example.data`)**
   - `local/`: Room entities (`ManagedAppEntity`, `ReleaseRecordEntity`, `DownloadRecordEntity`, `ActivityLogEntity`, `HttpCacheEntity`), reactive `Flow` DAOs, and database singleton.
   - `preferences/`: DataStore Preferences repository for user settings and catalog metadata.
   - `remote/`: Retrofit `GitHubApiService` (with `If-None-Match` ETag support), Moshi DTOs, and `RemoteCatalogManager` (HTTPS + optional SHA-256 integrity validation).
   - `repository/UpdaterRepository.kt`: Orchestrates catalog merging, installed-package sync, release checks, download+verify queue, install handoff, and cleanup.

3. **Platform (`com.example.platform`)**
   - `AppDiscoveryService.kt`: Android `PackageManager` discovery under API 30+ visibility rules and signing-cert SHA-256 lineage extraction.
   - `ApkDownloadManager.kt`: OkHttp streaming downloader with progress/speed/ETA, Wi-Fi-only guard, cancellation, and safe `.part` atomic rename.
   - `ApkVerifier.kt`: Archive validation, package match, downgrade check, signing-certificate lineage comparison, and SHA-256 file verification.
   - `ApkInstaller.kt` & `InstallResultReceiver.kt`: Android `PackageInstaller` session API with explicit user confirmation and result logging.
   - `PackageChangeReceiver.kt`: Keeps monitored app inventory current after installs, upgrades, and removals.
   - `NotificationHelper.kt`: Channels, permission checks, single/multi-update alerts, and deep-link intents.

4. **Background (`com.example.worker`)**
   - `UpdateCheckWorker.kt`: Periodic WorkManager job respecting network connectivity, battery level, and exponential backoff on rate limits or transient failures.

5. **UI (`com.example.ui`)**
   - `theme/`: iOS-inspired light/dark/system palette, semantic colors, Inter & JetBrains Mono typography.
   - `components/`: Reusable cards, icon tiles, status pills, download progress strips, verification cards, and Add/Edit Repository dialog.
   - `screens/`: `OnboardingScreen`, `UpdatesScreen`, `AppsScreen`, `AppDetailScreen`, `ActivityScreen`, `SettingsScreen`.
   - `GlowViewModel.kt` & `GlowNavHost.kt`: Unidirectional `StateFlow` state binding and Navigation Compose shell.

## Verification Flow

```
GitHub Release APK Asset (HTTPS)
        │
        ▼
ApkDownloadManager (filesDir/updates/*.part → *.apk)
        │
        ▼
ApkVerifier:
  1. File SHA-256 vs published digest / .sha256 sidecar (if provided)
  2. getPackageArchiveInfo() parses valid APK
  3. packageName == expectedPackageName
  4. versionCode >= installed versionCode (no downgrade)
  5. Signing cert SHA-256 compatible with installed app / rotation lineage
  6. Signing cert matches optional catalog pinned fingerprint
        │
        ├── Fail ──▶ Delete file + log rejection + display reason
        └── Pass ──▶ Enable "Install Now" ──▶ PackageInstaller (USER_ACTION_REQUIRED)
```
