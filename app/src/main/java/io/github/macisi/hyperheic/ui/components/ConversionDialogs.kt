package io.github.macisi.hyperheic.ui.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import io.github.macisi.hyperheic.ui.ConversionProgress
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperRedError
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ConversionProgressDialog(
    progress: ConversionProgress?,
    backdrop: Backdrop?,
    onCancel: () -> Unit
) {
    val active = progress ?: return
    val fraction = if (active.totalCount > 0) {
        (active.currentIndex - 1).toFloat() / active.totalCount.toFloat()
    } else {
        0f
    }

    GlassDialog(
        onDismissRequest = { /* Keep open until completed or explicitly stopped */ },
        show = true,
        backdrop = backdrop,
        title = stringResource(R.string.progress_title, active.currentIndex, active.totalCount)
    ) {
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
            Spacer(modifier = Modifier.height(18.dp))
            GlassDialogButton(
                onClick = onCancel,
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(R.string.action_stop), fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun BatchSummaryDialog(
    summary: BatchConversionSummary?,
    backdrop: Backdrop?,
    onTrashOriginals: () -> Unit,
    onDismiss: () -> Unit
) {
    val active = summary ?: return
    val canTrash = active.succeededSourceUris.isNotEmpty()

    GlassDialog(
        onDismissRequest = onDismiss,
        show = true,
        backdrop = backdrop,
        title = stringResource(
            if (active.cancelled) R.string.summary_title_stopped else R.string.summary_title_done
        )
    ) {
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

            Spacer(modifier = Modifier.height(16.dp))
            if (canTrash) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassDialogButton(
                        onClick = onDismiss,
                        role = GlassDialogButtonRole.Normal,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = stringResource(R.string.action_keep_originals), fontWeight = FontWeight.Medium)
                    }
                    GlassDialogButton(
                        onClick = onTrashOriginals,
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Delete,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_trash_originals, active.succeededCount),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                GlassDialogButton(
                    onClick = onDismiss,
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = stringResource(R.string.action_done), fontWeight = FontWeight.SemiBold)
                }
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
