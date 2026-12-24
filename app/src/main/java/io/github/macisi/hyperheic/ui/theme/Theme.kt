package io.github.macisi.hyperheic.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

val HyperBlue = Color(0xFF0D84FF)
val HyperAmber8K = Color(0xFFE68A00)
val HyperGreenSavings = Color(0xFF16A34A)
val HyperRedError = Color(0xFFDC2626)

@Composable
fun HyperHeicTheme(
    content: @Composable () -> Unit
) {
    val controller = remember {
        ThemeController(colorSchemeMode = ColorSchemeMode.MonetSystem)
    }
    MiuixTheme(controller = controller) {
        content()
    }
}
