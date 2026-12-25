package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DesktopWindow
import com.example.ui.theme.OutlineStrong
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlass
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextPrimary

@Composable
fun WindowFrame(
    window: DesktopWindow,
    icon: ImageVector,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    BackHandler(enabled = true) { onClose() }

    val outerPaddingH = if (window.isMaximized) 12.dp else 44.dp
    val outerPaddingTop = if (window.isMaximized) 64.dp else 68.dp
    val outerPaddingBottom = if (window.isMaximized) 74.dp else 82.dp
    val shape = RoundedCornerShape(if (window.isMaximized) 18.dp else 22.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99040812))
            .padding(
                start = outerPaddingH,
                end = outerPaddingH,
                top = outerPaddingTop,
                bottom = outerPaddingBottom,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clip(shape)
                .background(PanelGlass.copy(alpha = 0.96f))
                .border(1.dp, OutlineStrong, shape),
        ) {
            // Title bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(Color(0x14FFFFFF))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = window.id.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = window.id.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.testTag("window_min_${window.id.name.lowercase()}"),
                    ) {
                        Icon(
                            Icons.Default.Minimize,
                            contentDescription = "Minimize window",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleMaximize,
                        modifier = Modifier.testTag("window_max_${window.id.name.lowercase()}"),
                    ) {
                        Icon(
                            if (window.isMaximized) Icons.Outlined.FilterNone else Icons.Default.CropSquare,
                            contentDescription = if (window.isMaximized) "Restore window" else "Maximize window",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("window_close_${window.id.name.lowercase()}"),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close window",
                            tint = StatusError,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = OutlineSubtle, thickness = 1.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                content()
            }
        }
    }
}
