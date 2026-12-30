package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateBorder

/**
 * Provides crisp Android TV D-pad focus highlight, spring scale elevation, and remote select handling
 * while remaining equally responsive to touch and mouse interaction.
 */
fun Modifier.tvFocusScale(
    isFocused: Boolean,
    focusedScale: Float = 1.03f,
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "tv_focus_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun TvSelectableSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    focusedScale: Float = 1.025f,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface,
    unfocusedBorderColor: androidx.compose.ui.graphics.Color = SlateBorder,
    borderWidth: Dp = 1.dp,
    focusedBorderWidth: Dp = 2.5.dp,
    testTag: String? = null,
    content: @Composable (isFocused: Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) SecurityBlueBright else unfocusedBorderColor,
        label = "tv_focus_border",
    )

    Surface(
        modifier = modifier
            .then(if (testTag != null) Modifier.semantics { this.testTag = testTag } else Modifier)
            .tvFocusScale(isFocused = isFocused, focusedScale = focusedScale)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        shape = shape,
        color = containerColor,
        border = BorderStroke(
            width = if (isFocused) focusedBorderWidth else borderWidth,
            color = borderColor,
        ),
        tonalElevation = if (isFocused) 8.dp else 1.dp,
        shadowElevation = if (isFocused) 12.dp else 2.dp,
    ) {
        content(isFocused)
    }
}
