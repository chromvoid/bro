package assistant.mobile.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import assistant.mobile.core.ThemePreference
import assistant.mobile.core.effectiveFontScale

@OptIn(ExperimentalTextApi::class)
private val InterFontFamily = FontFamily(
    Font(
        R.font.inter_variable,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.inter_variable,
        FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.inter_variable,
        FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.inter_variable,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

@Composable
fun NativeTheme(
    mode: ThemePreference,
    onThemeApplied: (dark: Boolean, colors: ColorScheme) -> Unit = { _, _ -> },
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemePreference.System -> isSystemInDarkTheme()
        ThemePreference.Light -> false
        ThemePreference.Dark -> true
    }
    val scheme = remember(dark) { nativeColorScheme(dark) }
    val density = LocalDensity.current.density
    // Read the platform configuration, never an already adapted LocalDensity.fontScale.
    val systemFontScale = LocalConfiguration.current.fontScale
    val typography = remember(systemFontScale) {
        scaledTypography(InterFontFamily, effectiveFontScale(systemFontScale))
    }
    // NodeCoordinator and text measurement copy density/fontScale scalars, discarding custom
    // conversion overrides. A neutral fontScale also survives that copy without nonlinear
    // Android SP scaling. All font growth is already present once in the theme's typography.
    val fontDensity = remember(density) { Density(density, fontScale = 1f) }
    SideEffect { onThemeApplied(dark, scheme) }
    CompositionLocalProvider(LocalDensity provides fontDensity) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
