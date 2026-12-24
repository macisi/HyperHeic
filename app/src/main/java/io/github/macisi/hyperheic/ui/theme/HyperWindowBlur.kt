package io.github.macisi.hyperheic.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.function.Consumer
import kotlin.math.roundToInt

/**
 * Observes system cross-window hardware blur capability (Android 12+ / HyperOS 4).
 */
@Composable
fun rememberCrossWindowBlurEnabled(): Boolean {
    val context = LocalContext.current
    val windowManager = remember(context) {
        runCatching { context.getSystemService(WindowManager::class.java) }.getOrNull()
    }
    var enabled by remember(windowManager) {
        mutableStateOf(
            windowManager?.let { wm -> runCatching { wm.isCrossWindowBlurEnabled }.getOrDefault(false) }
                ?: false
        )
    }
    DisposableEffect(windowManager, context) {
        if (windowManager == null) return@DisposableEffect onDispose { }
        val listener = Consumer<Boolean> { state -> enabled = state }
        val registered = runCatching {
            windowManager.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
            true
        }.getOrDefault(false)
        if (registered) {
            enabled = runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(enabled)
        }
        onDispose {
            if (registered) {
                try {
                    windowManager.removeCrossWindowBlurEnabledListener(listener)
                } catch (_: Throwable) {
                }
            }
        }
    }
    return enabled
}

fun resolveHyperModalColor(
    baseColor: Color,
    blurActive: Boolean,
    isDark: Boolean,
    lightAlpha: Float = 0.86f,
    darkAlpha: Float = 0.78f
): Color {
    if (!blurActive) return baseColor
    val alpha = (if (isDark) darkAlpha else lightAlpha).coerceIn(0f, 1f)
    return baseColor.copy(alpha = alpha)
}

/**
 * Applies SurfaceFlinger FLAG_BLUR_BEHIND directly to an enclosing Dialog / BottomSheet window.
 */
@Composable
fun ApplyHyperDialogWindowBlur(blurBehindRadius: Dp = 26.dp) {
    val blurEnabled = rememberCrossWindowBlurEnabled()
    val density = LocalDensity.current
    val radiusPx = remember(blurEnabled, blurBehindRadius, density) {
        if (blurEnabled) with(density) { blurBehindRadius.toPx().roundToInt() }.coerceAtLeast(0) else 0
    }
    val view = LocalView.current
    val hostWindow = LocalContext.current.findHostActivity()?.window

    LaunchedEffect(view, hostWindow, radiusPx) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        applyBlurToWindow(dialogWindow, radiusPx, hostWindow)
    }
}

private fun applyBlurToWindow(window: Window, behindRadiusPx: Int, hostWindow: Window?) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))

    val lp = window.attributes
    var changed = false
    val wantBehind = behindRadiusPx > 0
    val hasBehind = (lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0
    if (wantBehind != hasBehind) {
        lp.flags = if (wantBehind) {
            lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        } else {
            lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
        }
        changed = true
    }
    if (lp.blurBehindRadius != behindRadiusPx) {
        lp.blurBehindRadius = behindRadiusPx
        changed = true
    }
    if (changed) {
        window.attributes = lp
    }
    if (hostWindow != null) {
        val source = WindowInsetsControllerCompat(hostWindow, hostWindow.decorView)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = source.isAppearanceLightStatusBars
            isAppearanceLightNavigationBars = source.isAppearanceLightNavigationBars
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
