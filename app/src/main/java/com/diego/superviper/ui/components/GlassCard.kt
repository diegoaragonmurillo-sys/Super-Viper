package com.diego.superviper.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan

/**
 * Tarjeta semitransparente estilo cristal con borde neón degradado y resplandor cian.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    glowColor: Color = NeonCyan,
    secondaryGlowColor: Color = ElectricViolet,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            glowColor.copy(alpha = 0.65f),
            secondaryGlowColor.copy(alpha = 0.40f),
            glowColor.copy(alpha = 0.25f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                // Halo exterior suave compatible desde API 26
                val radiusPx = cornerRadius.toPx()
                drawRoundRect(
                    color = glowColor.copy(alpha = 0.14f),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 6.dp.toPx())
                )
            }
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        surfaceColor.copy(alpha = 0.84f),
                        surfaceColor.copy(alpha = 0.68f)
                    )
                )
            )
            .border(BorderStroke(1.dp, borderBrush), shape)
            .padding(contentPadding)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}
