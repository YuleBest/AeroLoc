package io.github.aeroloc.xposed.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard as MiuixGlassCard
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix surface canvas shared by every AeroLoc page.
 */
@Composable
fun AtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.background(MiuixTheme.colorScheme.surface)) {
        content()
    }
}

/**
 * ColorOS 17 Ceramic / Obsidian Precision Instrument Card.
 * Uses crisp hairline rims and solid elevated surfaces with generous whitespace.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    glass: Boolean = false,
    cornerRadius: Dp = 16.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (glass) {
        MiuixGlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = PaddingValues(contentPadding),
            content = content,
        )
        return
    }
    val containerColor = if (elevated) {
        MiuixTheme.colorScheme.surfaceContainerHigh
    } else {
        MiuixTheme.colorScheme.surfaceContainer
    }
    Card(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(contentPadding),
        colors = CardDefaults.defaultColors(color = containerColor),
        content = content,
    )
}

/**
 * Semantic status indicator reserved strictly for live operational state.
 */
@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalAeroLocDark.current
    val bg = dotColor.copy(alpha = if (isDark) 0.16f else 0.10f)
    val border = dotColor.copy(alpha = if (isDark) 0.34f else 0.24f)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
        contentColor = dotColor,
        border = BorderStroke(0.75.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MiuixTheme.textStyles.footnote2,
                color = dotColor,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
