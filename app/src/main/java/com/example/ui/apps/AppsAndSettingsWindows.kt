package com.example.ui.apps

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.data.model.DeskAppId
import com.example.data.model.DeskOsSettings
import com.example.data.model.DriveAuthState
import com.example.data.model.WallpaperId
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.components.WallpaperLayer
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted

fun appIconFor(id: DeskAppId): ImageVector = when (id) {
    DeskAppId.APPS -> Icons.Default.Apps
    DeskAppId.DRIVE -> Icons.Default.Cloud
    DeskAppId.FILES -> Icons.Default.Folder
    DeskAppId.LAN -> Icons.Default.Lan
    DeskAppId.PDF -> Icons.Default.PictureAsPdf
    DeskAppId.MEDIA -> Icons.Default.PlayCircle
    DeskAppId.NOTES -> Icons.Default.EditNote
    DeskAppId.CALCULATOR -> Icons.Default.Calculate
    DeskAppId.SETTINGS -> Icons.Default.Settings
    DeskAppId.STATUS -> Icons.Default.Info
}

@Composable
fun AllAppsWindow(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("DeskOS Workspace") })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Installed TV Apps (${ui.installedApps.size})") })
        }
        Spacer(Modifier.height(12.dp))
        if (tab == 0) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(DeskAppId.entries.filter { it != DeskAppId.APPS }) { id ->
                    Column(
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(16.dp), onClick = { vm.openWindow(id) })
                            .background(PanelGlassElevated)
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(appIconFor(id), contentDescription = null, tint = AccentBlue, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(id.title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                        Text(id.subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            when {
                ui.appsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FocusTeal)
                }
                ui.installedApps.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No other launchable TV apps detected.", color = TextMuted)
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(ui.installedApps, key = { it.packageName }) { app ->
                        val bmp = remember(app.packageName) {
                            runCatching { app.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
                        }
                        Column(
                            modifier = Modifier
                                .tvFocusable(
                                    shape = RoundedCornerShape(16.dp),
                                    onClick = { vm.launchInstalledApp(app.packageName) },
                                )
                                .background(PanelGlassElevated)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                            } else {
                                Icon(Icons.Default.Apps, contentDescription = null, tint = FocusTeal, modifier = Modifier.size(36.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                app.label,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(if (app.isLeanback) "Android TV" else "Mobile", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsWindow(
    settings: DeskOsSettings,
    vm: DesktopViewModel,
) {
    val context = LocalContext.current
    var profileDraft by remember(settings.profileName) { mutableStateOf(settings.profileName) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Profile & Display preferences
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PanelGlassElevated)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = profileDraft,
                onValueChange = { profileDraft = it },
                label = { Text("Desktop Profile Name") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("settings_profile_input"),
            )
            Button(onClick = { vm.setProfileName(profileDraft); vm.showMessage("Profile name saved.") }) {
                Text("Save")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("24-hour clock", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(8.dp))
                Switch(checked = settings.use24HourClock, onCheckedChange = vm::setUse24HourClock)
            }
        }

        // 8 Selectable Wallpapers
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Desktop Wallpaper (8 built-in themes)", style = MaterialTheme.typography.titleMedium)
            val rows = WallpaperId.entries.chunked(4)
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEach { wp ->
                        val selected = settings.wallpaperId == wp
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(
                                    shape = RoundedCornerShape(12.dp),
                                    focusedBorderColor = FocusTeal,
                                    unfocusedBorderColor = if (selected) StatusGreen else OutlineSubtle,
                                    onClick = { vm.setWallpaper(wp) },
                                )
                                .background(PanelGlassElevated)
                                .padding(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(8.dp)),
                            ) {
                                WallpaperLayer(wallpaperId = wp)
                                if (selected) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = StatusGreen,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(wp.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(wp.description, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Quick Android System Controls (TV-friendly intents)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) {
                Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Wi-Fi Settings")
            }
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) {
                Icon(Icons.Default.DisplaySettings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Display Settings")
            }
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) {
                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Default Home App")
            }
            Button(onClick = { vm.openWindow(DeskAppId.DRIVE) }) {
                Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Google Drive OAuth")
            }
        }
    }
}

@Composable
fun SystemStatusWindow(ui: DesktopUiState) {
    val cards = listOf(
        Triple("Google Drive (Only Cloud Provider)", if (ui.driveAuthState is DriveAuthState.Connected) "Connected (OAuth verified)" else "Ready for OAuth Client ID", ui.driveAuthState is DriveAuthState.Connected),
        Triple("LAN Storage (SMB2/3 & WebDAV)", "${ui.lanServers.size} server profile(s) configured (separate from Cloud)", true),
        Triple("File Explorer & SAF / USB", "Workspace + Device app storage + persisted SAF folder trees", true),
        Triple("PDF Studio (PDFBox-Android)", "Preview, search, rotate, annotate, highlight, reorder, merge, split & save", true),
        Triple("Media Player (Media3 ExoPlayer)", "Local/SAF video & audio, HTTPS streams, speed control & queue", true),
        Triple("Security & Permissions", "Android Keystore AES-256-GCM vault · HTTPS-default · No broad storage perms", true),
        Triple("Notes & Calculator", "Local Room database persistence & safe expression evaluator", true),
        Triple("Android TV Compatibility", "minSdk 30 · Landscape · D-pad focus rings · HOME & LEANBACK intents", true),
    )
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { (title, desc, healthy) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelGlassElevated)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    if (healthy) Icons.Default.Security else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (healthy) StatusGreen else StatusAmber,
                )
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
    }
}
