package assistant.mobile.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private fun baseTypography(family: FontFamily) = Typography().let { defaults ->
    Typography(
        displayLarge = defaults.displayLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        displayMedium = defaults.displayMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        displaySmall = defaults.displaySmall.copy(fontFamily = family, letterSpacing = 0.sp),
        headlineLarge = defaults.headlineLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        headlineSmall = defaults.headlineSmall.copy(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp,
            fontFeatureSettings = "tnum",
        ),
        titleLarge = defaults.titleLarge.copy(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = defaults.titleMedium.copy(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.sp,
        ),
        titleSmall = defaults.titleSmall.copy(fontFamily = family, letterSpacing = 0.sp),
        bodyLarge = defaults.bodyLarge.copy(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp,
        ),
        bodyMedium = defaults.bodyMedium.copy(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp,
        ),
        bodySmall = defaults.bodySmall.copy(
            fontFamily = family,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
        ),
        labelLarge = defaults.labelLarge.copy(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp,
        ),
        labelMedium = defaults.labelMedium.copy(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
        ),
        labelSmall = defaults.labelSmall.copy(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
        ),
    )
}

private fun TextUnit.scaledSp(scale: Float): TextUnit = if (isSp) this * scale else this

private fun TextStyle.scaled(scale: Float): TextStyle = copy(
    fontSize = fontSize.scaledSp(scale),
    lineHeight = lineHeight.scaledSp(scale),
    letterSpacing = letterSpacing.scaledSp(scale),
)

/** Scale a fresh baseline once; Material3's constructor also initializes emphasized roles. */
fun scaledTypography(family: FontFamily, scale: Float): Typography {
    val base = baseTypography(family)
    return Typography(
        displayLarge = base.displayLarge.scaled(scale),
        displayMedium = base.displayMedium.scaled(scale),
        displaySmall = base.displaySmall.scaled(scale),
        headlineLarge = base.headlineLarge.scaled(scale),
        headlineMedium = base.headlineMedium.scaled(scale),
        headlineSmall = base.headlineSmall.scaled(scale),
        titleLarge = base.titleLarge.scaled(scale),
        titleMedium = base.titleMedium.scaled(scale),
        titleSmall = base.titleSmall.scaled(scale),
        bodyLarge = base.bodyLarge.scaled(scale),
        bodyMedium = base.bodyMedium.scaled(scale),
        bodySmall = base.bodySmall.scaled(scale),
        labelLarge = base.labelLarge.scaled(scale),
        labelMedium = base.labelMedium.scaled(scale),
        labelSmall = base.labelSmall.scaled(scale),
    )
}

/** Tab bars share the background of the current scene. */
val ColorScheme.navigationBarContainer: Color get() = background

fun nativeColorScheme(dark: Boolean): ColorScheme {
    val colors = if (dark) GeneratedColors.dark else GeneratedColors.light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.getValue("primary"),
        onPrimary = colors.getValue("primary-foreground"),
        primaryContainer = colors.getValue("accent"),
        onPrimaryContainer = colors.getValue("accent-foreground"),
        inversePrimary = colors.getValue("primary-foreground"),
        secondary = colors.getValue("primary"),
        onSecondary = colors.getValue("primary-foreground"),
        secondaryContainer = colors.getValue("accent"),
        onSecondaryContainer = colors.getValue("accent-foreground"),
        // Tertiary means success here; M3 only defaults to it for TimePicker's AM/PM, absent in Russian 24-hour time.
        tertiary = colors.getValue("success"),
        onTertiary = colors.getValue("background"),
        tertiaryContainer = colors.getValue("success-surface"),
        onTertiaryContainer = colors.getValue("success"),
        background = colors.getValue("background"),
        onBackground = colors.getValue("foreground"),
        surface = colors.getValue("card"),
        onSurface = colors.getValue("card-foreground"),
        surfaceVariant = colors.getValue("muted"),
        onSurfaceVariant = colors.getValue("muted-foreground"),
        surfaceTint = colors.getValue("primary"),
        inverseSurface = colors.getValue("foreground"),
        inverseOnSurface = colors.getValue("background"),
        error = colors.getValue("destructive"),
        onError = colors.getValue("destructive-foreground"),
        errorContainer = colors.getValue("destructive-surface"),
        onErrorContainer = colors.getValue("destructive"),
        outline = colors.getValue("input"),
        outlineVariant = colors.getValue("border"),
        scrim = colors.getValue("overlay-strong-background"),
        surfaceBright = colors.getValue("card"),
        surfaceDim = colors.getValue("muted"),
        surfaceContainer = colors.getValue("popover"),
        surfaceContainerHigh = colors.getValue("popover"),
        surfaceContainerHighest = colors.getValue("card"),
        // Sheets use card: dark accent is 0.050 OKLab away, versus only 0.020 from popover, keeping selected chips visible.
        surfaceContainerLow = colors.getValue("card"),
        surfaceContainerLowest = colors.getValue("background"),
        primaryFixed = GeneratedColors.light.getValue("accent"),
        primaryFixedDim = GeneratedColors.light.getValue("accent"),
        onPrimaryFixed = GeneratedColors.light.getValue("accent-foreground"),
        onPrimaryFixedVariant = GeneratedColors.light.getValue("accent-foreground"),
        secondaryFixed = GeneratedColors.light.getValue("accent"),
        secondaryFixedDim = GeneratedColors.light.getValue("accent"),
        onSecondaryFixed = GeneratedColors.light.getValue("accent-foreground"),
        onSecondaryFixedVariant = GeneratedColors.light.getValue("accent-foreground"),
        tertiaryFixed = GeneratedColors.light.getValue("success-surface"),
        tertiaryFixedDim = GeneratedColors.light.getValue("success-surface"),
        onTertiaryFixed = GeneratedColors.light.getValue("success"),
        onTertiaryFixedVariant = GeneratedColors.light.getValue("success"),
    )
}
