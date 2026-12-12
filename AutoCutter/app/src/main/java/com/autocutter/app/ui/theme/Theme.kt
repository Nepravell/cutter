package com.autocutter.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Палитра: Apple iOS Dark + легкий акцент Material Design 3
val ObsidianBg = Color(0xFF07080B)
val SurfaceGlass = Color(0xCC161821)
val SurfaceGlassElevated = Color(0xE6202330)
val AppleBlue = Color(0xFF0A84FF)
val AppleMint = Color(0xFF30D158)
val AppleIndigo = Color(0xFF5E5CE6)
val GlassStrokeLight = Color(0x38FFFFFF)
val GlassStrokeDim = Color(0x18FFFFFF)
val TextPrimary = Color(0xFFF5F6FA)
val TextSecondary = Color(0xFF989EB0)

private val DarkScheme = darkColorScheme(
    primary = AppleBlue,
    onPrimary = Color.White,
    secondary = AppleIndigo,
    tertiary = AppleMint,
    background = ObsidianBg,
    surface = SurfaceGlass,
    surfaceVariant = SurfaceGlassElevated,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = GlassStrokeLight
)

val AppleM3Shapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

val AppleM3Typography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.5).sp,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        letterSpacing = (-0.3).sp,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = TextSecondary
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp
    )
)

@Composable
fun AutoCutterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        shapes = AppleM3Shapes,
        typography = AppleM3Typography,
        content = content
    )
}
