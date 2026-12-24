package io.github.macisi.hyperheic.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.BatchConversionSummary
import io.github.macisi.hyperheic.model.HdrStatus
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.ui.ConversionProgress
import io.github.macisi.hyperheic.ui.theme.ApplyHyperDialogWindowBlur
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperRedError
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import io.github.macisi.hyperheic.ui.theme.rememberCrossWindowBlurEnabled
import io.github.macisi.hyperheic.ui.theme.resolveHyperModalColor
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Ok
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
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.progress_saved, FormatUtils.formatSize(active.liveSavedBytes)),
                style = MiuixTheme.textStyles.footnote1,
                color = HyperGreenSavings,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(20.dp))
            TextButton(
                text = stringResource(R.string.action_stop),
                onClick = onCancel,
                cornerRadius = 24.dp,
                minHeight = 46.dp,
                colors = ButtonDefaults.textButtonColors(
                    color = MiuixTheme.colorScheme.surfaceContainerHigh,
                    textColor = MiuixTheme.colorScheme.onSurface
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
    onDismiss: () -> Unit
) {
    val active = summary ?: return
    val canTrash = active.succeededSourceUris.isNotEmpty()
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
        title = stringResource(
            if (active.cancelled) R.string.summary_title_stopped else R.string.summary_title_done
        ),
        backgroundColor = modalBg,
        maxWidth = 360.dp,
        onDismissRequest = onDismiss
    ) {
        ApplyHyperDialogWindowBlur(blurBehindRadius = behindBlur)
        Column(modifier = Modifier.fillMaxWidth()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(14.dp),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Text(
                    text = if (active.failedCount > 0) {
                        stringResource(R.string.summary_counts_with_fail, active.succeededCount, active.failedCount)
                    } else {
                        stringResource(R.string.summary_counts_ok, active.succeededCount)
                    },
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold
                )
                if (active.succeededCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${FormatUtils.formatSize(active.originalBytes)} → ${FormatUtils.formatSize(active.outputBytes)}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.summary_saved,
                            FormatUtils.formatSize(active.savedBytes),
                            active.savedPercent
                        ),
                        style = MiuixTheme.textStyles.body2,
                        color = HyperGreenSavings,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(active.results) { item ->
                    ResultRow(item)
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.dividerLine
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            if (canTrash) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val secondaryColors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.surfaceContainerHigh,
                        textColor = MiuixTheme.colorScheme.onSurface
                    )
                    val primaryColors = ButtonDefaults.textButtonColorsPrimary()

                    if (trashIsPrimary) {
                        TextButton(
                            text = stringResource(R.string.action_keep_originals),
                            onClick = onDismiss,
                            cornerRadius = 24.dp,
                            minHeight = 46.dp,
                            colors = secondaryColors,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            text = stringResource(R.string.action_trash_originals, active.succeededCount),
                            onClick = onTrashOriginals,
                            cornerRadius = 24.dp,
                            minHeight = 46.dp,
                            colors = primaryColors,
                            modifier = Modifier.weight(1.35f)
                        )
                    } else {
                        TextButton(
                            text = stringResource(R.string.action_trash_originals, active.succeededCount),
                            onClick = onTrashOriginals,
                            cornerRadius = 24.dp,
                            minHeight = 46.dp,
                            colors = secondaryColors,
                            modifier = Modifier.weight(1.25f)
                        )
                        TextButton(
                            text = stringResource(R.string.action_done),
                            onClick = onDismiss,
                            cornerRadius = 24.dp,
                            minHeight = 46.dp,
                            colors = primaryColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                TextButton(
                    text = stringResource(R.string.action_done),
                    onClick = onDismiss,
                    cornerRadius = 24.dp,
                    minHeight = 46.dp,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ResultRow(item: ItemConversionResult) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Symbol(
            symbol = if (item.success) MiuixIcons.Symbol.Ok else MiuixIcons.Symbol.Error1,
            contentDescription = null,
            tint = if (item.success) HyperGreenSavings else HyperRedError,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.outputDisplayName ?: item.source.displayName,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.success) {
                val resText = "${item.source.width}×${item.source.height} → ${item.outputWidth}×${item.outputHeight}"
                val sizeText = "${FormatUtils.formatSize(item.source.sizeBytes)} → ${FormatUtils.formatSize(item.outputSizeBytes)} (-${item.savedPercent}%)"
                Text(
                    text = "$resText · $sizeText",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.exifPreserved) {
                        TinyBadge(text = stringResource(R.string.pill_exif))
                    }
                    when (item.hdrStatus) {
                        HdrStatus.PRESERVED_ISO_21496 -> TinyBadge(text = stringResource(R.string.badge_hdr_ok))
                        HdrStatus.FALLBACK_TO_SDR -> TinyBadge(text = stringResource(R.string.badge_hdr_fallback))
                        else -> Unit
                    }
                }
            } else {
                Text(
                    text = item.errorMessage ?: stringResource(R.string.error_convert_failed),
                    fontSize = 11.sp,
                    color = HyperRedError,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun TinyBadge(text: String) {
    Surface(
        shape = HyperSquircleShape(5.dp),
        color = MiuixTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}
