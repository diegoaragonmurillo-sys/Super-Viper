package com.diego.superviper.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan
import com.diego.superviper.ui.theme.SurfaceDark
import com.diego.superviper.ui.theme.TextPrimary

/**
 * Botón futurista con degradado neón, animación de presión suave y estado de carga.
 */
@Composable
fun NeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isOutlined: Boolean = false,
    leadingIcon: ImageVector? = null,
    primaryColor: Color = NeonCyan,
    secondaryColor: Color = ElectricViolet
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "neon_button_scale"
    )

    val shape = remember { RoundedCornerShape(16.dp) }
    val isClickable = enabled && !isLoading
    val contentAlpha = if (enabled) 1f else 0.45f

    val backgroundBrush = remember(isOutlined, primaryColor, secondaryColor) {
        if (isOutlined) {
            Brush.horizontalGradient(
                colors = listOf(
                    SurfaceDark.copy(alpha = 0.7f),
                    SurfaceDark.copy(alpha = 0.7f)
                )
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(primaryColor, secondaryColor)
            )
        }
    }

    val borderBrush = remember(primaryColor, secondaryColor) {
        Brush.horizontalGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.9f),
                secondaryColor.copy(alpha = 0.9f)
            )
        )
    }

    val contentColor = if (isOutlined) primaryColor else DeepSpaceBackground

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .alpha(contentAlpha)
            .defaultMinSize(minHeight = 52.dp)
            .clip(shape)
            .background(backgroundBrush)
            .then(
                if (isOutlined) {
                    Modifier.border(BorderStroke(1.5.dp, borderBrush), shape)
                } else {
                    Modifier.border(
                        BorderStroke(1.dp, TextPrimary.copy(alpha = 0.25f)),
                        shape
                    )
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = isClickable,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = contentColor,
                    strokeWidth = 2.2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
            } else if (leadingIcon != null) {
                androidx.compose.material3.Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
