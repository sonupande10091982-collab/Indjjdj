package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.WallpaperId

@Composable
fun WallpaperLayer(
    wallpaperId: WallpaperId,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        val drawableRes = when (wallpaperId) {
            WallpaperId.AURORA -> R.drawable.img_wallpaper_aurora
            WallpaperId.ALPINE -> R.drawable.img_wallpaper_alpine
            WallpaperId.DUSK -> R.drawable.img_wallpaper_dusk
            WallpaperId.NEBULA -> R.drawable.img_wallpaper_nebula
            else -> null
        }

        if (drawableRes != null) {
            val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
            AsyncImage(
                model = drawableRes,
                contentDescription = "Desktop wallpaper: ${wallpaperId.label}",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Soft readability scrim so glass cards and white text always pop on TV
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x5508101F),
                                Color(0x4009101F),
                                Color(0x88060C18),
                            )
                        )
                    )
            )
        } else {
            ProceduralWallpaper(wallpaperId = wallpaperId)
        }
    }
}

@Composable
private fun ProceduralWallpaper(wallpaperId: WallpaperId) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (wallpaperId) {
            WallpaperId.MIDNIGHT_OCEAN -> {
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF0A1224), Color(0xFF101A30), Color(0xFF09101C)),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0x662A68AD), Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.14f),
                        radius = w * 0.45f,
                    ),
                    radius = w * 0.45f,
                    center = Offset(w * 0.16f, h * 0.14f),
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0x44188477), Color.Transparent),
                        center = Offset(w * 0.86f, h * 0.82f),
                        radius = w * 0.46f,
                    ),
                    radius = w * 0.46f,
                    center = Offset(w * 0.86f, h * 0.82f),
                )
            }
            WallpaperId.EMERALD_HORIZON -> {
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF050F16), Color(0xFF08222B), Color(0xFF09131F))
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0x5536C7AD), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.78f),
                        radius = w * 0.55f,
                    ),
                    radius = w * 0.55f,
                    center = Offset(w * 0.5f, h * 0.78f),
                )
            }
            WallpaperId.SLATE_MINIMAL -> {
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF0E1525), Color(0xFF151F33), Color(0xFF0B111E)),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                )
                val step = (w / 24f).coerceAtLeast(36f)
                var x = 0f
                while (x < w) {
                    drawLine(Color(0x0FA3BEE6), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < h) {
                    drawLine(Color(0x0FA3BEE6), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    y += step
                }
            }
            else -> {
                // DEEP_CARBON
                drawRect(Color(0xFF05070D))
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0x2879AAFF), Color.Transparent),
                        center = Offset(w * 0.75f, h * 0.25f),
                        radius = w * 0.42f,
                    ),
                    radius = w * 0.42f,
                    center = Offset(w * 0.75f, h * 0.25f),
                )
            }
        }
    }
}
