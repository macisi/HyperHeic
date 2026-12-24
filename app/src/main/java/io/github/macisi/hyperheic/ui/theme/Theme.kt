package io.github.macisi.hyperheic.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

val HyperBlue = Color(0xFF3482FF)
val HyperAmber8K = Color(0xFFE68A00)
val HyperGreenSavings = Color(0xFF16A34A)
val HyperRedError = Color(0xFFE94634)

private val HyperOsLightColors = lightColorScheme(
    primary = HyperBlue,
    onPrimary = Color.White,
    primaryVariant = HyperBlue,
    tertiaryContainer = Color(0xFFEAF2FF),
    onTertiaryContainer = HyperBlue,
    background = Color(0xFFF7F7F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFF7F7F7),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFECECEE),
    onSurfaceSecondary = Color(0xCC000000),
    onSurfaceVariantSummary = Color(0xFF757575),
    surfaceContainer = Color(0xFFFFFFFF),
    onSurfaceContainer = Color(0xFF000000),
    onSurfaceContainerVariant = Color(0xFF757575),
    surfaceContainerHigh = Color(0xFFEFEFF4),
    onSurfaceContainerHigh = Color(0xFF000000),
    surfaceContainerHighest = Color(0xFFE5E5EA),
    onSurfaceContainerHighest = Color(0xFF000000),
    outline = Color(0xFFD9D9DE),
    dividerLine = Color(0xFFE6E6EA),
)

private val HyperOsDarkColors = darkColorScheme(
    primary = HyperBlue,
    onPrimary = Color.White,
    primaryVariant = Color(0xFF1D63D8),
    tertiaryContainer = Color(0xFF172842),
    onTertiaryContainer = Color(0xFF6BA6FF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceSecondary = Color(0xCCF2F2F2),
    onSurfaceVariantSummary = Color(0xFF8E8E93),
    surfaceContainer = Color(0xFF1C1C1E),
    onSurfaceContainer = Color(0xFFF2F2F2),
    onSurfaceContainerVariant = Color(0xFF8E8E93),
    surfaceContainerHigh = Color(0xFF242426),
    onSurfaceContainerHigh = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFF2C2C2E),
    onSurfaceContainerHighest = Color(0xFFF2F2F2),
    outline = Color(0xFF3A3A3C),
    dividerLine = Color(0xFF2C2C2E),
)

@Composable
fun HyperHeicTheme(
    content: @Composable () -> Unit
) {
    val controller = remember {
        ThemeController(
            colorSchemeMode = ColorSchemeMode.System,
            lightColors = HyperOsLightColors,
            darkColors = HyperOsDarkColors
        )
    }
    MiuixTheme(controller = controller) {
        content()
    }
}
