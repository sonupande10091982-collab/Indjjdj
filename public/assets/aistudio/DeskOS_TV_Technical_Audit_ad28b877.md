# DeskOS TV — Phase 1 Technical Audit

Audit date: 2026-12-25

## Inputs inspected
- `DeskOS_TV_Build_Fixed.zip` — 84 ZIP entries; 58 files.
- `DeskOS_TV_Android11_Landscape_Source.zip` — 85 ZIP entries; 59 files.
- No CAPROJ or HTML preview was attached in this upload batch.

## Archive comparison
- 58 paths are shared; 56 are byte-identical.
- The only differing shared files are `README.md` and `app/src/main/AndroidManifest.xml`.
- The landscape-source manifest adds `android:screenOrientation="landscape"` to `DesktopActivity`.
- The landscape-source archive additionally contains `OAUTH_PROVIDER_SETUP_REQUIRED.md`.
- Consolidation decision: use `DeskOS_TV_Build_Fixed.zip` as the baseline for build-related fixes, overlay the explicit landscape manifest from `DeskOS_TV_Android11_Landscape_Source.zip`, and retain its OAuth setup note and expanded README. No Kotlin source file conflicts were found between the archives.

## Architecture found
- Single Android application module (`:app`), package `com.deskostv.launcher`; not the proposed multi-module architecture.
- Native Android Views/Kotlin; no WebView implementation or HTML/JavaScript source was present in either archive.
- Desktop shell, floating in-app window host, launcher grid, wallpaper catalog, quick settings, setup/lock/profile code.
- App-private workspace file explorer with a Storage Access Framework folder picker.
- Provider abstraction with WebDAV and SMB2/3 implementations.
- Media3 ExoPlayer panel with local document picker, URL/WebDAV stream and SMB data source.
- PDFBox-Android based PDF panel.
- Notes, basic calculator, Gemini REST panel, settings and accessibility button-mapper service.

## Build configuration
- Android Gradle Plugin: 9.1.1; Gradle wrapper: 9.3.1; Java/Kotlin bytecode target: 17.
- compileSdk 36; targetSdk 34; minSdk 28.
- ABI filters: armeabi-v7a and arm64-v8a.
- User requirement says minimum Android 11 / API 30; current project minSdk 28 is a mismatch and must be raised to 30 before release.
- Landscape is applied to the desktop activity in the consolidated baseline.
- Project wrapper script in the uploaded archive was not executable; working copy was chmod'd executable.

## Feature maturity and gaps

### Desktop
Implemented in source: desktop activity, shortcut grid, window host, task buttons, minimize/maximize/close, drag/resize interactions, wallpaper selection, settings and quick-settings panels.
Not proven: reliable D-pad-only operation, multi-window lifecycle behavior, 4K scaling, real TV remote key mapping. Some window actions are mouse/touch-oriented; taskbar/window behavior requires device QA.

### File manager
Implemented: app-private DeskOS workspace, create folder/text file, edit text, rename, recycle-bin move, SAF tree picker.
Missing from inspected implementation: full SAF tree traversal and file operations, USB/cloud unified browsing, robust copy/move/multi-select/search/sort/favorites/recent/previews.

### Cloud
Implemented: generic provider interface, WebDAV PROPFIND/GET/PUT/MKCOL/MOVE/DELETE, SMB provider with SMB202–SMB311 configuration, local encrypted secret store.
Not implemented: Google Drive, OneDrive, Dropbox, Box, MEGA, pCloud and Proton Drive authentication/provider APIs; provider catalogue entries are informational and explicitly do not simulate login. Nextcloud/ownCloud can potentially use compatible WebDAV but need server-specific verification.
Missing: complete provider operations such as search/move semantics where needed, account lifecycle, OAuth refresh/revocation, robust transfer progress/resume, sync engine, WorkManager scheduling, conflict resolution, sync history/version support.

### PDF
PDFBox-Android dependency and editor source exist. The current panel advertises/open-save, render/thumbnails and page-level operations including rotate/delete, plus image/page insertion and cloud hook.
Not found in the inspected UI/source feature set: complete text editing, text search, annotation/highlight/underline, freehand, text/image/signature insertion as a full editing toolset, page reorder, merge/split/compression/export workflows. PDF fidelity and save/reopen behavior are untested.

### Media
Media3 ExoPlayer dependency and playback source exist. Local document selection, HTTP/WebDAV URL streaming, and SMB stream adapter are present.
Not found: full media library, playlists, subtitle/audio track selection UI, speed control, resume history, network discovery and background playback. Codec/seek behavior is hardware-dependent and untested.

### Security and manifest
- SecretStore uses Android Keystore AES/GCM for values in SharedPreferences.
- PIN verifier uses salted SHA-256 (not a memory-hard password KDF); rate limiting/lockout and biometric support require review.
- Manifest declares `WRITE_SECURE_SETTINGS`, a privileged permission unavailable to ordinary third-party apps; it does not grant secure settings access.
- `usesCleartextTraffic=true` broadens cleartext HTTP allowance; narrow network security configuration and HTTPS defaults should replace it where feasible.
- `BLUETOOTH_ADMIN` is deprecated for modern targets; permissions should be audited by feature/API level.
- Accessibility service is exported under its binding permission; confirm metadata and user-consent flow on device.
- Backup is disabled, which is appropriate for local secrets.

## Static checks and build attempt
- `tools/verify_project.py`: passed its source checks (13 Android XML files, 8 wallpapers, version alignment and source hygiene).
- `tools/verify_duplicate_classes.py`: its documented usage requires a resolved runtime classpath file; no such classpath exists because dependencies could not be resolved.
- Actual `./gradlew assembleDebug --stacktrace` was attempted after enabling the wrapper. It failed before Gradle configuration/build because the environment could not resolve `services.gradle.org` (`curl: (6) Could not resolve host`). No Android SDK was installed/configured in this execution environment (`ANDROID_HOME` and `ANDROID_SDK_ROOT` unset; common SDK paths absent).
- Therefore no Kotlin compilation, APK generation, installation, emulator/device test, or hardware test has passed. No APK is claimed or delivered.

## Immediate engineering priorities
1. Set minSdk 30; retain landscape and verify HOME/LEANBACK launcher registration.
2. Replace broad cleartext policy; remove ineffective privileged permission requests; audit exported components.
3. Establish reproducible CI build with Android SDK/API 36 and pinned Gradle/AGP; execute dependency resolution and duplicate-class check.
4. Run compile and fix Kotlin/Gradle errors before feature work.
5. Refactor the monolithic app into logical Gradle modules only after a clean baseline build.
6. Implement/test SAF file operations and provider interfaces, then OAuth providers and WorkManager sync.
7. Expand PDF and Media3 feature sets with device-specific regression tests.

## Consolidated baseline
The accompanying `DeskOS_TV_Consolidated_Source.zip` is a source-project consolidation only. It is not a compiled APK and has not been build-verified.
