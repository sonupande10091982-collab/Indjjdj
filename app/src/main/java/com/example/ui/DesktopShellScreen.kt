package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DeskAppId
import com.example.data.model.DriveAuthState
import com.example.data.model.TransferStatus
import com.example.data.model.formatBytes
import com.example.ui.apps.AllAppsWindow
import com.example.ui.apps.CalculatorWindow
import com.example.ui.apps.CloudDriveWindow
import com.example.ui.apps.FileExplorerWindow
import com.example.ui.apps.LanStorageWindow
import com.example.ui.apps.MediaPlayerWindow
import com.example.ui.apps.NotesWindow
import com.example.ui.apps.PdfStudioWindow
import com.example.ui.apps.SettingsWindow
import com.example.ui.apps.SystemStatusWindow
import com.example.ui.apps.appIconFor
import com.example.ui.components.WallpaperLayer
import com.example.ui.components.WindowFrame
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentOnBright
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.OutlineStrong
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlass
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DesktopShellScreen(vm: DesktopViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val recent by vm.recentActivity.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    LaunchedEffect(ui.message) {
        val msg = ui.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val clockText = remember(nowMs, settings.use24HourClock) {
        val fmt = if (settings.use24HourClock) "HH:mm" else "hh:mm"
        SimpleDateFormat(fmt, Locale.getDefault()).format(Date(nowMs))
    }
    val dateLong = remember(nowMs) {
        SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault()).format(Date(nowMs))
    }
    val dateShort = remember(nowMs) {
        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(nowMs))
    }

    val isDriveConnected = ui.driveAuthState is DriveAuthState.Connected
    val activeTransfers = ui.transfers.count { it.status == TransferStatus.RUNNING }

    Box(modifier = Modifier.fillMaxSize()) {
        // Wallpaper Layer
        WallpaperLayer(wallpaperId = settings.wallpaperId)

        // Main Shell (TopBar + Middle Grid + Bottom Dock)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            val showRightPanel = maxWidth >= 900.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ---- Top Bar ----
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PanelGlass.copy(alpha = 0.72f))
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Brand mark
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(AccentBlue, FocusTeal))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("D", color = AccentOnBright, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    }
                    Column {
                        Text("DeskOS TV", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("YOUR TV. YOUR WORKSPACE.", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = TextMuted)
                    }
                    OutlinedTextField(
                        value = ui.globalSearch,
                        onValueChange = vm::updateGlobalSearch,
                        placeholder = { Text("Search workspace apps…", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.submitGlobalSearch() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FocusTeal,
                            unfocusedBorderColor = OutlineSubtle,
                            focusedContainerColor = Color(0x14FFFFFF),
                            unfocusedContainerColor = Color(0x0DFFFFFF),
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("global_search_input"),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isDriveConnected) StatusGreen else StatusAmber)
                        )
                        Text(
                            if (isDriveConnected) "Drive Connected" else "Local Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                    Text(dateShort, style = MaterialTheme.typography.labelMedium, color = TextMuted)
                }

                // ---- Middle Area: Rail + Center Desktop + Right Panel ----
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Left Navigation Rail
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(PanelGlass.copy(alpha = 0.65f))
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RailButton(Icons.Default.Home, "Home", active = ui.windows.none { !it.isMinimized }) {
                            ui.windows.filter { !it.isMinimized }.forEach { vm.minimizeWindow(it.id) }
                        }
                        RailButton(Icons.Default.Apps, "All Apps", active = false) { vm.openWindow(DeskAppId.APPS) }
                        RailButton(Icons.Default.Cloud, "Google Drive", active = false) { vm.openWindow(DeskAppId.DRIVE) }
                        RailButton(Icons.Default.Folder, "Files", active = false) { vm.openWindow(DeskAppId.FILES) }
                        RailButton(Icons.Default.Lan, "LAN Storage", active = false) { vm.openWindow(DeskAppId.LAN) }
                        RailButton(Icons.Default.PictureAsPdf, "PDF Studio", active = false) { vm.openWindow(DeskAppId.PDF) }
                        RailButton(Icons.Default.PlayCircle, "Media Player", active = false) { vm.openWindow(DeskAppId.MEDIA) }
                        Spacer(Modifier.weight(1f))
                        RailButton(Icons.Default.Settings, "Settings", active = false) { vm.openWindow(DeskAppId.SETTINGS) }
                    }

                    // Center Desktop Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Hero Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xB8254A77), Color(0x99144350), Color(0xA6132B40))
                                    )
                                )
                                .border(1.dp, OutlineStrong, RoundedCornerShape(22.dp))
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                        ) {
                            Text(
                                "A DESKTOP EXPERIENCE FOR ANDROID TV",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                letterSpacing = 1.6.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Everything in one\ncalm workspace.",
                                style = MaterialTheme.typography.displaySmall,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "SAF files, Google Drive OAuth, LAN SMB/WebDAV storage, PDFBox Studio and Media3 playback.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { vm.openWindow(DeskAppId.APPS) },
                                    colors = ButtonDefaults.buttonColors(containerColor = FocusTeal, contentColor = AccentOnBright),
                                    modifier = Modifier.testTag("hero_open_workspace"),
                                ) {
                                    Text("Open workspace", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = { vm.openWindow(DeskAppId.DRIVE) },
                                    modifier = Modifier.testTag("hero_manage_drive"),
                                ) {
                                    Text("Google Drive")
                                }
                                OutlinedButton(onClick = { vm.openWindow(DeskAppId.LAN) }) {
                                    Text("LAN Storage")
                                }
                            }
                        }

                        // 3 Metrics Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MetricCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.Folder,
                                label = "Local Workspace",
                                value = "${ui.localFileCount} files",
                                onClick = { vm.openWindow(DeskAppId.FILES) },
                            )
                            MetricCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.Cloud,
                                label = "Google Drive",
                                value = if (isDriveConnected) "Connected" else "Not connected",
                                valueColor = if (isDriveConnected) StatusGreen else StatusAmber,
                                onClick = { vm.openWindow(DeskAppId.DRIVE) },
                            )
                            MetricCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.Sync,
                                label = "Transfers / LAN",
                                value = if (activeTransfers > 0) "$activeTransfers running" else "${ui.lanServers.size} LAN saved",
                                onClick = { vm.openWindow(DeskAppId.LAN) },
                            )
                        }

                        // Workspace Apps Grid + Recent Activity
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Workspace Apps Card
                            Column(
                                modifier = Modifier
                                    .weight(1.45f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(PanelGlass.copy(alpha = 0.7f))
                                    .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
                                    .padding(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Workspace apps", style = MaterialTheme.typography.titleMedium)
                                    Text("D-pad · Enter · Back", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Spacer(Modifier.height(10.dp))
                                val tileApps = listOf(
                                    DeskAppId.FILES, DeskAppId.DRIVE, DeskAppId.LAN, DeskAppId.PDF,
                                    DeskAppId.MEDIA, DeskAppId.NOTES, DeskAppId.CALCULATOR, DeskAppId.SETTINGS,
                                )
                                tileApps.chunked(4).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowItems.forEach { appId ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .tvFocusable(
                                                        shape = RoundedCornerShape(14.dp),
                                                        onClick = { vm.openWindow(appId) },
                                                    )
                                                    .background(Color(0x0DFFFFFF))
                                                    .padding(vertical = 12.dp, horizontal = 6.dp)
                                                    .testTag("tile_${appId.name.lowercase()}"),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(11.dp))
                                                        .background(AccentBlue.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(appIconFor(appId), contentDescription = null, tint = AccentBlue, modifier = Modifier.size(20.dp))
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    appId.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    appId.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    color = TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Recent Activity Card
                            Column(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(PanelGlass.copy(alpha = 0.7f))
                                    .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
                                    .padding(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Recent activity", style = MaterialTheme.typography.titleMedium)
                                    Text("${recent.size} items", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Spacer(Modifier.height(10.dp))
                                if (recent.isEmpty()) {
                                    Text(
                                        "Files, PDFs, and media opened in DeskOS TV appear here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                    )
                                } else {
                                    recent.take(5).forEach { act ->
                                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                            Text(act.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${act.source} · ${act.subtitle}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right Status Panel (shown on wide TV / tablet screens)
                    if (showRightPanel) {
                        Column(
                            modifier = Modifier.width(245.dp).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(PanelGlass.copy(alpha = 0.72f))
                                    .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                    .padding(16.dp),
                            ) {
                                Text(clockText, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(dateLong, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(AccentBlue, FocusTeal))),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            settings.profileName.firstOrNull()?.uppercase() ?: "D",
                                            color = AccentOnBright,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Column {
                                        Text(settings.profileName, style = MaterialTheme.typography.titleSmall)
                                        Text("Device workspace", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(PanelGlass.copy(alpha = 0.72f))
                                    .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Storage overview", style = MaterialTheme.typography.titleSmall)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Workspace", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    Text(formatBytes(ui.localBytesUsed), style = MaterialTheme.typography.bodySmall)
                                }
                                LinearProgressIndicator(
                                    progress = { (ui.localFileCount / 25f).coerceIn(0.05f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = FocusTeal,
                                )
                                Text("${settings.pinnedSafUris.size} SAF / USB folder(s) pinned", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(PanelGlass.copy(alpha = 0.72f))
                                    .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Google Drive status", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isDriveConnected) "OAuth session active with drive.file scope."
                                    else "Configure OAuth Client ID or sign in using TV Device Flow.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDriveConnected) StatusGreen else StatusAmber,
                                )
                                OutlinedButton(
                                    onClick = { vm.openWindow(DeskAppId.DRIVE) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Open Google Drive")
                                }
                                OutlinedButton(
                                    onClick = { vm.openWindow(DeskAppId.STATUS) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("System Status")
                                }
                            }
                        }
                    }
                }

                // ---- Bottom Dock & Taskbar Switcher ----
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(60.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(PanelGlass.copy(alpha = 0.80f))
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    val dockApps = listOf(DeskAppId.FILES, DeskAppId.DRIVE, DeskAppId.LAN, DeskAppId.PDF, DeskAppId.MEDIA, DeskAppId.NOTES)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        dockApps.forEach { appId ->
                            val isOpen = ui.windows.any { it.id == appId }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusable(
                                        shape = RoundedCornerShape(14.dp),
                                        unfocusedBorderColor = if (isOpen) FocusTeal.copy(alpha = 0.6f) else Color.Transparent,
                                        onClick = { vm.openWindow(appId) },
                                    )
                                    .background(if (isOpen) AccentBlue.copy(alpha = 0.2f) else Color(0x12FFFFFF))
                                    .testTag("dock_${appId.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(appIconFor(appId), contentDescription = appId.title, tint = TextPrimary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    if (ui.windows.isNotEmpty()) {
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.width(1.dp).height(28.dp).background(OutlineSubtle))
                        Spacer(Modifier.width(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ui.windows.forEach { win ->
                                OutlinedButton(onClick = { vm.openWindow(win.id) }) {
                                    Text(win.id.title, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Top Window Overlay
        val topWindow = ui.windows.filterNot { it.isMinimized }.maxByOrNull { it.zIndex }
        AnimatedVisibility(
            visible = topWindow != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            topWindow?.let { win ->
                WindowFrame(
                    window = win,
                    icon = appIconFor(win.id),
                    onMinimize = { vm.minimizeWindow(win.id) },
                    onToggleMaximize = { vm.toggleMaximizeWindow(win.id) },
                    onClose = { vm.closeWindow(win.id) },
                ) {
                    when (win.id) {
                        DeskAppId.APPS -> AllAppsWindow(ui, vm)
                        DeskAppId.DRIVE -> CloudDriveWindow(ui, vm)
                        DeskAppId.FILES -> FileExplorerWindow(ui, settings, vm)
                        DeskAppId.LAN -> LanStorageWindow(ui, vm)
                        DeskAppId.PDF -> PdfStudioWindow(ui, vm)
                        DeskAppId.MEDIA -> MediaPlayerWindow(ui, vm)
                        DeskAppId.NOTES -> NotesWindow(notes, vm)
                        DeskAppId.CALCULATOR -> CalculatorWindow(ui, vm)
                        DeskAppId.SETTINGS -> SettingsWindow(settings, vm)
                        DeskAppId.STATUS -> SystemStatusWindow(ui)
                    }
                }
            }
        }

        // Toast / Snackbar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 78.dp),
        ) { data ->
            Snackbar(
                containerColor = PanelGlassElevated,
                contentColor = TextPrimary,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun RailButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .tvFocusable(
                shape = RoundedCornerShape(14.dp),
                unfocusedBorderColor = if (active) FocusTeal.copy(alpha = 0.5f) else Color.Transparent,
                onClick = onClick,
            )
            .background(if (active) AccentBlue.copy(alpha = 0.22f) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (active) FocusTeal else TextMuted,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .tvFocusable(shape = RoundedCornerShape(16.dp), onClick = onClick)
            .background(PanelGlass.copy(alpha = 0.72f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(AccentBlue.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold)
        }
    }
}
