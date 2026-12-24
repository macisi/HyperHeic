package io.github.macisi.hyperheic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.ui.HyperToastData
import io.github.macisi.hyperheic.ui.ToastTone
import io.github.macisi.hyperheic.ui.theme.HyperBlue
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperRedError
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * HyperOS 4 Super-Island-style floating Liquid Glass Toast.
 */
@Composable
fun HyperGlassToast(
    toast: HyperToastData?,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var displayToast by remember { mutableStateOf(toast) }
    if (toast != null) {
        displayToast = toast
    }

    LaunchedEffect(toast?.id) {
        val current = toast ?: return@LaunchedEffect
        delay(current.durationMs)
        onDismiss()
    }

    var dragOffset by remember { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = toast != null,
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp, start = 20.dp, end = 20.dp),
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
            initialOffsetY = { -it - 40 }
        ) + fadeIn(tween(180)) + scaleIn(
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
            initialScale = 0.90f
        ),
        exit = slideOutVertically(
            animationSpec = tween(200),
            targetOffsetY = { -it - 40 }
        ) + fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.92f)
    ) {
        val item = displayToast ?: return@AnimatedVisibility
        val accent = when (item.tone) {
            ToastTone.SUCCESS -> HyperGreenSavings
            ToastTone.INFO -> HyperBlue
            ToastTone.ERROR -> HyperRedError
        }
        val symbol = when (item.tone) {
            ToastTone.SUCCESS -> MiuixIcons.Symbol.Ok
            ToastTone.INFO -> MiuixIcons.Symbol.Info
            ToastTone.ERROR -> MiuixIcons.Symbol.Error1
        }

        GlassFloatingToolbar(
            backdrop = backdrop,
            cornerRadius = 28.dp,
            outSidePadding = PaddingValues(0.dp),
            shadow = GlassShadows.Float,
            modifier = Modifier
                .widthIn(min = 180.dp, max = 360.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .pointerInput(item.id) {
                    detectVerticalDragGestures(
                        onDragStart = { dragOffset = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragOffset += dragAmount
                            if (dragOffset < -24f) {
                                onDismiss()
                            }
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Symbol(
                        symbol = symbol,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.padding(end = 6.dp)) {
                    Text(
                        text = item.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!item.subtitle.isNullOrBlank()) {
                        Text(
                            text = item.subtitle,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
