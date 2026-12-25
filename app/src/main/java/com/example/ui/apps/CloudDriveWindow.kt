package com.example.ui.apps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DriveAuthState
import com.example.data.model.DriveItem
import com.example.data.model.TransferStatus
import com.example.data.model.formatBytes
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentOnBright
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun CloudDriveWindow(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Connect/Files, 1 = Manual OAuth Config
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DriveItem?>(null) }
    var deleteTarget by remember { mutableStateOf<DriveItem?>(null) }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.uploadUriToDrive(it) } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header notice enforcing Google Drive ONLY policy
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = {
                        Text(if (ui.driveAuthState is DriveAuthState.Connected) "Drive Files" else "Option A: Sign in with Google")
                    },
                    leadingIcon = {
                        Icon(
                            if (ui.driveAuthState is DriveAuthState.Connected) Icons.Default.CloudDone else Icons.Default.Cloud,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("drive_tab_main"),
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Option B: Manual OAuth Config") },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("drive_tab_config"),
                )
            }
            Text(
                text = "Google Drive is the only cloud provider. SMB & WebDAV live under LAN Storage.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }

        Spacer(Modifier.height(12.dp))

        if (selectedTab == 1) {
            ManualOAuthConfigPanel(ui = ui, vm = vm)
        } else {
            when (val auth = ui.driveAuthState) {
                is DriveAuthState.Connected -> {
                    DriveConnectedBrowser(
                        ui = ui,
                        auth = auth,
                        vm = vm,
                        onUploadClick = { uploadLauncher.launch(arrayOf("*/*")) },
                        onNewFolderClick = { showNewFolderDialog = true },
                        onRenameClick = { renameTarget = it },
                        onDeleteClick = { deleteTarget = it },
                    )
                }
                is DriveAuthState.AwaitingDeviceCode -> {
                    DeviceCodePanel(auth = auth, onCancel = vm::cancelGoogleDriveSignIn)
                }
                DriveAuthState.CheckingSession -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = FocusTeal)
                            Spacer(Modifier.height(12.dp))
                            Text("Contacting Google OAuth device endpoint…", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                is DriveAuthState.Error -> {
                    DriveSignInCard(
                        hasClientId = ui.driveConfig.clientId.isNotBlank(),
                        errorMessage = auth.message,
                        onConnect = vm::startGoogleDriveSignIn,
                        onOpenConfig = { selectedTab = 1 },
                    )
                }
                DriveAuthState.Disconnected -> {
                    DriveSignInCard(
                        hasClientId = ui.driveConfig.clientId.isNotBlank(),
                        errorMessage = null,
                        onConnect = vm::startGoogleDriveSignIn,
                        onOpenConfig = { selectedTab = 1 },
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        TextInputDialog(
            title = "Create Drive Folder",
            label = "Folder name",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                showNewFolderDialog = false
                if (name.isNotBlank()) vm.createDriveFolder(name)
            },
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename Drive Item",
            label = "New name",
            initial = target.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                if (name.isNotBlank()) vm.renameDriveItem(target, name)
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete from Google Drive?") },
            text = { Text("Permanently remove \"${target.name}\"?") },
            confirmButton = {
                Button(
                    onClick = { deleteTarget = null; vm.deleteDriveItem(target) },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DriveSignInCard(
    hasClientId: Boolean,
    errorMessage: String?,
    onConnect: () -> Unit,
    onOpenConfig: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(16.dp))
            .background(PanelGlassElevated)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Cloud, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(34.dp))
            Column {
                Text("Connect Google Drive", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Official OAuth 2.0 TV & Limited-Input Device Flow · Scope: drive.file",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }

        if (errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusError.copy(alpha = 0.14f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = StatusError)
                Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = StatusError)
            }
        }

        Text(
            "Sign in cleanly from your phone or computer using a short verification code displayed on this TV. " +
                "Tokens are encrypted with Android Keystore (AES-256-GCM) and never stored in plain text.",
            style = MaterialTheme.typography.bodyLarge,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StatusAmber.copy(alpha = 0.1f))
                .border(1.dp, StatusAmber.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .padding(12.dp),
        ) {
            Text(
                "Minimum-scope transparency: DeskOS TV requests only 'drive.file', which accesses files and folders " +
                    "created or opened by this app — not your entire Google Drive. Broader read/write scopes require Google OAuth app verification.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusAmber,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onConnect,
                modifier = Modifier.testTag("drive_connect_button"),
            ) {
                Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasClientId) "Connect Google Drive" else "Configure & Connect")
            }
            OutlinedButton(
                onClick = onOpenConfig,
                modifier = Modifier.testTag("drive_open_manual_config_button"),
            ) {
                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasClientId) "Edit OAuth Client ID" else "Enter OAuth Client ID")
            }
        }
        Text(
            text = if (hasClientId) "Status: OAuth Client ID saved in Keystore. Ready to start sign-in."
            else "Status: Manual OAuth Client ID required before requesting a device code. No credentials are hardcoded.",
            style = MaterialTheme.typography.bodySmall,
            color = if (hasClientId) StatusGreen else StatusAmber,
        )
    }
}

