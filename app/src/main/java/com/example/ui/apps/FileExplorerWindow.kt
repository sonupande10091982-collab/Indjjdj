package com.example.ui.apps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.DeskOsSettings
import com.example.data.model.FileEntry
import com.example.data.model.FileSortMode
import com.example.data.model.StorageSource
import com.example.data.model.formatBytes
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextMuted
import java.text.DateFormat
import java.util.Date

@Composable
fun FileExplorerWindow(
    ui: DesktopUiState,
    settings: DeskOsSettings,
    vm: DesktopViewModel,
) {
    var showNewFolder by remember { mutableStateOf(false) }
    var showNewTextFile by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }
    var detailsTarget by remember { mutableStateOf<FileEntry?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { vm.onSafFolderPicked(it) } }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.importFileFromPicker(it) } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Source selector row: Workspace | Device App Storage | SAF / USB Folders
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                FilterChip(
                    selected = ui.fileSource == StorageSource.WORKSPACE,
                    onClick = { vm.selectFileSource(StorageSource.WORKSPACE) },
                    label = { Text("Workspace") },
                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("files_tab_workspace"),
                )
            }
            item {
                FilterChip(
                    selected = ui.fileSource == StorageSource.DEVICE_APP_FILES,
                    onClick = { vm.selectFileSource(StorageSource.DEVICE_APP_FILES) },
                    label = { Text("Device Storage") },
                    leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("files_tab_device"),
                )
            }
            items(settings.pinnedSafUris) { uriStr ->
                FilterChip(
                    selected = ui.fileSource == StorageSource.SAF_TREE && ui.activeSafTreeUri == uriStr,
                    onClick = { vm.selectFileSource(StorageSource.SAF_TREE, uriStr) },
                    label = { Text(vm.getSafDisplayName(uriStr)) },
                    leadingIcon = { Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
            item {
                OutlinedButton(
                    onClick = { safTreeLauncher.launch(null) },
                    modifier = Modifier.testTag("files_add_saf_folder"),
                ) {
                    Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add USB / Folder (SAF)")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (ui.fileSource != StorageSource.SAF_TREE) {
                IconButton(onClick = vm::navigateUpDirectory) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Parent folder")
                }
            }
            OutlinedTextField(
                value = ui.fileQuery,
                onValueChange = vm::updateFileQuery,
                placeholder = { Text("Search files…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("files_search_input"),
            )
            Box {
                OutlinedButton(onClick = { sortMenuExpanded = true }) {
                    Text("Sort: ${ui.fileSortMode.label}")
                }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    FileSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            onClick = { sortMenuExpanded = false; vm.setFileSortMode(mode) },
                        )
                    }
                }
            }
            if (ui.clipboard != null) {
                Button(onClick = vm::pasteClipboardHere, modifier = Modifier.testTag("files_paste_button")) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Paste")
                }
            }
            IconButton(onClick = { showNewFolder = true }, modifier = Modifier.testTag("files_new_folder")) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "New folder")
            }
            if (ui.fileSource != StorageSource.SAF_TREE) {
                IconButton(onClick = { showNewTextFile = true }) {
                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = "New text file")
                }
            }
            IconButton(onClick = { importFileLauncher.launch(arrayOf("*/*")) }) {
                Icon(Icons.Default.UploadFile, contentDescription = "Import file")
            }
            IconButton(onClick = vm::refreshFiles) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = when (ui.fileSource) {
                StorageSource.WORKSPACE -> "Internal Workspace: ${ui.currentFileDir?.name ?: "root"}"
                StorageSource.DEVICE_APP_FILES -> "Device Storage (App-scoped): ${ui.currentFileDir?.name ?: "root"}"
                StorageSource.SAF_TREE -> "SAF / USB Tree: ${ui.activeSafTreeUri?.let { vm.getSafDisplayName(it) } ?: "No folder selected"}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        Spacer(Modifier.height(8.dp))

        when {
            ui.fileLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FocusTeal)
            }
            ui.fileError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ui.fileError, color = StatusError)
                    Button(onClick = vm::refreshFiles) { Text("Retry") }
                }
            }
            ui.fileEntries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = TextMuted, modifier = Modifier.size(38.dp))
                    Text(
                        if (ui.fileSource == StorageSource.SAF_TREE && ui.activeSafTreeUri == null)
                            "Select a USB drive or Downloads folder using \"Add USB / Folder (SAF)\"."
                        else "This folder is empty. Import files or create a new folder.",
                        color = TextMuted,
                    )
                    Button(onClick = { importFileLauncher.launch(arrayOf("*/*")) }) {
                        Text("Import File")
                    }
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ui.fileEntries, key = { it.id }) { entry ->
                    val icon = when {
                        entry.isDirectory -> Icons.Default.Folder
                        entry.name.endsWith(".pdf", true) -> Icons.Default.PictureAsPdf
                        entry.mimeType.startsWith("video/") -> Icons.Default.VideoFile
                        entry.mimeType.startsWith("audio/") -> Icons.Default.AudioFile
                        else -> Icons.Default.InsertDriveFile
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusable(
                                shape = RoundedCornerShape(12.dp),
                                onClick = { vm.openFileEntry(entry) },
                            )
                            .background(PanelGlassElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (entry.isDirectory) StatusAmber else AccentBlue,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${if (entry.isDirectory) "Folder" else formatBytes(entry.sizeBytes)} · ${DateFormat.getDateInstance().format(Date(entry.lastModifiedMs.coerceAtLeast(0L)))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        IconButton(onClick = { vm.setClipboard(entry, isCut = false) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                        }
                        IconButton(onClick = { vm.setClipboard(entry, isCut = true) }) {
                            Icon(Icons.Default.ContentCut, contentDescription = "Move")
                        }
                        IconButton(onClick = { renameTarget = entry }) {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename")
                        }
                        IconButton(onClick = { detailsTarget = entry }) {
                            Icon(Icons.Default.Info, contentDescription = "File details")
                        }
                        IconButton(onClick = { deleteTarget = entry }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = StatusError)
                        }
                    }
                }
            }
        }
    }

    if (showNewFolder) {
        TextInputDialog("New Folder", "Folder name", "", "Create", { showNewFolder = false }) {
            showNewFolder = false
            if (it.isNotBlank()) vm.createLocalFolder(it)
        }
    }
    if (showNewTextFile) {
        var name by remember { mutableStateOf("note.txt") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTextFile = false },
            title = { Text("Create Text File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Filename") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Content") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = { showNewTextFile = false; vm.createLocalTextFile(name, body) }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewTextFile = false }) { Text("Cancel") } },
        )
    }
    renameTarget?.let { target ->
        TextInputDialog("Rename", "New name", target.name, "Rename", { renameTarget = null }) {
            renameTarget = null
            if (it.isNotBlank()) vm.renameFileEntry(target, it)
        }
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${target.name}\"?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { deleteTarget = null; vm.deleteFileEntry(target) },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
    detailsTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            title = { Text(target.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Source: ${target.source.name}")
                    Text("Type: ${target.mimeType}")
                    Text("Size: ${if (target.isDirectory) "Directory" else formatBytes(target.sizeBytes)}")
                    Text("Writable: ${if (target.canWrite) "Yes" else "Read-only"}")
                    Text("Location: ${target.pathOrUri}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            },
            confirmButton = { Button(onClick = { detailsTarget = null }) { Text("Close") } },
        )
    }
}
