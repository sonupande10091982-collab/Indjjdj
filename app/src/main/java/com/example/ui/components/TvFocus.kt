package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.OutlineSubtle

/**
 * TV-remote friendly interactive modifier:
 * - Minimum 48.dp touch/focus target
 * - Smooth spring scale on D-pad focus
 * - High-contrast teal focus ring (#61DEC6)
 * - Activates on Click, Enter, or DPAD_CENTER
 */
fun Modifier.tvFocusable(
    shape: Shape = RoundedCornerShape(14.dp),
    borderWidth: Dp = 2.5.dp,
    unfocusedBorderColor: Color = OutlineSubtle,
    focusedBorderColor: Color = FocusTeal,
    scaleOnFocus: Float = 1.03f,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) scaleOnFocus else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tv_focus_scale",
    )

    this
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .scale(scale)
        .clip(shape)
        .border(
            width = if (isFocused && enabled) borderWidth else 1.dp,
            color = if (isFocused && enabled) focusedBorderColor else unfocusedBorderColor,
            shape = shape,
        )
        .focusable(enabled = enabled, interactionSource = interactionSource)
        .onKeyEvent { event ->
            if (enabled && event.type == KeyEventType.KeyUp &&
                (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
            ) {
                onClick()
                true
            } else {
                false
            }
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = ripple(color = FocusTeal.copy(alpha = 0.25f)),
            onClick = onClick,
        )
}

@Composable
fun rememberFocusHighlight(
    focused: Boolean,
    defaultColor: Color = OutlineSubtle,
    focusColor: Color = FocusTeal,
): Color = if (focused) focusColor else defaultColor
