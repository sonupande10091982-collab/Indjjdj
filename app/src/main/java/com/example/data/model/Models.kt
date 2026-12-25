package com.example.data.model

import android.graphics.drawable.Drawable

enum class DeskAppId(val title: String, val subtitle: String) {
    APPS("All Apps", "Workspace & TV apps"),
    DRIVE("Google Drive", "Only cloud provider"),
    FILES("File Explorer", "Local & USB / SAF"),
    LAN("LAN Storage", "SMB2/3 & WebDAV"),
    PDF("PDF Studio", "PDFBox editor"),
    MEDIA("Media Player", "Media3 playback"),
    NOTES("Notes", "Local Room notes"),
    CALCULATOR("Calculator", "Quick arithmetic"),
    SETTINGS("Settings", "System & wallpaper"),
    STATUS("System Status", "Capabilities & audit"),
}

data class DesktopWindow(
    val id: DeskAppId,
    val zIndex: Int,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
)

enum class WallpaperId(val label: String, val description: String, val isImage: Boolean) {
    AURORA("Aurora Glass", "Sapphire & teal translucent waves", true),
    ALPINE("Alpine Twilight", "Calm dusk mountain reflection", true),
    DUSK("Canyon Dusk", "Charcoal dunes & amber horizon", true),
    NEBULA("Obsidian Nebula", "Deep space indigo starfield", true),
    MIDNIGHT_OCEAN("Midnight Ocean", "Layered sapphire radial glow", false),
    EMERALD_HORIZON("Emerald Horizon", "Dark teal atmospheric wash", false),
    SLATE_MINIMAL("Slate Minimal", "Subtle blueprint grid surface", false),
    DEEP_CARBON("Deep Carbon", "OLED pure dark studio vignette", false),
}

data class DeskOsSettings(
    val profileName: String = "Local Profile",
    val wallpaperId: WallpaperId = WallpaperId.AURORA,
    val use24HourClock: Boolean = false,
    val highVisibilityFocus: Boolean = true,
    val pinnedSafUris: List<String> = emptyList(),
)

data class InstalledTvApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isLeanback: Boolean,
)

// File Explorer Models
enum class StorageSource {
    WORKSPACE,
    DEVICE_APP_FILES,
    SAF_TREE,
}

enum class FileSortMode(val label: String) {
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    DATE_DESC("Newest"),
    SIZE_DESC("Largest"),
    TYPE("Type"),
}

data class FileEntry(
    val id: String,
    val name: String,
    val pathOrUri: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String,
    val source: StorageSource,
    val canWrite: Boolean = true,
)

data class ClipboardItem(
    val entry: FileEntry,
    val isCut: Boolean,
)

// Google Drive OAuth & File Models
sealed interface DriveAuthState {
    data object Disconnected : DriveAuthState
    data object CheckingSession : DriveAuthState
    data class AwaitingDeviceCode(
        val verificationUrl: String,
        val userCode: String,
        val deviceCode: String,
        val expiresAtEpochMs: Long,
        val intervalSec: Int,
    ) : DriveAuthState
    data class Connected(
        val email: String?,
        val displayName: String?,
        val scope: String,
        val connectedAtMs: Long,
    ) : DriveAuthState
    data class Error(val message: String) : DriveAuthState
}

data class DriveItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTime: String,
    val parentId: String?,
    val isFolder: Boolean,
)

data class DriveOAuthConfig(
    val clientId: String = "",
    val clientSecret: String = "",
)

// LAN Storage Models (Strictly Separate from Google Drive)
enum class LanProtocol(val label: String) {
    SMB("SMB2 / SMB3"),
    WEBDAV("WebDAV"),
}

data class LanServerConfig(
    val id: String,
    val name: String,
    val protocol: LanProtocol,
    val hostOrUrl: String,
    val shareName: String = "",
    val domain: String = "",
    val username: String = "",
)

data class LanEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
)

// Transfer Queue Models
enum class TransferStatus { QUEUED, RUNNING, COMPLETED, FAILED, CANCELLED }
enum class TransferDirection { UPLOAD, DOWNLOAD }

data class TransferItem(
    val id: String,
    val fileName: String,
    val provider: String,
    val direction: TransferDirection,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val status: TransferStatus,
    val errorMessage: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

// PDF Studio Models
data class PdfSearchHit(
    val pageIndex: Int,
    val snippet: String,
)

data class PdfDocumentState(
    val uriString: String? = null,
    val localFilePath: String? = null,
    val fileName: String = "",
    val pageCount: Int = 0,
    val currentPageIndex: Int = 0,
    val zoom: Float = 1.0f,
    val isDirty: Boolean = false,
    val statusMessage: String? = null,
    val searchQuery: String = "",
    val searchHits: List<PdfSearchHit> = emptyList(),
)

// Media Player Models
data class MediaQueueItem(
    val id: String,
    val title: String,
    val uriString: String,
    val sourceLabel: String,
    val isVideo: Boolean,
)

// Formatting helpers
fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "—"
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (value >= 10.0) String.format("%.0f %s", value, units[index])
    else String.format("%.1f %s", value, units[index])
}
