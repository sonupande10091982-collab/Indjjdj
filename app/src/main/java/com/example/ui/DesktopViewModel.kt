package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.DeskOsApplication
import com.example.data.model.ClipboardItem
import com.example.data.model.DeskAppId
import com.example.data.model.DeskOsSettings
import com.example.data.model.DesktopWindow
import com.example.data.model.DriveAuthState
import com.example.data.model.DriveItem
import com.example.data.model.DriveOAuthConfig
import com.example.data.model.FileEntry
import com.example.data.model.FileSortMode
import com.example.data.model.InstalledTvApp
import com.example.data.model.LanEntry
import com.example.data.model.LanProtocol
import com.example.data.model.LanServerConfig
import com.example.data.model.MediaQueueItem
import com.example.data.model.PdfDocumentState
import com.example.data.model.StorageSource
import com.example.data.model.TransferDirection
import com.example.data.model.TransferItem
import com.example.data.model.TransferStatus
import com.example.data.model.WallpaperId
import com.example.data.storage.NoteEntity
import com.example.data.storage.RecentActivityEntity
import com.example.data.utils.SafeCalculator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class DesktopUiState(
    val globalSearch: String = "",
    val windows: List<DesktopWindow> = emptyList(),
    val nextZ: Int = 10,
    val message: String? = null,
    val localFileCount: Int = 0,
    val localBytesUsed: Long = 0L,
    val installedApps: List<InstalledTvApp> = emptyList(),
    val appsLoading: Boolean = false,
    // File Explorer
    val fileSource: StorageSource = StorageSource.WORKSPACE,
    val activeSafTreeUri: String? = null,
    val currentFileDir: File? = null,
    val fileEntries: List<FileEntry> = emptyList(),
    val fileLoading: Boolean = false,
    val fileError: String? = null,
    val fileQuery: String = "",
    val fileSortMode: FileSortMode = FileSortMode.NAME_ASC,
    val clipboard: ClipboardItem? = null,
    // Google Drive (ONLY cloud provider)
    val driveConfig: DriveOAuthConfig = DriveOAuthConfig(),
    val driveAuthState: DriveAuthState = DriveAuthState.Disconnected,
    val driveFolderStack: List<Pair<String, String>> = listOf("root" to "My Drive"),
    val driveFiles: List<DriveItem> = emptyList(),
    val driveLoading: Boolean = false,
    val driveError: String? = null,
    val transfers: List<TransferItem> = emptyList(),
    // LAN (Strictly separate from Google Drive)
    val lanServers: List<LanServerConfig> = emptyList(),
    val activeLanServer: LanServerConfig? = null,
    val lanCurrentPath: String = "",
    val lanEntries: List<LanEntry> = emptyList(),
    val lanLoading: Boolean = false,
    val lanError: String? = null,
    // PDF Studio
    val pdfState: PdfDocumentState = PdfDocumentState(),
    val pdfPageBitmap: Bitmap? = null,
    val pdfLoading: Boolean = false,
    val pdfError: String? = null,
    // Media Player
    val mediaQueue: List<MediaQueueItem> = emptyList(),
    val currentMedia: MediaQueueItem? = null,
    val mediaSpeed: Float = 1.0f,
    // Calculator
    val calcExpression: String = "",
    val calcResult: String = "—",
    val calcIsError: Boolean = false,
)

class DesktopViewModel(application: Application) : AndroidViewModel(application) {
    private val container: AppContainer = (application as DeskOsApplication).container

