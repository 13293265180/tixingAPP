package com.personal.workbench.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * ghn-ui 星夜极光配色：深色底 + 蓝(#0A84FF)/粉(#FF5D8F) 强调，
 * surface 保持半透明，让光学背景与七波段色散玻璃透出。
 */
@Composable
fun WorkbenchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFA9C9FF),
            onPrimary = Color(0xFF0B1020),
            primaryContainer = Color(0x661E5BFF),
            onPrimaryContainer = Color.White,
            secondary = Glass.accentPink,
            onSecondary = Color.White,
            secondaryContainer = Color(0x55FF5D8F),
            onSecondaryContainer = Color.White,
            tertiary = Glass.accentViolet,
            surface = Color(0x0AFFFFFF),
            surfaceContainerLowest = Color(0x0AFFFFFF),
            surfaceContainerLow = Color(0x14FFFFFF),
            surfaceContainer = Color(0x1AFFFFFF),
            surfaceContainerHigh = Color(0x24FFFFFF),
            surfaceContainerHighest = Color(0x2EFFFFFF),
            surfaceVariant = Color(0x1CFFFFFF),
            onSurface = Color(0xFFF6F7FF),
            onSurfaceVariant = Color(0xC2FFFFFF),
            background = Color.Transparent,
            onBackground = Color(0xFFF6F7FF),
            outline = Color(0x66FFFFFF),
            outlineVariant = Color(0x33FFFFFF),
            error = Color(0xFFFF7285),
            onError = Color(0xFF201018),
            scrim = Color(0x99000000)
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
