package com.example.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.LanProtocol
import com.example.data.model.LanServerConfig
import com.example.data.model.formatBytes
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextMuted
import java.util.UUID

@Composable
fun LanStorageWindow(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // Left: Saved SMB2/3 & WebDAV servers
        Column(
            modifier = Modifier
                .width(280.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(PanelGlassElevated)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Lan, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("LAN / Network", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("lan_add_server")) {
                    Icon(Icons.Default.Add, contentDescription = "Add SMB or WebDAV server")
                }
            }
            Text(
                "Strictly separate from Google Drive cloud storage. Credentials are Keystore-encrypted.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
            Spacer(Modifier.height(10.dp))
            if (ui.lanServers.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OutlinedButton(onClick = { showAddDialog = true }) {
                        Text("Add SMB / WebDAV")
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ui.lanServers, key = { it.id }) { srv ->
                        val selected = ui.activeLanServer?.id == srv.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    focusedBorderColor = FocusTeal,
                                    unfocusedBorderColor = if (selected) AccentBlue else OutlineSubtle,
                                    onClick = { vm.connectLanServer(srv) },
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (srv.protocol == LanProtocol.SMB) Icons.Default.Storage else Icons.Default.Dns,
                                contentDescription = null,
                                tint = if (srv.protocol == LanProtocol.SMB) StatusAmber else AccentBlue,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(srv.name, style = MaterialTheme.typography.titleSmall)
                                Text(srv.protocol.label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            IconButton(onClick = { vm.deleteLanServer(srv.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove server", tint = StatusError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Right: Live remote listing
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val active = ui.activeLanServer
            if (active == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lan, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                        Text("Select or add an SMB2/3 share or HTTPS WebDAV server.", color = TextMuted)
                        Button(onClick = { showAddDialog = true }) { Text("Configure Server") }
                    }
                }
            } else {
                Text("${active.name} · ${active.protocol.label}", style = MaterialTheme.typography.titleMedium)
                Text(ui.lanCurrentPath.ifBlank { active.hostOrUrl }, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Spacer(Modifier.height(10.dp))
                when {
                    ui.lanLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FocusTeal)
                    }
                    ui.lanError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(ui.lanError, color = StatusError)
                            Button(onClick = { vm.connectLanServer(active, ui.lanCurrentPath) }) { Text("Retry") }
                        }
                    }
                    ui.lanEntries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No files returned from this LAN location.", color = TextMuted)
                    }
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ui.lanEntries, key = { it.path }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = { vm.openLanEntry(entry) })
                                    .background(PanelGlassElevated)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (entry.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) StatusAmber else AccentBlue,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (entry.isDirectory) "Folder" else formatBytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var protocol by remember { mutableStateOf(LanProtocol.SMB) }
        var name by remember { mutableStateOf("") }
        var hostOrUrl by remember { mutableStateOf("") }
        var share by remember { mutableStateOf("") }
        var domain by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add LAN Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = protocol == LanProtocol.SMB,
                            onClick = { protocol = LanProtocol.SMB },
                            label = { Text("SMB2/3") },
                        )
                        FilterChip(
                            selected = protocol == LanProtocol.WEBDAV,
                            onClick = { protocol = LanProtocol.WEBDAV },
                            label = { Text("WebDAV (HTTPS)") },
                        )
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(
                        value = hostOrUrl,
                        onValueChange = { hostOrUrl = it },
                        label = { Text(if (protocol == LanProtocol.SMB) "Server Host / IP" else "HTTPS WebDAV URL") },
                        placeholder = { Text(if (protocol == LanProtocol.SMB) "192.168.1.20" else "https://nas.local/webdav") },
                        singleLine = true,
                    )
                    if (protocol == LanProtocol.SMB) {
                        OutlinedTextField(value = share, onValueChange = { share = it }, label = { Text("Share Name") }, singleLine = true)
                        OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Domain (optional)") }, singleLine = true)
                    }
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cfg = LanServerConfig(
                        id = UUID.randomUUID().toString(),
                        name = name.ifBlank { if (protocol == LanProtocol.SMB) "SMB Share" else "WebDAV Server" },
                        protocol = protocol,
                        hostOrUrl = hostOrUrl.trim(),
                        shareName = share.trim(),
                        domain = domain.trim(),
                        username = username.trim(),
                    )
                    showAddDialog = false
                    vm.saveLanServer(cfg, password)
                    vm.connectLanServer(cfg)
                }) { Text("Save & Connect") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }
}
