package net.wastu.cleancopy

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Android exposes its Material 3 Expressive type roles as named fonts, which are Google Sans Flex on
 * Pixel. Devices without them keep the Material default.
 */
private fun TextStyle.role(name: String, weight: FontWeight): TextStyle {
    val family = "variable-$name"
    if (Typeface.create(family, Typeface.NORMAL) == Typeface.DEFAULT) return copy(fontWeight = weight)
    return copy(fontFamily = FontFamily(Font(DeviceFontFamilyName(family), weight)), fontWeight = weight, letterSpacing = 0.sp)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun expressiveTypography(): Typography = with(Typography()) {
    val regular = FontWeight.Normal
    val medium = FontWeight.Medium
    val semiBold = FontWeight.SemiBold
    copy(
        displayLarge = displayLarge.role("display-large", regular),
        displayMedium = displayMedium.role("display-medium", regular),
        displaySmall = displaySmall.role("display-small", regular),
        headlineLarge = headlineLarge.role("headline-large", regular),
        headlineMedium = headlineMedium.role("headline-medium", regular),
        headlineSmall = headlineSmall.role("headline-small", regular),
        titleLarge = titleLarge.role("title-large", regular),
        titleMedium = titleMedium.role("title-medium", medium),
        titleSmall = titleSmall.role("title-small", medium),
        bodyLarge = bodyLarge.role("body-large", regular),
        bodyMedium = bodyMedium.role("body-medium", regular),
        bodySmall = bodySmall.role("body-small", regular),
        labelLarge = labelLarge.role("label-large", medium),
        labelMedium = labelMedium.role("label-medium", medium),
        labelSmall = labelSmall.role("label-small", medium),
        displayLargeEmphasized = displayLargeEmphasized.role("display-large-emphasized", medium),
        displayMediumEmphasized = displayMediumEmphasized.role("display-medium-emphasized", medium),
        displaySmallEmphasized = displaySmallEmphasized.role("display-small-emphasized", medium),
        headlineLargeEmphasized = headlineLargeEmphasized.role("headline-large-emphasized", medium),
        headlineMediumEmphasized = headlineMediumEmphasized.role("headline-medium-emphasized", medium),
        headlineSmallEmphasized = headlineSmallEmphasized.role("headline-small-emphasized", medium),
        titleLargeEmphasized = titleLargeEmphasized.role("title-large-emphasized", medium),
        titleMediumEmphasized = titleMediumEmphasized.role("title-medium-emphasized", semiBold),
        titleSmallEmphasized = titleSmallEmphasized.role("title-small-emphasized", semiBold),
        bodyLargeEmphasized = bodyLargeEmphasized.role("body-large-emphasized", medium),
        bodyMediumEmphasized = bodyMediumEmphasized.role("body-medium-emphasized", medium),
        bodySmallEmphasized = bodySmallEmphasized.role("body-small-emphasized", medium),
        labelLargeEmphasized = labelLargeEmphasized.role("label-large-emphasized", semiBold),
        labelMediumEmphasized = labelMediumEmphasized.role("label-medium-emphasized", semiBold),
        labelSmallEmphasized = labelSmallEmphasized.role("label-small-emphasized", semiBold)
    )
}

/** Black on white, white on black. Fixed, so the wallpaper has no say; only errors keep a colour. */
private val LightColors = lightColorScheme(
    primary = Color.Black, onPrimary = Color.White,
    primaryContainer = Color(0xFFEBEBEB), onPrimaryContainer = Color.Black,
    secondary = Color.Black, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E4E4), onSecondaryContainer = Color.Black,
    tertiary = Color.Black, onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9D9D9), onTertiaryContainer = Color.Black,
    background = Color.White, onBackground = Color(0xFF111111),
    surface = Color.White, onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFEAEAEA), onSurfaceVariant = Color(0xFF5C5C5C),
    surfaceTint = Color.Black,
    surfaceBright = Color.White, surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFA), surfaceContainer = Color(0xFFF3F3F3),
    surfaceContainerHigh = Color(0xFFEDEDED), surfaceContainerHighest = Color(0xFFE6E6E6),
    outline = Color(0xFF757575), outlineVariant = Color(0xFFCCCCCC),
    inverseSurface = Color(0xFF1C1C1C), inverseOnSurface = Color(0xFFF4F4F4), inversePrimary = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color.White, onPrimary = Color.Black,
    primaryContainer = Color(0xFF222222), onPrimaryContainer = Color.White,
    secondary = Color.White, onSecondary = Color.Black,
    secondaryContainer = Color(0xFF2A2A2A), onSecondaryContainer = Color.White,
    tertiary = Color.White, onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF383838), onTertiaryContainer = Color.White,
    background = Color.Black, onBackground = Color(0xFFEDEDED),
    surface = Color.Black, onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF333333), onSurfaceVariant = Color(0xFFABABAB),
    surfaceTint = Color.White,
    surfaceBright = Color(0xFF1A1A1A), surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080808), surfaceContainer = Color(0xFF0B0B0B),
    surfaceContainerHigh = Color(0xFF202020), surfaceContainerHighest = Color(0xFF2A2A2A),
    outline = Color(0xFF8A8A8A), outlineVariant = Color(0xFF3A3A3A),
    inverseSurface = Color(0xFFEDEDED), inverseOnSurface = Color(0xFF111111), inversePrimary = Color.Black
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CleanCopyTheme(content: @Composable () -> Unit) {
    val typography = remember { expressiveTypography() }
    MaterialExpressiveTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        motionScheme = MotionScheme.expressive(),
        typography = typography,
        content = content
    )
}