    val settings: StateFlow<DeskOsSettings> = container.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, DeskOsSettings())

    val notes: StateFlow<List<NoteEntity>> = container.database.noteDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentActivity: StateFlow<List<RecentActivityEntity>> =
        container.database.recentActivityDao().observeRecent()
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _ui = MutableStateFlow(
        DesktopUiState(
            currentFileDir = container.localFiles.workspaceRoot,
            localFileCount = container.localFiles.countWorkspaceFiles(),
            localBytesUsed = container.localFiles.workspaceBytesUsed(),
            driveConfig = container.driveOAuth.getConfig(),
            driveAuthState = container.driveOAuth.currentSessionState(),
            lanServers = container.lanConfigStore.loadServers(),
        )
    )
    val ui: StateFlow<DesktopUiState> = _ui.asStateFlow()

    private var drivePollJob: Job? = null

    init {
        refreshFiles()
        refreshInstalledApps()
        if (_ui.value.driveAuthState is DriveAuthState.Connected) {
            refreshDriveFiles()
        }
    }

    // ---- Messages ----
    fun showMessage(msg: String) {
        _ui.update { it.copy(message = msg) }
    }

    fun clearMessage() {
        _ui.update { it.copy(message = null) }
    }

    // ---- Window Management ----
    fun openWindow(appId: DeskAppId) {
        _ui.update { state ->
            val z = state.nextZ + 1
            val existing = state.windows.firstOrNull { it.id == appId }
            val updated = if (existing != null) {
                state.windows.map {
                    if (it.id == appId) it.copy(isMinimized = false, zIndex = z) else it
                }
            } else {
                state.windows + DesktopWindow(id = appId, zIndex = z)
            }
            state.copy(windows = updated, nextZ = z)
        }
        when (appId) {
            DeskAppId.FILES -> refreshFiles()
            DeskAppId.APPS -> refreshInstalledApps()
            DeskAppId.DRIVE -> {
                if (_ui.value.driveAuthState is DriveAuthState.Connected) refreshDriveFiles()
            }
            else -> Unit
        }
    }

    fun minimizeWindow(appId: DeskAppId) {
        _ui.update { state ->
            state.copy(windows = state.windows.map {
                if (it.id == appId) it.copy(isMinimized = true) else it
            })
        }
    }

    fun toggleMaximizeWindow(appId: DeskAppId) {
        _ui.update { state ->
            val z = state.nextZ + 1
            state.copy(
                windows = state.windows.map {
                    if (it.id == appId) it.copy(isMaximized = !it.isMaximized, zIndex = z) else it
                },
                nextZ = z,
            )
        }
    }

    fun closeWindow(appId: DeskAppId) {
        _ui.update { state -> state.copy(windows = state.windows.filterNot { it.id == appId }) }
    }

    fun updateGlobalSearch(query: String) {
        _ui.update { it.copy(globalSearch = query) }
    }

    fun submitGlobalSearch() {
        val q = _ui.value.globalSearch.trim().lowercase()
        if (q.isEmpty()) return
        val match = DeskAppId.entries.firstOrNull {
            it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) || it.name.lowercase().contains(q)
        }
        if (match != null) {
            openWindow(match)
            _ui.update { it.copy(globalSearch = "") }
        } else {
            showMessage("No workspace app matches \"$q\"")
        }
    }

    // ---- Settings ----
    fun setWallpaper(id: WallpaperId) = viewModelScope.launch { container.settingsStore.setWallpaper(id) }
    fun setProfileName(name: String) = viewModelScope.launch { container.settingsStore.setProfileName(name) }
    fun setUse24HourClock(enabled: Boolean) = viewModelScope.launch { container.settingsStore.setUse24HourClock(enabled) }
    fun setHighVisibilityFocus(enabled: Boolean) = viewModelScope.launch { container.settingsStore.setHighVisibilityFocus(enabled) }

    // ---- Installed TV Apps ----
    fun refreshInstalledApps() = viewModelScope.launch {
        _ui.update { it.copy(appsLoading = true) }
        val apps = container.installedApps.loadLaunchableApps()
        _ui.update { it.copy(installedApps = apps, appsLoading = false) }
    }

    fun launchInstalledApp(packageName: String) {
        val ok = container.installedApps.launchApp(packageName)
        if (!ok) showMessage("Unable to launch app ($packageName).")
    }

    // ---- File Explorer (Workspace + App External + SAF/USB) ----
    fun selectFileSource(source: StorageSource, safUri: String? = null) {
        val dir = when (source) {
            StorageSource.WORKSPACE -> container.localFiles.workspaceRoot
            StorageSource.DEVICE_APP_FILES -> container.localFiles.deviceAppFilesRoot
            StorageSource.SAF_TREE -> null
        }
        _ui.update {
            it.copy(
                fileSource = source,
                currentFileDir = dir,
                activeSafTreeUri = safUri ?: it.activeSafTreeUri ?: settings.value.pinnedSafUris.firstOrNull(),
                fileError = null,
            )
        }
        refreshFiles()
    }

    fun onSafFolderPicked(uri: Uri) = viewModelScope.launch {
        container.localFiles.takePersistablePermission(uri)
        val uriStr = uri.toString()
        container.settingsStore.addPinnedSafUri(uriStr)
        _ui.update {
            it.copy(fileSource = StorageSource.SAF_TREE, activeSafTreeUri = uriStr, fileError = null)
        }
        recordActivity("SAF Folder", getSafDisplayName(uriStr), "SAF / USB", uriStr, "vnd.android.document/directory")
        refreshFiles()
    }

    fun getSafDisplayName(uriStr: String): String = container.localFiles.getSafFolderDisplayName(uriStr)

    fun removePinnedSaf(uriStr: String) = viewModelScope.launch {
        container.settingsStore.removePinnedSafUri(uriStr)
        if (_ui.value.activeSafTreeUri == uriStr) {
            selectFileSource(StorageSource.WORKSPACE)
        }
    }

    fun updateFileQuery(q: String) {
        _ui.update { it.copy(fileQuery = q) }
        refreshFiles()
    }

    fun setFileSortMode(mode: FileSortMode) {
        _ui.update { it.copy(fileSortMode = mode) }
        refreshFiles()
    }

    fun refreshFiles() = viewModelScope.launch {
        val s = _ui.value
        _ui.update { it.copy(fileLoading = true, fileError = null) }
        val res = when (s.fileSource) {
            StorageSource.WORKSPACE -> container.localFiles.listFilesystem(
                rootDir = container.localFiles.workspaceRoot,
                currentDir = s.currentFileDir ?: container.localFiles.workspaceRoot,
                source = StorageSource.WORKSPACE,
                sortMode = s.fileSortMode,
                query = s.fileQuery,
            )
            StorageSource.DEVICE_APP_FILES -> container.localFiles.listFilesystem(
                rootDir = container.localFiles.deviceAppFilesRoot,
                currentDir = s.currentFileDir ?: container.localFiles.deviceAppFilesRoot,
                source = StorageSource.DEVICE_APP_FILES,
                sortMode = s.fileSortMode,
                query = s.fileQuery,
            )
            StorageSource.SAF_TREE -> {
                val uriStr = s.activeSafTreeUri
                if (uriStr.isNullOrBlank()) {
                    _ui.update { it.copy(fileEntries = emptyList(), fileLoading = false) }
                    return@launch
                }
                container.localFiles.listSafTree(uriStr, s.fileSortMode, s.fileQuery)
            }
        }
        res.onSuccess { entries ->
            _ui.update {
                it.copy(
                    fileEntries = entries,
                    fileLoading = false,
                    localFileCount = container.localFiles.countWorkspaceFiles(),
                    localBytesUsed = container.localFiles.workspaceBytesUsed(),
                )
            }
        }.onFailure { err ->
            _ui.update { it.copy(fileLoading = false, fileError = err.message ?: "Unable to list files.") }
        }
    }

    fun openFileEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            if (entry.source == StorageSource.SAF_TREE) {
                _ui.update { it.copy(activeSafTreeUri = entry.pathOrUri) }
            } else {
                _ui.update { it.copy(currentFileDir = File(entry.pathOrUri)) }
            }
            refreshFiles()
            return
        }
        val lower = entry.name.lowercase()
        when {
            lower.endsWith(".pdf") || entry.mimeType == "application/pdf" -> {
                if (entry.source == StorageSource.SAF_TREE) openPdfFromUri(Uri.parse(entry.pathOrUri), entry.name)
                else openPdfFromFile(File(entry.pathOrUri))
                openWindow(DeskAppId.PDF)
            }
            entry.mimeType.startsWith("video/") || entry.mimeType.startsWith("audio/") ||
                listOf(".mp4", ".mkv", ".webm", ".mp3", ".m4a", ".wav", ".flac").any { lower.endsWith(it) } -> {
                val uriStr = if (entry.source == StorageSource.SAF_TREE) entry.pathOrUri
                else Uri.fromFile(File(entry.pathOrUri)).toString()
                playMediaItem(
                    MediaQueueItem(
                        id = entry.id,
                        title = entry.name,
                        uriString = uriStr,
                        sourceLabel = entry.source.name,
                        isVideo = !entry.mimeType.startsWith("audio/") && !lower.endsWith(".mp3") && !lower.endsWith(".wav") && !lower.endsWith(".m4a"),
                    )
                )
                openWindow(DeskAppId.MEDIA)
            }
            else -> showMessage("Opened ${entry.name} (${entry.mimeType})")
        }
        recordActivity(entry.name, entry.mimeType, entry.source.name, entry.pathOrUri, entry.mimeType)
    }

    fun navigateUpDirectory() {
        val s = _ui.value
        if (s.fileSource == StorageSource.SAF_TREE) return
        val root = if (s.fileSource == StorageSource.WORKSPACE) container.localFiles.workspaceRoot
        else container.localFiles.deviceAppFilesRoot
        val current = s.currentFileDir ?: root
        if (current.canonicalPath != root.canonicalPath) {
            _ui.update { it.copy(currentFileDir = current.parentFile ?: root) }
            refreshFiles()
        }
    }

    fun createLocalFolder(name: String) = viewModelScope.launch {
        val s = _ui.value
        val root = if (s.fileSource == StorageSource.DEVICE_APP_FILES) container.localFiles.deviceAppFilesRoot
        else container.localFiles.workspaceRoot
        val parentEntry = if (s.fileSource == StorageSource.SAF_TREE && s.activeSafTreeUri != null) {
            FileEntry(s.activeSafTreeUri, "", s.activeSafTreeUri, true, 0, 0, "", StorageSource.SAF_TREE)
        } else {
            val d = s.currentFileDir ?: root
            FileEntry(d.absolutePath, d.name, d.absolutePath, true, 0, 0, "", s.fileSource)
        }
        container.localFiles.createFolder(parentEntry, root, s.fileSource, name)
            .onSuccess { showMessage("Created folder \"$name\""); refreshFiles() }
            .onFailure { showMessage(it.message ?: "Could not create folder.") }
    }

    fun createLocalTextFile(name: String, content: String) = viewModelScope.launch {
        val s = _ui.value
        val root = if (s.fileSource == StorageSource.DEVICE_APP_FILES) container.localFiles.deviceAppFilesRoot
        else container.localFiles.workspaceRoot
        val dir = s.currentFileDir ?: root
        val finalName = if (name.contains('.')) name else "$name.txt"
        container.localFiles.createTextFile(dir, root, finalName, content)
            .onSuccess { showMessage("Saved $finalName"); refreshFiles() }
            .onFailure { showMessage(it.message ?: "Could not create file.") }
    }

    fun renameFileEntry(entry: FileEntry, newName: String) = viewModelScope.launch {
        val root = when (entry.source) {
            StorageSource.WORKSPACE -> container.localFiles.workspaceRoot
            StorageSource.DEVICE_APP_FILES -> container.localFiles.deviceAppFilesRoot
            StorageSource.SAF_TREE -> null
        }
        container.localFiles.rename(entry, root, newName)
            .onSuccess { showMessage("Renamed to $newName"); refreshFiles() }
            .onFailure { showMessage(it.message ?: "Rename failed.") }
    }

    fun deleteFileEntry(entry: FileEntry) = viewModelScope.launch {
        container.localFiles.delete(entry)
            .onSuccess { showMessage("Deleted ${entry.name}"); refreshFiles() }
            .onFailure { showMessage(it.message ?: "Delete failed.") }
    }

    fun setClipboard(entry: FileEntry, isCut: Boolean) {
        _ui.update { it.copy(clipboard = ClipboardItem(entry, isCut)) }
        showMessage(if (isCut) "Ready to move \"${entry.name}\"" else "Copied \"${entry.name}\" to clipboard")
    }

    fun pasteClipboardHere() = viewModelScope.launch {
        val clip = _ui.value.clipboard ?: return@launch
        val s = _ui.value
        if (s.fileSource == StorageSource.SAF_TREE) {
            showMessage("Switch to Workspace or Device Files to paste items.")
            return@launch
        }
        val root = if (s.fileSource == StorageSource.DEVICE_APP_FILES) container.localFiles.deviceAppFilesRoot
        else container.localFiles.workspaceRoot
        val dir = s.currentFileDir ?: root
        container.localFiles.copyOrMoveToFilesystem(clip.entry, dir, root, clip.isCut)
            .onSuccess {
                _ui.update { it.copy(clipboard = null) }
                showMessage(if (clip.isCut) "Moved ${clip.entry.name}" else "Copied ${clip.entry.name}")
                refreshFiles()
            }
            .onFailure { showMessage(it.message ?: "Paste failed.") }
    }

    fun importFileFromPicker(uri: Uri) = viewModelScope.launch {
        val name = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
        container.localFiles.importUriIntoWorkspace(uri, name)
            .onSuccess {
                showMessage("Imported $name into Workspace")
                recordActivity(name, "Imported file", "Workspace", it.absolutePath, "application/octet-stream")
                refreshFiles()
            }
            .onFailure { showMessage(it.message ?: "Import failed.") }
    }

    // ---- Google Drive (ONLY cloud provider) ----
    fun saveDriveOAuthConfig(clientId: String, clientSecret: String) {
        val cfg = DriveOAuthConfig(clientId.trim(), clientSecret.trim())
        container.driveOAuth.saveConfig(cfg)
        _ui.update { it.copy(driveConfig = cfg) }
        showMessage(
            if (cfg.clientId.isBlank()) "Cleared OAuth Client ID."
            else "Saved Google OAuth configuration securely in Android Keystore."
        )
    }

    fun startGoogleDriveSignIn() {
        drivePollJob?.cancel()
        drivePollJob = viewModelScope.launch {
            _ui.update { it.copy(driveAuthState = DriveAuthState.CheckingSession, driveError = null) }
            val challengeRes = container.driveOAuth.requestDeviceCode()
            val challenge = challengeRes.getOrElse { err ->
                _ui.update { it.copy(driveAuthState = DriveAuthState.Error(err.message ?: "OAuth error")) }
                return@launch
            }
            _ui.update { it.copy(driveAuthState = challenge) }

            var intervalSec = challenge.intervalSec
            while (System.currentTimeMillis() < challenge.expiresAtEpochMs) {
                delay(intervalSec * 1000L)
                when (val poll = container.driveOAuth.pollForToken(challenge)) {
                    com.example.data.drive.GoogleDriveOAuth.PollResult.Pending -> Unit
                    is com.example.data.drive.GoogleDriveOAuth.PollResult.SlowDown -> {
                        intervalSec = poll.newIntervalSec
                    }
                    is com.example.data.drive.GoogleDriveOAuth.PollResult.Authorized -> {
                        _ui.update {
                            it.copy(
                                driveAuthState = DriveAuthState.Connected(
                                    email = poll.email,
                                    displayName = poll.displayName,
                                    scope = poll.scope,
                                    connectedAtMs = System.currentTimeMillis(),
                                ),
                                driveFolderStack = listOf("root" to "My Drive"),
                            )
                        }
                        showMessage("Connected to Google Drive!")
                        refreshDriveFiles()
                        return@launch
                    }
                    is com.example.data.drive.GoogleDriveOAuth.PollResult.Failed -> {
                        if (poll.isTerminal) {
                            _ui.update { it.copy(driveAuthState = DriveAuthState.Error(poll.message)) }
                            return@launch
                        } else {
                            showMessage(poll.message)
                        }
                    }
                }
            }
            _ui.update { it.copy(driveAuthState = DriveAuthState.Error("Authorization code expired. Please try again.")) }
        }
    }

    fun cancelGoogleDriveSignIn() {
        drivePollJob?.cancel()
        drivePollJob = null
        _ui.update { it.copy(driveAuthState = DriveAuthState.Disconnected) }
    }

    fun disconnectGoogleDrive() = viewModelScope.launch {
        drivePollJob?.cancel()
        container.driveOAuth.disconnect()
        _ui.update {
            it.copy(
                driveAuthState = DriveAuthState.Disconnected,
                driveFiles = emptyList(),
                driveFolderStack = listOf("root" to "My Drive"),
                driveError = null,
            )
        }
        showMessage("Disconnected from Google Drive and revoked local session.")
    }

    fun refreshDriveFiles() = viewModelScope.launch {
        val parentId = _ui.value.driveFolderStack.lastOrNull()?.first ?: "root"
        _ui.update { it.copy(driveLoading = true, driveError = null) }
        container.driveApi.listFiles(parentId)
            .onSuccess { list -> _ui.update { it.copy(driveFiles = list, driveLoading = false) } }
            .onFailure { err -> _ui.update { it.copy(driveLoading = false, driveError = err.message) } }
    }

    fun openDriveFolder(item: DriveItem) {
        if (!item.isFolder) return
        _ui.update { it.copy(driveFolderStack = it.driveFolderStack + (item.id to item.name)) }
        refreshDriveFiles()
    }

    fun navigateDriveUp() {
        if (_ui.value.driveFolderStack.size > 1) {
            _ui.update { it.copy(driveFolderStack = it.driveFolderStack.dropLast(1)) }
            refreshDriveFiles()
        }
    }

    fun createDriveFolder(name: String) = viewModelScope.launch {
        val parentId = _ui.value.driveFolderStack.lastOrNull()?.first ?: "root"
        container.driveApi.createFolder(name, parentId)
            .onSuccess { showMessage("Created Drive folder \"$name\""); refreshDriveFiles() }
            .onFailure { showMessage(it.message ?: "Failed to create folder.") }
    }

    fun renameDriveItem(item: DriveItem, newName: String) = viewModelScope.launch {
        container.driveApi.renameFile(item.id, newName)
            .onSuccess { showMessage("Renamed to $newName"); refreshDriveFiles() }
            .onFailure { showMessage(it.message ?: "Rename failed.") }
    }

    fun deleteDriveItem(item: DriveItem) = viewModelScope.launch {
        container.driveApi.deleteFile(item.id)
            .onSuccess { showMessage("Deleted ${item.name}"); refreshDriveFiles() }
            .onFailure { showMessage(it.message ?: "Delete failed.") }
    }

    fun uploadUriToDrive(uri: Uri) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        val name = queryDisplayName(uri) ?: "upload_${System.currentTimeMillis()}"
        val size = queryFileSize(uri)
        val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
        val parentId = _ui.value.driveFolderStack.lastOrNull()?.first ?: "root"
        val taskId = UUID.randomUUID().toString()
        upsertTransfer(TransferItem(taskId, name, "Google Drive", TransferDirection.UPLOAD, 0, size, TransferStatus.RUNNING))
        val res = container.driveApi.uploadStream(
            name = name,
            mimeType = mime,
            parentId = parentId,
            totalBytes = size,
            streamProvider = { ctx.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open file.") },
            onProgress = { done, total ->
                upsertTransfer(TransferItem(taskId, name, "Google Drive", TransferDirection.UPLOAD, done, total, TransferStatus.RUNNING))
            },
        )
        res.onSuccess {
            upsertTransfer(TransferItem(taskId, name, "Google Drive", TransferDirection.UPLOAD, size, size, TransferStatus.COMPLETED))
            showMessage("Uploaded $name to Google Drive")
            refreshDriveFiles()
        }.onFailure { err ->
            upsertTransfer(TransferItem(taskId, name, "Google Drive", TransferDirection.UPLOAD, 0, size, TransferStatus.FAILED, err.message))
            showMessage("Upload failed: ${err.message}")
        }
    }

    fun downloadDriveItemToWorkspace(item: DriveItem, openWhenDone: Boolean = false) = viewModelScope.launch {
        val dest = File(container.localFiles.workspaceRoot, item.name)
        val taskId = UUID.randomUUID().toString()
        upsertTransfer(TransferItem(taskId, item.name, "Google Drive", TransferDirection.DOWNLOAD, 0, item.sizeBytes, TransferStatus.RUNNING))
        val res = FileOutputStream(dest).use { out ->
            container.driveApi.downloadFile(item.id, item.sizeBytes, out) { done, total ->
                upsertTransfer(TransferItem(taskId, item.name, "Google Drive", TransferDirection.DOWNLOAD, done, total, TransferStatus.RUNNING))
            }
        }
        res.onSuccess { bytes ->
            upsertTransfer(TransferItem(taskId, item.name, "Google Drive", TransferDirection.DOWNLOAD, bytes, bytes, TransferStatus.COMPLETED))
            showMessage("Downloaded ${item.name} to Workspace")
            refreshFiles()
            if (openWhenDone) {
                val entry = FileEntry(dest.absolutePath, dest.name, dest.absolutePath, false, dest.length(), dest.lastModified(), item.mimeType, StorageSource.WORKSPACE)
                openFileEntry(entry)
            }
        }.onFailure { err ->
            dest.delete()
            upsertTransfer(TransferItem(taskId, item.name, "Google Drive", TransferDirection.DOWNLOAD, 0, item.sizeBytes, TransferStatus.FAILED, err.message))
            showMessage("Download failed: ${err.message}")
        }
    }

    private fun upsertTransfer(item: TransferItem) {
        _ui.update { state ->
            val others = state.transfers.filterNot { it.id == item.id }
            state.copy(transfers = (listOf(item) + others).take(12))
        }
    }

    // ---- LAN Storage (SMB2/3 & WebDAV — strictly separate from Cloud) ----
    fun saveLanServer(config: LanServerConfig, password: String) {
        container.lanConfigStore.saveServer(config, password)
        _ui.update { it.copy(lanServers = container.lanConfigStore.loadServers()) }
        showMessage("Saved ${config.protocol.label} server \"${config.name}\"")
    }

    fun deleteLanServer(serverId: String) {
        container.lanConfigStore.deleteServer(serverId)
        _ui.update {
            it.copy(
                lanServers = container.lanConfigStore.loadServers(),
                activeLanServer = if (it.activeLanServer?.id == serverId) null else it.activeLanServer,
                lanEntries = if (it.activeLanServer?.id == serverId) emptyList() else it.lanEntries,
            )
        }
    }

    fun connectLanServer(server: LanServerConfig, path: String = "") = viewModelScope.launch {
        _ui.update { it.copy(activeLanServer = server, lanCurrentPath = path, lanLoading = true, lanError = null) }
        val pwd = container.lanConfigStore.getPassword(server.id)
        val res = when (server.protocol) {
            LanProtocol.SMB -> container.smbClient.list(server, pwd, path)
            LanProtocol.WEBDAV -> container.webDavClient.list(path.ifBlank { server.hostOrUrl }, server.username, pwd)
        }
        res.onSuccess { list -> _ui.update { it.copy(lanEntries = list, lanLoading = false) } }
            .onFailure { err -> _ui.update { it.copy(lanLoading = false, lanError = err.message ?: "Connection failed.") } }
    }

    fun openLanEntry(entry: LanEntry) {
        val server = _ui.value.activeLanServer ?: return
        if (entry.isDirectory) {
            connectLanServer(server, entry.path)
            return
        }
        if (server.protocol == LanProtocol.WEBDAV && (entry.name.endsWith(".mp4", true) || entry.name.endsWith(".mp3", true) || entry.name.endsWith(".mkv", true))) {
            playMediaItem(MediaQueueItem(entry.path, entry.name, entry.path, "WebDAV", !entry.name.endsWith(".mp3", true)))
            openWindow(DeskAppId.MEDIA)
            return
        }
        viewModelScope.launch {
            val dest = File(container.localFiles.workspaceRoot, entry.name)
            val pwd = container.lanConfigStore.getPassword(server.id)
            val res = FileOutputStream(dest).use { out ->
                when (server.protocol) {
                    LanProtocol.SMB -> container.smbClient.download(server, pwd, entry.path, out)
                    LanProtocol.WEBDAV -> container.webDavClient.download(entry.path, server.username, pwd, out)
                }
            }
            res.onSuccess {
                showMessage("Downloaded ${entry.name} from ${server.name}")
                refreshFiles()
                val fEntry = FileEntry(dest.absolutePath, dest.name, dest.absolutePath, false, dest.length(), dest.lastModified(), com.example.data.files.LocalFileRepository.guessMime(dest.name), StorageSource.WORKSPACE)
                openFileEntry(fEntry)
            }.onFailure { err ->
                dest.delete()
                showMessage("LAN download failed: ${err.message}")
            }
        }
    }

    // ---- PDF Studio ----
    fun openPdfFromUri(uri: Uri, displayName: String? = null) = viewModelScope.launch {
        val name = displayName ?: queryDisplayName(uri) ?: "Document.pdf"
        _ui.update { it.copy(pdfLoading = true, pdfError = null) }
        container.pdfEngine.loadFromUri(uri, name)
            .onSuccess { (file, count) ->
                _ui.update {
                    it.copy(
                        pdfState = PdfDocumentState(uri.toString(), file.absolutePath, name, count, 0, 1f, false, "Loaded $count page(s)"),
                        pdfLoading = false,
                    )
                }
                renderCurrentPdfPage()
                recordActivity(name, "$count pages", "PDF Studio", uri.toString(), "application/pdf")
            }
            .onFailure { err -> _ui.update { it.copy(pdfLoading = false, pdfError = err.message) } }
    }

    fun openPdfFromFile(file: File) = viewModelScope.launch {
        _ui.update { it.copy(pdfLoading = true, pdfError = null) }
        container.pdfEngine.loadFromFile(file)
            .onSuccess { (working, count) ->
                _ui.update {
                    it.copy(
                        pdfState = PdfDocumentState(null, working.absolutePath, file.name, count, 0, 1f, false, "Loaded $count page(s)"),
                        pdfLoading = false,
                    )
                }
                renderCurrentPdfPage()
            }
            .onFailure { err -> _ui.update { it.copy(pdfLoading = false, pdfError = err.message) } }
    }

    private fun renderCurrentPdfPage() = viewModelScope.launch {
        val st = _ui.value.pdfState
        val path = st.localFilePath ?: return@launch
        container.pdfEngine.renderPage(File(path), st.currentPageIndex)
            .onSuccess { bmp -> _ui.update { it.copy(pdfPageBitmap = bmp, pdfError = null) } }
            .onFailure { err -> _ui.update { it.copy(pdfError = err.message) } }
    }

    fun pdfGoToPage(index: Int) {
        val max = (_ui.value.pdfState.pageCount - 1).coerceAtLeast(0)
        _ui.update { it.copy(pdfState = it.pdfState.copy(currentPageIndex = index.coerceIn(0, max))) }
        renderCurrentPdfPage()
    }

    fun pdfSetZoom(zoom: Float) {
        _ui.update { it.copy(pdfState = it.pdfState.copy(zoom = zoom.coerceIn(0.6f, 2.5f))) }
    }

    fun pdfSearch(query: String) = viewModelScope.launch {
        val path = _ui.value.pdfState.localFilePath ?: return@launch
        _ui.update { it.copy(pdfState = it.pdfState.copy(searchQuery = query)) }
        container.pdfEngine.searchText(File(path), query)
            .onSuccess { hits ->
                _ui.update {
                    it.copy(pdfState = it.pdfState.copy(searchHits = hits, statusMessage = "${hits.size} page match(es)"))
                }
                hits.firstOrNull()?.let { pdfGoToPage(it.pageIndex) }
            }
            .onFailure { err -> showMessage("Search failed: ${err.message}") }
    }

    fun pdfRotateCurrent(delta: Int = 90) = mutatePdf("Rotated page ${delta}°") { file, idx ->
        container.pdfEngine.rotatePage(file, idx, delta)
    }

    fun pdfAddTextNote(title: String, body: String) = mutatePdf("Added text note annotation") { file, idx ->
        container.pdfEngine.addTextNote(file, idx, title, body)
    }

    fun pdfAddHighlight(caption: String) = mutatePdf("Added highlight band") { file, idx ->
        container.pdfEngine.addHighlightBand(file, idx, caption)
    }

    fun pdfAddBlankPage() = mutatePdf("Inserted blank page") { file, idx ->
        container.pdfEngine.addBlankPage(file, idx)
    }

    fun pdfInsertImagePage(imageUri: Uri) = mutatePdf("Inserted image page") { file, idx ->
        container.pdfEngine.insertImagePage(file, imageUri, idx)
    }

    fun pdfDeleteCurrentPage() = mutatePdf("Removed page") { file, idx ->
        container.pdfEngine.deletePage(file, idx)
    }

    fun pdfMoveCurrentPage(direction: Int) = viewModelScope.launch {
        val st = _ui.value.pdfState
        val path = st.localFilePath ?: return@launch
        val target = (st.currentPageIndex + direction).coerceIn(0, (st.pageCount - 1).coerceAtLeast(0))
        if (target == st.currentPageIndex) return@launch
        container.pdfEngine.movePage(File(path), st.currentPageIndex, target)
            .onSuccess { count ->
                _ui.update {
                    it.copy(pdfState = it.pdfState.copy(pageCount = count, currentPageIndex = target, isDirty = true, statusMessage = "Moved page to #${target + 1}"))
                }
                renderCurrentPdfPage()
            }
            .onFailure { showMessage(it.message ?: "Reorder failed.") }
    }

    fun pdfMergeWithUri(otherUri: Uri) = mutatePdf("Merged PDF document") { file, _ ->
        container.pdfEngine.mergeWithUri(file, otherUri)
    }

    fun pdfSplitToWorkspace(fromPage1Based: Int, toPage1Based: Int) = viewModelScope.launch {
        val st = _ui.value.pdfState
        val path = st.localFilePath ?: return@launch
        val outName = st.fileName.removeSuffix(".pdf") + "_p${fromPage1Based}-${toPage1Based}.pdf"
        val dest = File(container.localFiles.workspaceRoot, outName)
        container.pdfEngine.splitRangeToFile(File(path), fromPage1Based, toPage1Based, dest)
            .onSuccess { pages ->
                showMessage("Saved split PDF ($pages pages): $outName")
                refreshFiles()
            }
            .onFailure { showMessage(it.message ?: "Split failed.") }
    }

    fun pdfSaveToUri(destUri: Uri) = viewModelScope.launch {
        val path = _ui.value.pdfState.localFilePath ?: return@launch
        container.pdfEngine.saveToUri(File(path), destUri)
            .onSuccess {
                _ui.update { it.copy(pdfState = it.pdfState.copy(isDirty = false, statusMessage = "Saved new PDF successfully")) }
                showMessage("Saved edited PDF document.")
            }
            .onFailure { showMessage("Save failed: ${it.message}") }
    }

    fun pdfSaveToWorkspace() = viewModelScope.launch {
        val st = _ui.value.pdfState
        val path = st.localFilePath ?: return@launch
        val outName = "edited_${System.currentTimeMillis()}_${st.fileName.ifBlank { "document.pdf" }}"
        val dest = File(container.localFiles.workspaceRoot, outName)
        container.pdfEngine.saveCopyToFile(File(path), dest)
            .onSuccess {
                _ui.update { it.copy(pdfState = it.pdfState.copy(isDirty = false, statusMessage = "Saved to Workspace: $outName")) }
                showMessage("Saved copy to Workspace: $outName")
                refreshFiles()
            }
            .onFailure { showMessage("Save failed: ${it.message}") }
    }

    private fun mutatePdf(successMsg: String, op: suspend (File, Int) -> Result<Int>) = viewModelScope.launch {
        val st = _ui.value.pdfState
        val path = st.localFilePath ?: return@launch
        _ui.update { it.copy(pdfLoading = true) }
        op(File(path), st.currentPageIndex)
            .onSuccess { count ->
                val nextIdx = st.currentPageIndex.coerceIn(0, (count - 1).coerceAtLeast(0))
                _ui.update {
                    it.copy(
                        pdfState = it.pdfState.copy(pageCount = count, currentPageIndex = nextIdx, isDirty = true, statusMessage = successMsg),
                        pdfLoading = false,
                    )
                }
                renderCurrentPdfPage()
                showMessage(successMsg)
            }
            .onFailure { err ->
                _ui.update { it.copy(pdfLoading = false) }
                showMessage(err.message ?: "PDF operation failed.")
            }
    }

    // ---- Media Player ----
    fun playMediaItem(item: MediaQueueItem) {
        _ui.update { state ->
            val queue = if (state.mediaQueue.any { it.uriString == item.uriString }) state.mediaQueue
            else listOf(item) + state.mediaQueue
            state.copy(mediaQueue = queue, currentMedia = item)
        }
        recordActivity(item.title, item.sourceLabel, "Media3", item.uriString, if (item.isVideo) "video/*" else "audio/*")
    }

    fun addMediaUri(uri: Uri) {
        val ctx = getApplication<Application>()
        val name = queryDisplayName(uri) ?: "Media item"
        val mime = ctx.contentResolver.getType(uri).orEmpty()
        playMediaItem(MediaQueueItem(UUID.randomUUID().toString(), name, uri.toString(), "Local / SAF", !mime.startsWith("audio/")))
    }

    fun setMediaSpeed(speed: Float) {
        _ui.update { it.copy(mediaSpeed = speed) }
    }

    // ---- Notes (Room) ----
    fun saveNote(id: Long, title: String, content: String) = viewModelScope.launch {
        if (title.isBlank() && content.isBlank()) return@launch
        container.database.noteDao().upsert(
            NoteEntity(
                id = id,
                title = title.trim().ifBlank { "Untitled Note" },
                content = content,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
        showMessage("Note saved locally.")
    }

    fun deleteNote(note: NoteEntity) = viewModelScope.launch {
        container.database.noteDao().delete(note)
        showMessage("Note deleted.")
    }

    // ---- Calculator ----
    fun updateCalcExpression(expr: String) {
        _ui.update { it.copy(calcExpression = expr) }
    }

    fun appendCalcToken(token: String) {
        _ui.update { it.copy(calcExpression = it.calcExpression + token) }
    }

    fun clearCalc() {
        _ui.update { it.copy(calcExpression = "", calcResult = "—", calcIsError = false) }
    }

    fun evaluateCalc() {
        when (val res = SafeCalculator.evaluate(_ui.value.calcExpression)) {
            is SafeCalculator.Result.Value -> _ui.update { it.copy(calcResult = res.formatted, calcIsError = false) }
            is SafeCalculator.Result.Error -> _ui.update { it.copy(calcResult = res.message, calcIsError = true) }
        }
    }

    // ---- Helpers ----
    private fun recordActivity(title: String, subtitle: String, source: String, uriOrPath: String, mime: String) {
        viewModelScope.launch {
            container.database.recentActivityDao().record(
                RecentActivityEntity(
                    key = "$source::$uriOrPath",
                    title = title,
                    subtitle = subtitle,
                    source = source,
                    uriOrPath = uriOrPath,
                    mimeType = mime,
                    timestampMs = System.currentTimeMillis(),
                )
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun queryFileSize(uri: Uri): Long = runCatching {
        getApplication<Application>().contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)

    override fun onCleared() {
        drivePollJob?.cancel()
        super.onCleared()
    }
}
