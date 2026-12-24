package io.github.macisi.hyperheic.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.BatchConversionSummary
import io.github.macisi.hyperheic.model.EncoderMode
import io.github.macisi.hyperheic.model.HdrStatus
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.service.ConversionProgress
import io.github.macisi.hyperheic.ui.theme.ApplyHyperDialogWindowBlur
import io.github.macisi.hyperheic.ui.theme.HyperAmber8K
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperRedError
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import io.github.macisi.hyperheic.ui.theme.rememberCrossWindowBlurEnabled
import io.github.macisi.hyperheic.ui.theme.resolveHyperModalColor
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.MotionPhoto
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.icon.symbol.VerticalSplit
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun ConversionProgressDialog(
    progress: ConversionProgress?,
    onCancel: () -> Unit
) {
    val active = progress ?: return
    val fraction = if (active.totalCount > 0) {
        (active.currentIndex - 1).toFloat() / active.totalCount.toFloat()
    } else {
        0f
    }

    val blurActive = rememberCrossWindowBlurEnabled()
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val modalBg = resolveHyperModalColor(
        baseColor = MiuixTheme.colorScheme.surfaceContainer,
        blurActive = blurActive,
        isDark = isDark
    )
    val behindBlur by animateDpAsState(26.dp, tween(180), label = "progressBlur")

    WindowDialog(
        show = true,
        title = stringResource(R.string.progress_title, active.currentIndex, active.totalCount),
        backgroundColor = modalBg,
        maxWidth = 360.dp,
        onDismissRequest = { /* Keep open until completed or explicitly stopped */ }
    ) {
        ApplyHyperDialogWindowBlur(blurBehindRadius = behindBlur)
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = fraction.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = active.currentFileName,
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.progress_saved, FormatUtils.formatSize(active.liveSavedBytes)),
                fontSize = 12.sp,
                color = HyperGreenSavings,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.progress_background_hint),
                fontSize = 11.5.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(modifier = Modifier.height(18.dp))
            DialogCapsuleButton(
                text = stringResource(R.string.action_stop),
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(
                    color = MiuixTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MiuixTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun BatchSummaryDialog(
    summary: BatchConversionSummary?,
    originalHandling: OriginalHandling,
    onTrashOriginals: () -> Unit,
    onOpenGallery: () -> Unit,
    onCompareItem: (ItemConversionResult) -> Unit = {},
    onDismiss: () -> Unit
) {
    val active = summary ?: return
    val canTrash = active.succeededSourceUris.isNotEmpty()
    val hasSuccess = active.succeededCount > 0
    val trashIsPrimary = originalHandling == OriginalHandling.TRASH_AFTER_CONVERT

    val blurActive = rememberCrossWindowBlurEnabled()
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val modalBg = resolveHyperModalColor(
        baseColor = MiuixTheme.colorScheme.surfaceContainer,
        blurActive = blurActive,
        isDark = isDark
    )
    val behindBlur by animateDpAsState(26.dp, tween(180), label = "summaryBlur")

    WindowDialog(
        show = true,
        title = null,
        backgroundColor = modalBg,
        maxWidth = 360.dp,
        onDismissRequest = onDismiss
    ) {
        ApplyHyperDialogWindowBlur(blurBehindRadius = behindBlur)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Centered HyperOS 4 Hero header
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        (when {
                            hasSuccess -> HyperGreenSavings
                            active.failedCount == 0 && active.skippedMotionCount > 0 && active.skippedLargerCount == 0 -> HyperAmber8K
                            active.failedCount == 0 && active.skippedLargerCount > 0 -> MiuixTheme.colorScheme.primary
                            else -> HyperRedError
                        }).copy(alpha = 0.13f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Symbol(
                    symbol = when {
                        hasSuccess -> MiuixIcons.Symbol.Ok
                        active.failedCount == 0 && active.skippedMotionCount > 0 && active.skippedLargerCount == 0 -> MiuixIcons.Symbol.MotionPhoto
                        active.failedCount == 0 && active.skippedLargerCount > 0 -> MiuixIcons.Symbol.Ok
                        else -> MiuixIcons.Symbol.Error1
                    },
                    contentDescription = null,
                    tint = when {
                        hasSuccess -> HyperGreenSavings
                        active.failedCount == 0 && active.skippedMotionCount > 0 && active.skippedLargerCount == 0 -> HyperAmber8K
                        active.failedCount == 0 && active.skippedLargerCount > 0 -> MiuixTheme.colorScheme.primary
                        else -> HyperRedError
                    },
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(
                    if (active.cancelled) R.string.summary_title_stopped else R.string.summary_title_done
                ),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            if (!hasSuccess && active.failedCount == 0 && active.skippedLargerCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.summary_all_optimal),
                    fontSize = 12.5.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )
            }

            if (hasSuccess) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.summary_hero_saved_label),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = FormatUtils.formatSize(active.savedBytes),
                        fontSize = 32.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = HyperGreenSavings.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "-${active.savedPercent}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = HyperGreenSavings,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val origText = FormatUtils.formatSize(active.originalBytes)
                val outText = FormatUtils.formatSize(active.outputBytes)
                val baseMeta = if (active.failedCount > 0) {
                    stringResource(
                        R.string.summary_meta_line_with_fail,
                        active.succeededCount,
                        active.failedCount,
                        origText,
                        outText
                    )
                } else {
                    stringResource(
                        R.string.summary_meta_line,
                        active.succeededCount,
                        origText,
                        outText
                    )
                }
                val metaLine = buildList {
                    add(baseMeta)
                    if (active.skippedMotionCount > 0) {
                        add(stringResource(R.string.summary_meta_skipped, active.skippedMotionCount))
                    }
                    if (active.skippedLargerCount > 0) {
                        add(stringResource(R.string.summary_meta_skipped_larger, active.skippedLargerCount))
                    }
                }.joinToString(" ")
                Text(
                    text = metaLine,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenGallery)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.OpenWithOtherApp,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_open_gallery),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MiuixTheme.colorScheme.dividerLine
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 188.dp)
            ) {
                itemsIndexed(active.results) { idx, item ->
                    ResultRow(
                        item = item,
                        onCompare = { onCompareItem(item) }
                    )
                    if (idx < active.results.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Strictly symmetrical equal-width single-line capsule buttons
            if (canTrash) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val secondaryColors = ButtonDefaults.buttonColors(
                        color = MiuixTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MiuixTheme.colorScheme.onSurface
                    )
                    val primaryColors = ButtonDefaults.buttonColorsPrimary()

                    if (trashIsPrimary) {
                        DialogCapsuleButton(
                            text = stringResource(R.string.action_keep_originals),
                            onClick = onDismiss,
                            colors = secondaryColors,
                            modifier = Modifier.weight(1f)
                        )
                        DialogCapsuleButton(
                            text = stringResource(R.string.action_trash_originals_short),
                            onClick = onTrashOriginals,
                            colors = primaryColors,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        DialogCapsuleButton(
                            text = stringResource(R.string.action_trash_originals_short),
                            onClick = onTrashOriginals,
                            colors = secondaryColors,
                            modifier = Modifier.weight(1f)
                        )
                        DialogCapsuleButton(
                            text = stringResource(R.string.action_done),
                            onClick = onDismiss,
                            colors = primaryColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                DialogCapsuleButton(
                    text = stringResource(R.string.action_done),
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DialogCapsuleButton(
    text: String,
    onClick: () -> Unit,
    colors: ButtonColors,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        cornerRadius = 24.dp,
        minHeight = 48.dp,
        colors = colors,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier.height(48.dp)
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ResultRow(
    item: ItemConversionResult,
    onCompare: () -> Unit
) {
    val canCompare = item.success && item.outputUri != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canCompare) {
                    Modifier.clickable(onClick = onCompare)
                } else {
                    Modifier
                }
            )
            .padding(vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.outputDisplayName ?: item.source.displayName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            when {
                item.success -> {
                    Text(
                        text = "-${item.savedPercent}%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = HyperGreenSavings
                    )
                }
                item.skippedMotionPhoto -> {
                    StatusChip(
                        text = stringResource(R.string.badge_skipped_motion),
                        containerColor = HyperAmber8K.copy(alpha = 0.14f),
                        contentColor = HyperAmber8K
                    )
                }
                item.skippedLargerOutput -> {
                    StatusChip(
                        text = stringResource(R.string.badge_skipped_larger),
                        containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                else -> {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Error1,
                        contentDescription = null,
                        tint = HyperRedError,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        when {
            item.success -> {
                Text(
                    text = "${item.source.width}×${item.source.height} → ${item.outputWidth}×${item.outputHeight} · " +
                        "${FormatUtils.formatSize(item.source.sizeBytes)} → ${FormatUtils.formatSize(item.outputSizeBytes)}",
                    fontSize = 11.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.exifPreserved ||
                    item.outputFormat == OutputFormat.AVIF_10BIT ||
                    item.encoderMode == EncoderMode.SOFTWARE_HQ ||
                    item.colorProfilePreserved ||
                    item.hdrStatus == HdrStatus.PRESERVED_ISO_21496 ||
                    item.hdrStatus == HdrStatus.FALLBACK_TO_SDR ||
                    canCompare
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (item.outputFormat == OutputFormat.AVIF_10BIT) {
                                StatusChip(
                                    text = if (item.highBitDepth10) {
                                        stringResource(R.string.badge_avif_10bit)
                                    } else {
                                        stringResource(R.string.badge_avif_8bit)
                                    },
                                    containerColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    contentColor = MiuixTheme.colorScheme.primary
                                )
                            }
                            if (item.encoderMode == EncoderMode.SOFTWARE_HQ) {
                                StatusChip(
                                    text = stringResource(R.string.badge_sw_hq),
                                    containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MiuixTheme.colorScheme.onSurface
                                )
                            }
                            if (item.exifPreserved) {
                                StatusChip(
                                    text = stringResource(R.string.pill_exif),
                                    containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                            if (item.colorProfilePreserved) {
                                StatusChip(
                                    text = stringResource(R.string.badge_p3_ok),
                                    containerColor = HyperGreenSavings.copy(alpha = 0.12f),
                                    contentColor = HyperGreenSavings
                                )
                            }
                            when (item.hdrStatus) {
                                HdrStatus.PRESERVED_ISO_21496 -> StatusChip(
                                    text = stringResource(R.string.badge_hdr_ok),
                                    containerColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    contentColor = MiuixTheme.colorScheme.primary
                                )
                                HdrStatus.FALLBACK_TO_SDR -> StatusChip(
                                    text = stringResource(R.string.badge_hdr_fallback),
                                    containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                                else -> Unit
                            }
                        }

                        if (canCompare) {
                            Surface(
                                shape = CircleShape,
                                color = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onCompare)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Symbol(
                                        symbol = MiuixIcons.Symbol.VerticalSplit,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.primary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.action_compare),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item.skippedMotionPhoto -> {
                Text(
                    text = item.errorMessage ?: stringResource(R.string.error_skipped_motion_photo),
                    fontSize = 11.5.sp,
                    color = HyperAmber8K,
                    maxLines = 2
                )
            }
            item.skippedLargerOutput -> {
                Text(
                    text = item.errorMessage ?: stringResource(R.string.error_skipped_larger_fallback),
                    fontSize = 11.5.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2
                )
            }
            else -> {
                Text(
                    text = item.errorMessage ?: stringResource(R.string.error_convert_failed),
                    fontSize = 12.sp,
                    color = HyperRedError,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = HyperSquircleShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
