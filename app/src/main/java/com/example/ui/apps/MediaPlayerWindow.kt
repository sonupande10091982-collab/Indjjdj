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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.MediaQueueItem
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextMuted
import java.util.UUID

@Composable
fun MediaPlayerWindow(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    val context = LocalContext.current
    var showUrlDialog by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "Unable to play this media stream."
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) playbackError = null
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(ui.currentMedia?.uriString) {
        val media = ui.currentMedia ?: return@LaunchedEffect
        playbackError = null
        exoPlayer.setMediaItem(MediaItem.fromUri(media.uriString.toUri()))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(ui.mediaSpeed) {
        exoPlayer.setPlaybackSpeed(ui.mediaSpeed)
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.addMediaUri(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { mediaPicker.launch(arrayOf("video/*", "audio/*")) },
                modifier = Modifier.testTag("media_open_local"),
            ) {
                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Local Media")
            }
            OutlinedButton(
                onClick = { showUrlDialog = true },
                modifier = Modifier.testTag("media_open_url"),
            ) {
                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Stream URL")
            }
            Spacer(Modifier.weight(1f))
            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                FilterChip(
                    selected = ui.mediaSpeed == speed,
                    onClick = { vm.setMediaSpeed(speed) },
                    label = { Text("${speed}x") },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (ui.currentMedia == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = TextMuted, modifier = Modifier.size(48.dp))
                        Text("Choose a local video/audio file or HTTPS stream URL to play with Media3.", color = TextMuted)
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                            }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) view.player = exoPlayer
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                playbackError?.let { err ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xCC2A0D12))
                            .padding(10.dp),
                    ) {
                        Text(err, color = StatusError, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .width(240.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PanelGlassElevated)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text("Playback Queue", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                if (ui.mediaQueue.isEmpty()) {
                    Text("Opened media files appear here.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ui.mediaQueue, key = { it.id }) { item ->
                            val isActive = ui.currentMedia?.id == item.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusable(
                                        shape = RoundedCornerShape(10.dp),
                                        focusedBorderColor = FocusTeal,
                                        unfocusedBorderColor = if (isActive) AccentBlue else OutlineSubtle,
                                        onClick = { vm.playMediaItem(item) },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (item.isVideo) Icons.Default.VideoFile else Icons.Default.AudioFile,
                                    contentDescription = null,
                                    tint = if (isActive) FocusTeal else AccentBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(item.title, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    Text(item.sourceLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUrlDialog) {
        TextInputDialog(
            title = "Open Network Media URL",
            label = "HTTPS MP4 / HLS / DASH / Audio URL",
            initial = "https://",
            confirmLabel = "Play",
            onDismiss = { showUrlDialog = false },
            onConfirm = { url ->
                showUrlDialog = false
                if (url.startsWith("https://", true) || url.startsWith("http://localhost", true)) {
                    vm.playMediaItem(
                        MediaQueueItem(
                            id = UUID.randomUUID().toString(),
                            title = url.substringAfterLast('/').ifBlank { "Network Stream" },
                            uriString = url.trim(),
                            sourceLabel = "Stream URL",
                            isVideo = !url.endsWith(".mp3", true) && !url.endsWith(".wav", true),
                        )
                    )
                } else {
                    vm.showMessage("Enter a valid HTTPS stream URL.")
                }
            },
        )
    }
}
