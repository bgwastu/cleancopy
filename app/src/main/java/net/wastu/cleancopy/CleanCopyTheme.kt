package net.wastu.cleancopy

import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CleanCopyTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) darkColorScheme() else expressiveLightColorScheme()
    val typography = remember { expressiveTypography() }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        typography = typography,
        content = content
    )
}