@Composable
private fun DeviceCodePanel(
    auth: DriveAuthState.AwaitingDeviceCode,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(PanelGlassElevated)
            .border(1.dp, FocusTeal.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Authorize on your phone or computer", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))
        Text("1. Open this verification URL in a browser:", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        Spacer(Modifier.height(6.dp))
        Text(
            text = auth.verificationUrl,
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
            color = AccentBlue,
        )
        Spacer(Modifier.height(18.dp))
        Text("2. Enter this code:", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(FocusTeal.copy(alpha = 0.14f))
                .border(2.dp, FocusTeal, RoundedCornerShape(14.dp))
                .padding(horizontal = 28.dp, vertical = 14.dp),
        ) {
            Text(
                text = auth.userCode,
                fontFamily = MonoFontFamily,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                color = TextPrimary,
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = FocusTeal)
            Text("Waiting for Google authorization…", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("drive_cancel_device_code")) {
            Text("Cancel")
        }
    }
}

@Composable
private fun ManualOAuthConfigPanel(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    var clientId by remember(ui.driveConfig.clientId) { mutableStateOf(ui.driveConfig.clientId) }
    var clientSecret by remember(ui.driveConfig.clientSecret) { mutableStateOf(ui.driveConfig.clientSecret) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(16.dp))
            .background(PanelGlassElevated)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Google OAuth Client Configuration", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Create an OAuth 2.0 Client ID in Google Cloud Console with application type " +
                "\"TVs and Limited Input devices\" and enable the Google Drive API.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StatusAmber.copy(alpha = 0.1f))
                .padding(10.dp),
        ) {
            Text(
                "Important: A Google API Key alone CANNOT access private Google Drive files. " +
                    "Use an OAuth 2.0 Client ID (ends with .apps.googleusercontent.com). " +
                    "Credentials are encrypted using Android Keystore and never hardcoded or logged.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusAmber,
            )
        }
        OutlinedTextField(
            value = clientId,
            onValueChange = { clientId = it },
            label = { Text("OAuth Client ID (TVs & Limited Input devices)") },
            placeholder = { Text("xxxxxxxxxx.apps.googleusercontent.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("drive_client_id_input"),
        )
        OutlinedTextField(
            value = clientSecret,
            onValueChange = { clientSecret = it },
            label = { Text("Client Secret (if issued by Google Cloud Console)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("drive_client_secret_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.saveDriveOAuthConfig(clientId, clientSecret) },
                modifier = Modifier.testTag("drive_save_oauth_config"),
            ) { Text("Save Securely") }
            OutlinedButton(
                onClick = {
                    clientId = ""
                    clientSecret = ""
                    vm.saveDriveOAuthConfig("", "")
                },
            ) { Text("Clear") }
        }
    }
}

@Composable
private fun DriveConnectedBrowser(
    ui: DesktopUiState,
    auth: DriveAuthState.Connected,
    vm: DesktopViewModel,
    onUploadClick: () -> Unit,
    onNewFolderClick: () -> Unit,
    onRenameClick: (DriveItem) -> Unit,
    onDeleteClick: (DriveItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Connected status + actions bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(PanelGlassElevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Default.CloudDone, contentDescription = null, tint = StatusGreen, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    auth.email ?: auth.displayName ?: "Connected Google Account",
                    style = MaterialTheme.typography.titleSmall,
                    color = StatusGreen,
                )
                Text(
                    "Path: ${ui.driveFolderStack.joinToString(" / ") { it.second }}  ·  Scope: drive.file",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            if (ui.driveFolderStack.size > 1) {
                IconButton(onClick = vm::navigateDriveUp) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Parent folder")
                }
            }
            IconButton(onClick = onUploadClick, modifier = Modifier.testTag("drive_upload_button")) {
                Icon(Icons.Default.CloudUpload, contentDescription = "Upload file to Drive")
            }
            IconButton(onClick = onNewFolderClick, modifier = Modifier.testTag("drive_new_folder_button")) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "Create Drive folder")
            }
            IconButton(onClick = vm::refreshDriveFiles, modifier = Modifier.testTag("drive_refresh_button")) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Drive files")
            }
            OutlinedButton(
                onClick = vm::disconnectGoogleDrive,
                modifier = Modifier.testTag("drive_disconnect_button"),
            ) {
                Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Disconnect")
            }
        }

        // Active transfer progress strip
        ui.transfers.firstOrNull { it.status == TransferStatus.RUNNING }?.let { active ->
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AccentBlue.copy(alpha = 0.12f))
                    .padding(10.dp),
            ) {
                Text(
                    "${active.direction.name}: ${active.fileName} (${formatBytes(active.bytesTransferred)} / ${formatBytes(active.totalBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                val progress = if (active.totalBytes > 0) active.bytesTransferred.toFloat() / active.totalBytes else 0f
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = FocusTeal,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            ui.driveLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FocusTeal)
            }
            ui.driveError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = StatusError, modifier = Modifier.size(32.dp))
                    Text(ui.driveError, style = MaterialTheme.typography.bodyLarge, color = StatusError)
                    Button(onClick = vm::refreshDriveFiles) { Text("Retry") }
                }
            }
            ui.driveFiles.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
                    Text(
                        "No DeskOS-accessible files in this folder yet. Upload a file or create a folder to get started.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                    Button(
                        onClick = onUploadClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = AccentOnBright),
                    ) { Text("Upload file") }
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ui.driveFiles, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusable(
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    if (item.isFolder) vm.openDriveFolder(item)
                                    else vm.downloadDriveItemToWorkspace(item, openWhenDone = true)
                                },
                            )
                            .background(PanelGlassElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (item.isFolder) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            contentDescription = null,
                            tint = if (item.isFolder) StatusAmber else AccentBlue,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${if (item.isFolder) "Folder" else formatBytes(item.sizeBytes)} · ${item.modifiedTime.take(10)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        if (!item.isFolder) {
                            IconButton(onClick = { vm.downloadDriveItemToWorkspace(item, openWhenDone = false) }) {
                                Icon(Icons.Default.Download, contentDescription = "Download file")
                            }
                        }
                        IconButton(onClick = { onRenameClick(item) }) {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename file")
                        }
                        IconButton(onClick = { onDeleteClick(item) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete file", tint = StatusError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(value) }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
