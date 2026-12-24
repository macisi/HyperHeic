package io.github.macisi.hyperheic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.core.QualityMetrics
import io.github.macisi.hyperheic.core.QualityMetricsCalculator
import io.github.macisi.hyperheic.core.QualityTier
import io.github.macisi.hyperheic.model.EncoderMode
import io.github.macisi.hyperheic.model.HdrStatus
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.ui.theme.ApplyHyperDialogWindowBlur
import io.github.macisi.hyperheic.ui.theme.HyperBlue
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import io.github.macisi.hyperheic.ui.theme.rememberCrossWindowBlurEnabled
import io.github.macisi.hyperheic.ui.theme.resolveHyperModalColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.VerticalSplit
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

private enum class CompareMode {
    CURTAIN,
    HOLD_ORIGINAL
}

@Composable
fun PhotoCompareDialog(
    item: ItemConversionResult?,
    onDismiss: () -> Unit
) {
    val active = item ?: return
    val outUri = active.outputUri ?: return
    val context = LocalContext.current
    val view = LocalView.current

    var origBitmap by remember(active.outputUri) { mutableStateOf<Bitmap?>(null) }
    var outBitmap by remember(active.outputUri) { mutableStateOf<Bitmap?>(null) }
    var metrics by remember(active.outputUri) { mutableStateOf<QualityMetrics?>(null) }
    var isLoading by remember(active.outputUri) { mutableStateOf(true) }

    var compareMode by remember(active.outputUri) { mutableStateOf(CompareMode.CURTAIN) }
    var isHoldingOriginal by remember(active.outputUri) { mutableStateOf(false) }
    var splitFraction by remember(active.outputUri) { mutableFloatStateOf(0.5f) }
    var scale by remember(active.outputUri) { mutableFloatStateOf(1f) }
    var pan by remember(active.outputUri) { mutableStateOf(Offset.Zero) }
    var crossedCenter by remember(active.outputUri) { mutableStateOf(false) }

    LaunchedEffect(active.outputUri, active.source.uri) {
        isLoading = true
        val pair = withContext(Dispatchers.IO) {
            val orig = decodeScaledBitmap(context, active.source.uri, maxEdge = 2560, preferOriginal = true)
            val conv = decodeScaledBitmap(context, outUri, maxEdge = 2560, preferOriginal = false)
            orig to conv
        }
        origBitmap = pair.first
        outBitmap = pair.second
        isLoading = false

        val b1 = pair.first
        val b2 = pair.second
        if (b1 != null && b2 != null && !b1.isRecycled && !b2.isRecycled) {
            metrics = withContext(Dispatchers.Default) {
                QualityMetricsCalculator.computeFromBitmaps(b1, b2, maxAnalysisEdge = 512)
            }
        }
    }

    DisposableEffect(active.outputUri) {
        onDispose {
            origBitmap?.let { if (!it.isRecycled) it.recycle() }
            outBitmap?.let { if (!it.isRecycled) it.recycle() }
            origBitmap = null
            outBitmap = null
        }
    }

    val blurActive = rememberCrossWindowBlurEnabled()
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val modalBg = resolveHyperModalColor(
        baseColor = MiuixTheme.colorScheme.surfaceContainer,
        blurActive = blurActive,
        isDark = isDark
    )
    val behindBlur by animateDpAsState(26.dp, tween(180), label = "compareBlur")

    val formatShort = when {
        active.outputFormat == OutputFormat.AVIF_10BIT && active.highBitDepth10 -> "10-bit AVIF"
        active.outputFormat == OutputFormat.AVIF_10BIT -> "AVIF"
        else -> "HEIC"
    }

    WindowDialog(
        show = true,
        title = null,
        backgroundColor = modalBg,
        maxWidth = 420.dp,
        onDismissRequest = onDismiss
    ) {
        ApplyHyperDialogWindowBlur(blurBehindRadius = behindBlur)
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header: filename + mode toggle + zoom pills
            Text(
                text = active.outputDisplayName ?: active.source.displayName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactModePill(
                        symbol = MiuixIcons.Symbol.VerticalSplit,
                        text = stringResource(R.string.compare_mode_curtain),
                        selected = compareMode == CompareMode.CURTAIN,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            compareMode = CompareMode.CURTAIN
                            isHoldingOriginal = false
                        }
                    )
                    CompactModePill(
                        symbol = MiuixIcons.Symbol.Show,
                        text = stringResource(R.string.compare_mode_hold),
                        selected = compareMode == CompareMode.HOLD_ORIGINAL,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            compareMode = CompareMode.HOLD_ORIGINAL
                            isHoldingOriginal = false
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1f, 2f, 4f).forEach { target ->
                        val isActive = abs(scale - target) < 0.25f
                        Surface(
                            shape = CircleShape,
                            color = if (isActive) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    scale = target
                                    if (target <= 1.01f) pan = Offset.Zero
                                }
                        ) {
                            Text(
                                text = "${target.toInt()}×",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                color = if (isActive) Color.White else MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Synchronized A/B zoom viewport
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(HyperSquircleShape(18.dp))
                    .background(Color(0xFF0E1015)),
                contentAlignment = Alignment.Center
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
                val heightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

                val oBmp = origBitmap
                val cBmp = outBitmap

                when {
                    isLoading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            InfiniteProgressIndicator()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.compare_loading),
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                    oBmp == null || cBmp == null || oBmp.isRecycled || cBmp.isRecycled -> {
                        Text(
                            text = stringResource(R.string.compare_load_failed),
                            fontSize = 12.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, panChange, zoomChange, _ ->
                                        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                        val maxPanX = (widthPx * (nextScale - 1f)) / 2f
                                        val maxPanY = (heightPx * (nextScale - 1f)) / 2f
                                        scale = nextScale
                                        pan = if (nextScale <= 1.01f) {
                                            Offset.Zero
                                        } else {
                                            Offset(
                                                x = (pan.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                                y = (pan.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                            )
                                        }
                                    }
                                }
                                .pointerInput(compareMode) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            if (scale > 1.25f) {
                                                scale = 1f
                                                pan = Offset.Zero
                                            } else {
                                                scale = 2.5f
                                            }
                                        },
                                        onPress = {
                                            if (compareMode == CompareMode.HOLD_ORIGINAL) {
                                                isHoldingOriginal = true
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                tryAwaitRelease()
                                                isHoldingOriginal = false
                                            }
                                        }
                                    )
                                }
                        ) {
                            // Converted image underneath
                            Image(
                                bitmap = cBmp.asImageBitmap(),
                                contentDescription = formatShort,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = pan.x
                                        translationY = pan.y
                                    }
                            )

                            // Original image overlay (clipped curtain or full hold)
                            val showOrig = compareMode == CompareMode.CURTAIN || isHoldingOriginal
                            if (showOrig) {
                                val origModifier = if (compareMode == CompareMode.CURTAIN) {
                                    Modifier
                                        .fillMaxSize()
                                        .drawWithContent {
                                            clipRect(right = size.width * splitFraction) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                } else {
                                    Modifier.fillMaxSize()
                                }

                                Image(
                                    bitmap = oBmp.asImageBitmap(),
                                    contentDescription = "JPEG",
                                    contentScale = ContentScale.Fit,
                                    modifier = origModifier.graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = pan.x
                                        translationY = pan.y
                                    }
                                )
                            }

                            // Curtain vertical divider + draggable glass handle
                            if (compareMode == CompareMode.CURTAIN) {
                                val dividerX = (widthPx * splitFraction).roundToInt()
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(dividerX - 1, 0) }
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(Color.White.copy(alpha = 0.92f))
                                )

                                val handleSizePx = with(LocalDensity.current) { 36.dp.toPx() }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .offset { IntOffset((dividerX - handleSizePx / 2f).roundToInt(), 0) }
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.56f))
                                        .pointerInput(widthPx) {
                                            detectHorizontalDragGestures { change, dragAmount ->
                                                change.consume()
                                                val next = (splitFraction + dragAmount / widthPx).coerceIn(0.08f, 0.92f)
                                                val nearCenter = abs(next - 0.5f) < 0.018f
                                                if (nearCenter && !crossedCenter) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    crossedCenter = true
                                                } else if (!nearCenter) {
                                                    crossedCenter = false
                                                }
                                                splitFraction = next
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Symbol(
                                        symbol = MiuixIcons.Symbol.VerticalSplit,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Floating corner labels
                            if (compareMode == CompareMode.CURTAIN) {
                                OverlayLabel(
                                    text = stringResource(R.string.compare_label_original, FormatUtils.formatSize(active.source.sizeBytes)),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                )
                                OverlayLabel(
                                    text = "$formatShort ${FormatUtils.formatSize(active.outputSizeBytes)}",
                                    accent = HyperGreenSavings,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                )
                            } else {
                                OverlayLabel(
                                    text = if (isHoldingOriginal) {
                                        stringResource(R.string.compare_label_original, FormatUtils.formatSize(active.source.sizeBytes))
                                    } else {
                                        "$formatShort ${FormatUtils.formatSize(active.outputSizeBytes)} (-${active.savedPercent}%)"
                                    },
                                    accent = if (isHoldingOriginal) Color.White else HyperGreenSavings,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Objective SSIM / PSNR Metrics Card
            Surface(
                shape = HyperSquircleShape(14.dp),
                color = MiuixTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    val m = metrics
                    if (m != null) {
                        val (tierRes, tierColor, tierSymbol) = when (m.tier) {
                            QualityTier.NEAR_LOSSLESS -> Triple(R.string.quality_tier_near_lossless, HyperGreenSavings, MiuixIcons.Symbol.Starred)
                            QualityTier.HIGH_FIDELITY -> Triple(R.string.quality_tier_high, HyperBlue, MiuixIcons.Symbol.Ok)
                            QualityTier.BALANCED -> Triple(R.string.quality_tier_balanced, MiuixTheme.colorScheme.onSurfaceVariantSummary, MiuixIcons.Symbol.Info)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Symbol(
                                    symbol = tierSymbol,
                                    contentDescription = null,
                                    tint = tierColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.compare_quality_headline, stringResource(tierRes)),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tierColor
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = HyperGreenSavings.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "-${active.savedPercent}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = HyperGreenSavings,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "SSIM ${FormatUtils.formatSsim(m.ssim)} · PSNR ${FormatUtils.formatPsnr(m.psnrDb)} · " +
                                "${FormatUtils.formatSize(active.source.sizeBytes)} → ${FormatUtils.formatSize(active.outputSizeBytes)}",
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.compare_computing_metrics),
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${active.source.width}×${active.source.height} → ${active.outputWidth}×${active.outputHeight} · " +
                                "${FormatUtils.formatSize(active.source.sizeBytes)} → ${FormatUtils.formatSize(active.outputSizeBytes)} (-${active.savedPercent}%)",
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetricTag(
                            text = formatShort,
                            bg = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                            fg = MiuixTheme.colorScheme.primary
                        )
                        if (active.encoderMode == EncoderMode.SOFTWARE_HQ) {
                            MetricTag(
                                text = stringResource(R.string.badge_sw_hq),
                                bg = MiuixTheme.colorScheme.surfaceContainer,
                                fg = MiuixTheme.colorScheme.onSurface
                            )
                        }
                        if (active.colorProfilePreserved) {
                            MetricTag(
                                text = stringResource(R.string.badge_p3_ok),
                                bg = HyperGreenSavings.copy(alpha = 0.12f),
                                fg = HyperGreenSavings
                            )
                        }
                        if (active.hdrStatus == HdrStatus.PRESERVED_ISO_21496) {
                            MetricTag(
                                text = stringResource(R.string.badge_hdr_ok),
                                bg = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                                fg = MiuixTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onDismiss,
                cornerRadius = 24.dp,
                minHeight = 46.dp,
                colors = ButtonDefaults.buttonColors(
                    color = MiuixTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MiuixTheme.colorScheme.onSurface
                ),
                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_close),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun CompactModePill(
    symbol: VariableSymbol,
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) {
            MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MiuixTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Symbol(
                symbol = symbol,
                contentDescription = null,
                tint = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OverlayLabel(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = Color.White
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.56f),
        modifier = modifier
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun MetricTag(text: String, bg: Color, fg: Color) {
    Surface(
        shape = HyperSquircleShape(6.dp),
        color = bg
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun decodeScaledBitmap(
    context: Context,
    uri: Uri,
    maxEdge: Int,
    preferOriginal: Boolean
): Bitmap? {
    val targetUri = if (preferOriginal) {
        try {
            MediaStore.setRequireOriginal(uri)
        } catch (_: Throwable) {
            uri
        }
    } else {
        uri
    }
    return runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, targetUri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val srcW = info.size.width.coerceAtLeast(1)
            val srcH = info.size.height.coerceAtLeast(1)
            val longEdge = max(srcW, srcH)
            if (longEdge > maxEdge) {
                val ratio = maxEdge.toDouble() / longEdge
                decoder.setTargetSize(
                    (srcW * ratio).roundToInt().coerceAtLeast(2),
                    (srcH * ratio).roundToInt().coerceAtLeast(2)
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
        }
    }.getOrNull()
}
