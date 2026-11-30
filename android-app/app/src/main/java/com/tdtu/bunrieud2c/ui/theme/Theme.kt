package com.tdtu.bunrieud2c.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalIsDarkTheme = compositionLocalOf { false }

// ==================== Raw Literal Palettes (Safe for Material3 Schemes) ====================
private val LightCanvasColor = Color(0xFFF8F7F4)
private val LightCardColor = Color(0xFFFFFFFF)
private val LightBorderColor = Color(0xFFE7E5E4)
private val LightInkColor = Color(0xFF111827)
private val LightInkSecondaryColor = Color(0xFF4B5563)
private val LightMutedColor = Color(0xFF6B7280)
private val LightPrimaryDarkColor = Color(0xFF9A3412)
private val LightPrimarySoftColor = Color(0xFFFFF7ED)
private val LightHerbColor = Color(0xFF15803D)
private val LightHerbSoftColor = Color(0xFFDCFCE7)
private val LightBusyAmberColor = Color(0xFFB45309)
private val LightBusyBgColor = Color(0xFFFEF3C7)
private val LightAlertRedColor = Color(0xFFB91C1C)
private val LightAlertBgColor = Color(0xFFFEF2F2)

private val DarkBackgroundColor = Color(0xFF0B1120)
private val DarkCardColor = Color(0xFF162032)
private val DarkCardElevatedColor = Color(0xFF1E293B)
private val DarkBorderColor = Color(0xFF334155)
private val DarkInkColor = Color(0xFFF8FAFC)
private val DarkInkSecondaryColor = Color(0xFFCBD5E1)
private val DarkMutedColor = Color(0xFF94A3B8)
private val DarkPrimaryDarkColor = Color(0xFFFDBA74)
private val DarkPrimarySoftColor = Color(0xFF431407)
private val DarkEmeraldColor = Color(0xFF10B981)
private val DarkEmeraldSoftColor = Color(0xFF064E3B)
private val DarkAmberColor = Color(0xFFF59E0B)
private val DarkAmberSoftColor = Color(0xFF451A03)
private val DarkCrimsonColor = Color(0xFFEF4444)
private val DarkCrimsonSoftColor = Color(0xFF450A0A)

// Brand Primary giữ đồng nhất cam vỏ bánh mì trên cả Dark & Light
val BrandPrimary = Color(0xFFC2410C)

// ==================== Reactive Semantic Tokens ====================
val BrandCanvas: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkBackgroundColor else LightCanvasColor
val BrandSurface: Color
    @Composable get() = BrandCanvas
val BrandCard: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkCardColor else LightCardColor
val BrandBorder: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkBorderColor else LightBorderColor
val BrandInk: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkInkColor else LightInkColor
val BrandInkSecondary: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkInkSecondaryColor else LightInkSecondaryColor
val BrandMuted: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkMutedColor else LightMutedColor

val BrandPrimaryDark: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkPrimaryDarkColor else LightPrimaryDarkColor
val BrandPrimarySoft: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkPrimarySoftColor else LightPrimarySoftColor
val BrandHerb: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkEmeraldColor else LightHerbColor
val BrandHerbSoft: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkEmeraldSoftColor else LightHerbSoftColor

// KDS tokens cũng tự thích ứng khi Chủ quán chủ động chọn Giao diện Sáng trong Cài đặt
val KdsBackground: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkBackgroundColor else LightCanvasColor
val KdsCard: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkCardColor else LightCardColor
val KdsCardElevated: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkCardElevatedColor else Color(0xFFF3F1EC)
val KdsBorder: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkBorderColor else LightBorderColor
val KdsInk: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkInkColor else LightInkColor
val KdsMuted: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkMutedColor else LightMutedColor
val KdsEmerald: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkEmeraldColor else LightHerbColor
val KdsEmeraldSoft: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkEmeraldSoftColor else LightHerbSoftColor
val KdsAmber: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkAmberColor else LightBusyAmberColor
val KdsAmberSoft: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkAmberSoftColor else LightBusyBgColor
val KdsCrimson: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkCrimsonColor else LightAlertRedColor
val KdsCrimsonSoft: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkCrimsonSoftColor else LightAlertBgColor

// ==================== Semantic Status Tokens (WCAG AA >= 4.5:1) ====================
val StatusOpenGreen: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkEmeraldColor else LightHerbColor
val StatusOpenBg: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkEmeraldSoftColor else LightHerbSoftColor
val StatusBusyAmber: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkAmberColor else LightBusyAmberColor
val StatusBusyBg: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkAmberSoftColor else LightBusyBgColor
val StatusAlertRed: Color
    @Composable get() = if (LocalIsDarkTheme.current) Color(0xFFFCA5A5) else LightAlertRedColor
val StatusAlertBg: Color
    @Composable get() = if (LocalIsDarkTheme.current) DarkCrimsonSoftColor else LightAlertBgColor

private val FastCasualLightScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimarySoftColor,
    onPrimaryContainer = LightPrimaryDarkColor,
    secondary = LightHerbColor,
    onSecondary = Color.White,
    secondaryContainer = LightHerbSoftColor,
    onSecondaryContainer = LightHerbColor,
    background = LightCanvasColor,
    onBackground = LightInkColor,
    surface = LightCardColor,
    onSurface = LightInkColor,
    surfaceVariant = Color(0xFFF3F1EC),
    onSurfaceVariant = LightMutedColor,
    outline = LightBorderColor,
    error = LightAlertRedColor,
    onError = Color.White,
    errorContainer = LightAlertBgColor,
    onErrorContainer = LightAlertRedColor
)

private val KdsDarkScheme = darkColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7C2D12),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = DarkEmeraldColor,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = DarkEmeraldSoftColor,
    onSecondaryContainer = Color(0xFFA7F3D0),
    background = DarkBackgroundColor,
    onBackground = DarkInkColor,
    surface = DarkCardColor,
    onSurface = DarkInkColor,
    surfaceVariant = DarkCardElevatedColor,
    onSurfaceVariant = DarkMutedColor,
    outline = DarkBorderColor,
    error = DarkCrimsonColor,
    onError = Color.White,
    errorContainer = DarkCrimsonSoftColor,
    onErrorContainer = Color(0xFFFECACA)
)

private val MocTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun BunRieuD2CTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) KdsDarkScheme else FastCasualLightScheme,
            typography = MocTypography,
            content = content
        )
    }
}
