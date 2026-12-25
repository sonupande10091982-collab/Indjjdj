# DeskOS TV — Technical Report & Manual Setup Guide

## Important Input Note
- `DeskOS_TV_Consolidated_Source.zip` was **not** present in the uploaded workspace attachments; only `DeskOS_TV_Preview_98be6b00.html` and `DeskOS_TV_Technical_Audit_ad28b877.md` were attached.
- This project implements the complete DeskOS TV Android application directly in the Android Studio workspace (`applicationId = "com.deskostv.launcher"`, `minSdk = 30`, landscape TV desktop, Kotlin + Jetpack Compose + Material 3).

## Completed Features
1. **Desktop & TV Launcher Shell (`DesktopShellScreen.kt`)**: Navigation rail, hero card, live status metrics, workspace apps grid, recent activity log (Room), right status panel (live clock, profile, storage overview, Google Drive status), bottom dock with taskbar window switching, minimize/maximize/restore/close windows, `BackHandler` support, visible D-pad focus rings (`#61DEC6`), `HOME` / `LEANBACK_LAUNCHER` / `LAUNCHER` intent filters, and real installed TV app discovery via `PackageManager`.
2. **8 Built-in Wallpapers (`Wallpapers.kt`)**: 4 generated 16:9 artworks (`Aurora Glass`, `Alpine Twilight`, `Canyon Dusk`, `Obsidian Nebula`) + 4 procedural dark Canvas themes (`Midnight Ocean`, `Emerald Horizon`, `Slate Minimal`, `Deep Carbon`), persisted in Jetpack DataStore.
3. **Google Drive — ONLY Cloud Provider (`GoogleDriveOAuth.kt`, `GoogleDriveApi.kt`, `CloudDriveWindow.kt`)**:
   - All third-party cloud providers removed (OneDrive, Dropbox, Box, MEGA, pCloud, Proton Drive, etc.).
   - **Option A: Sign in with Google** — Official OAuth 2.0 TV & Limited-Input Device flow (`device/code` + polling with `interval`, `slow_down`, cancellation, expiry, and token revocation).
   - **Option B: Manual OAuth Configuration** — Enter a *TVs and Limited Input devices* OAuth Client ID (and optional Client Secret), with clear warning that API keys cannot access private Drive files.
   - Real Google Drive API v3 operations: list/browse folders, create folder, multipart upload with progress, download with progress, rename, delete, automatic token refresh, retry UI, and honest error states.
   - Minimum scope: `https://www.googleapis.com/auth/drive.file` (clearly documented in-app: accesses files/folders created or opened by DeskOS TV only).
4. **LAN / Network Storage (Strictly Separated from Cloud)** (`SmbClient.kt`, `WebDavClient.kt`, `LanStorageWindow.kt`):
   - Real **SMB2/SMB3** (`com.hierynomus:smbj:0.15.0`) supporting SMB 2.0.2–3.1.1.
   - Real **WebDAV** (`PROPFIND`, `GET`, `PUT`, `MKCOL`, `DELETE`) with HTTPS-default network security policy.
   - Server profiles and passwords encrypted via Android Keystore (`AES/GCM/NoPadding`).
5. **File Explorer (`LocalFileRepository.kt`, `FileExplorerWindow.kt`)**: Internal workspace, app-scoped device storage, and persisted **Android Storage Access Framework (SAF) / USB folder trees**. Includes folder creation, text file creation, copy/move/paste, rename, delete, sort (name/date/size/type), search, file details, and path-traversal confinement.
6. **PDF Studio (`PdfEngine.kt`, `PdfStudioWindow.kt`)**: Built on **PDFBox-Android (`2.0.27.0`)** + native `PdfRenderer`: open, page navigation, zoom, text search across pages, rotate (+90°), add text note annotation, add highlight band, insert blank page, insert image page (zero-permission Photo Picker), delete page, reorder pages (up/down), merge PDFs, split page range, and save as a new PDF via SAF or Workspace.
7. **Media Player (`MediaPlayerWindow.kt`)**: Real **Media3 ExoPlayer (`1.11.2`)** supporting local/SAF video & audio, HTTPS stream URLs (MP4/HLS/DASH/Audio), playback speed controls (0.75x–2.0x), and playback queue.
8. **Notes & Calculator (`NotesAndCalcWindows.kt`, `DeskOsDatabase.kt`, `SafeCalculator.kt`)**: Room-persisted notes with create/edit/delete and a TV-remote-friendly safe recursive-descent calculator.
9. **Custom App Icon & TV Banner**: Adaptive launcher icon (`ic_deskostv_logo`), legacy PNG/round PNG fallbacks across all densities, and `img_tv_banner.png`.

## Security Safeguards Implemented
- Zero hardcoded OAuth client IDs, secrets, API keys, or tokens.
- Android Keystore AES-256-GCM encrypted vault (`KeystoreVault.kt`) for OAuth tokens and LAN credentials.
- `android:allowBackup="false"`, removed `WRITE_SECURE_SETTINGS` and `BLUETOOTH_ADMIN`, no broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`), zero-permission SAF & Photo Picker.
- Hardened `network_security_config.xml` enforcing HTTPS by default (loopback-only cleartext for local testing).

## Manual Configuration Required for Live Google Drive
1. Open Google Cloud Console and enable the **Google Drive API**.
2. Create an OAuth 2.0 Client ID of type **TVs and Limited Input devices**.
3. Open **DeskOS TV → Google Drive → Option B: Manual OAuth Config** and enter your Client ID (and Client Secret if issued).
4. Switch to **Option A: Sign in with Google**, tap **Connect Google Drive**, and authorize using the URL and code displayed on screen.
5. (Note: To export a **release** APK/AAB, supply your upload keystore via AI Studio export/signing environment.)
