package com.example.simple.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val IndustrialLightColorScheme = lightColorScheme(
    primary = Color(0xFF0277BD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEFB),
    onPrimaryContainer = Color(0xFF0F2A3D),
    secondary = Color(0xFF01579B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFE9F7),
    onSecondaryContainer = Color(0xFF0F2A3D),
    tertiary = Color(0xFFFFB74D),
    onTertiary = Color(0xFF0F2A3D),
    tertiaryContainer = Color(0xFFFFE8C2),
    onTertiaryContainer = Color(0xFF0F2A3D),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFEAF6FD),
    onBackground = Color(0xFF0F2A3D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F2A3D),
    surfaceVariant = Color(0xFFE3F1FA),
    onSurfaceVariant = Color(0xFF0F2A3D),
    outline = Color(0xFF5B8FB0),
    outlineVariant = Color(0xFFBBDDEF),
    scrim = Color(0xFF000000)
)

private val IndustrialDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA8C8F0),
    onPrimary = Color(0xFF00315F),
    primaryContainer = Color(0xFF0B477A),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFFB9C7D6),
    onSecondary = Color(0xFF243343),
    secondaryContainer = Color(0xFF3A4A5C),
    onSecondaryContainer = Color(0xFFDCE5EF),
    tertiary = Color(0xFFA8DDBE),
    onTertiary = Color(0xFF093A25),
    tertiaryContainer = Color(0xFF1C5638),
    onTertiaryContainer = Color(0xFFD5F2E1),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE1E3E6),
    surface = Color(0xFF171B20),
    onSurface = Color(0xFFE1E3E6),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC4C7CE),
    outline = Color(0xFF8E9199),
    outlineVariant = Color(0xFF43474E)
)

private val IndustrialTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    )
)

private val IndustrialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun IndustrialAppTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) {
            IndustrialDarkColorScheme
        } else {
            IndustrialLightColorScheme
        },
        typography = IndustrialTypography,
        shapes = IndustrialShapes,
        content = content
    )
}
