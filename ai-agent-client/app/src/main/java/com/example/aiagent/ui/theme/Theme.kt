package com.example.aiagent.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/*
 * 配色只保留三层中性 + 一个强调色：
 * background（纸底）/ surface（卡片）/ surfaceVariant（柔和填充）/ outline（发丝线）/ primary（墨黑）。
 * 组件里不要随手 new Color(...)，统一从 MaterialTheme.colorScheme 取，保证明暗两套一致。
 */
private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = AccentSoft,
    onPrimaryContainer = Color(0xFF3B1B10),
    secondary = InkMuted,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = SurfaceSoft,
    onSecondaryContainer = Ink,
    tertiary = Accent,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AccentSoft,
    onTertiaryContainer = Color(0xFF3B1B10),
    background = Paper,
    onBackground = Ink,
    surface = SurfaceElevated,
    onSurface = Ink,
    surfaceVariant = SurfaceSoft,
    onSurfaceVariant = InkMuted,
    outline = Hairline,
    outlineVariant = Hairline,
    error = Danger,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color(0x99000000),
)

private val DarkColors = darkColorScheme(
    primary = NightInk,
    onPrimary = Color(0xFF171613),
    primaryContainer = NightAccentSoft,
    onPrimaryContainer = Color(0xFFF7E8E1),
    secondary = NightInkMuted,
    onSecondary = Color(0xFF171613),
    secondaryContainer = NightSoft,
    onSecondaryContainer = NightInk,
    tertiary = NightAccent,
    onTertiary = Color(0xFF2B1208),
    tertiaryContainer = NightAccentSoft,
    onTertiaryContainer = Color(0xFFF7E8E1),
    background = Night,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSoft,
    onSurfaceVariant = NightInkMuted,
    outline = NightHairline,
    outlineVariant = NightHairline,
    error = NightDanger,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xCC000000),
)

/*
 * 圆角：卡片 20、输入条 26、气泡 18、胶囊全圆。
 * 统一收在 Shapes 里，避免每个页面各写一套 dp。
 */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AiAgentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // 状态栏/导航栏图标跟随明暗；不给状态栏上底色，让纸底延伸到顶部
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
