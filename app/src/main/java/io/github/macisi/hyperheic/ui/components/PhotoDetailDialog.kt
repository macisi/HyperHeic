package io.github.macisi.hyperheic.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.data.ThumbnailCache
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.ui.PhotoDetailState
import io.github.macisi.hyperheic.ui.theme.ApplyHyperDialogWindowBlur
import io.github.macisi.hyperheic.ui.theme.HyperAmber8K
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import io.github.macisi.hyperheic.ui.theme.rememberCrossWindowBlurEnabled
import io.github.macisi.hyperheic.ui.theme.resolveHyperModalColor
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Compress
import top.yukonga.miuix.kmp.icon.symbol.Date
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.MotionPhoto
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Resolution
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun PhotoDetailDialog(
    detail: PhotoDetailState?,
    settings: ConversionSettings,
    selected: Boolean,
    thumbnailCache: ThumbnailCache,
    onToggleSelect: () -> Unit,
    onDismiss: () -> Unit
) {
    val active = detail ?: return
    val photo = active.photo
    val header = active.headerInfo

    var preview by remember(photo.uri) { mutableStateOf<Bitmap?>(thumbnailCache.getCached(photo.uri)) }
    LaunchedEffect(photo.uri) {
        thumbnailCache.loadThumbnail(photo.uri, ThumbnailCache.DETAIL_SIZE)?.let {
            preview = it
        }
    }

    val blurActive = rememberCrossWindowBlurEnabled()
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val modalBg = resolveHyperModalColor(
        baseColor = MiuixTheme.colorScheme.surfaceContainer,
        blurActive = blurActive,
        isDark = isDark
    )
    val behindBlur by animateDpAsState(26.dp, tween(180), label = "detailBlur")

    val estimatedOut = remember(photo, settings) {
        FormatUtils.estimateHeicOutputBytes(photo, settings)
    }
    val estimatedSavePct = remember(photo.sizeBytes, estimatedOut) {
        if (photo.sizeBytes > 0L) {
            (((photo.sizeBytes - estimatedOut) * 100.0) / photo.sizeBytes).toInt().coerceIn(0, 99)
        } else {
            0
        }
    }

    WindowDialog(
        show = true,
        title = null,
        backgroundColor = modalBg,
        maxWidth = 380.dp,
        onDismissRequest = onDismiss
    ) {
        ApplyHyperDialogWindowBlur(blurBehindRadius = behindBlur)
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .clip(HyperSquircleShape(16.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                val bmp = preview
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = photo.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Photos,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = photo.displayName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (photo.isMotionPhoto || header?.isMotionPhoto == true) {
                    DetailBadge(
                        text = stringResource(R.string.badge_motion_photo),
                        bg = HyperAmber8K.copy(alpha = 0.16f),
                        fg = HyperAmber8K,
                        symbol = MiuixIcons.Symbol.MotionPhoto
                    )
                }
                if (header?.hasUltraHdrXmp == true) {
                    DetailBadge(
                        text = stringResource(R.string.pill_hdr),
                        bg = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f),
                        fg = MiuixTheme.colorScheme.primary,
                        symbol = MiuixIcons.Symbol.DisplayBrightness
                    )
                }
                if (!active.isLoadingMeta) {
                    val isP3 = header?.isDisplayP3 == true
                    DetailBadge(
                        text = stringResource(if (isP3) R.string.pill_p3 else R.string.pill_srgb),
                        bg = MiuixTheme.colorScheme.surfaceContainerHigh,
                        fg = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                if (photo.alreadyConverted) {
                    DetailBadge(
                        text = stringResource(R.string.badge_already_converted),
                        bg = HyperGreenSavings.copy(alpha = 0.14f),
                        fg = HyperGreenSavings,
                        symbol = MiuixIcons.Symbol.Ok
                    )
                }
            }

            if (photo.isMotionPhoto || header?.isMotionPhoto == true) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_motion_warning),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = HyperAmber8K
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MiuixTheme.colorScheme.dividerLine)
            Spacer(modifier = Modifier.height(8.dp))

            DetailRow(
                symbol = MiuixIcons.Symbol.Resolution,
                label = stringResource(R.string.detail_resolution),
                value = "${photo.width}×${photo.height} · ${FormatUtils.formatMegapixels(photo.width, photo.height)}"
            )
            DetailRow(
                symbol = MiuixIcons.Symbol.Image,
                label = stringResource(R.string.detail_original_size),
                value = FormatUtils.formatSize(photo.sizeBytes)
            )
            DetailRow(
                symbol = MiuixIcons.Symbol.Compress,
                iconTint = HyperGreenSavings,
                label = stringResource(R.string.detail_estimated_output),
                value = stringResource(
                    R.string.detail_estimated_value,
                    FormatUtils.formatSize(estimatedOut),
                    estimatedSavePct
                ),
                valueColor = HyperGreenSavings
            )
            DetailRow(
                symbol = MiuixIcons.Symbol.Folder,
                label = stringResource(R.string.detail_folder),
                value = photo.folderName
            )
            DetailRow(
                symbol = MiuixIcons.Symbol.Date,
                label = stringResource(R.string.detail_date),
                value = FormatUtils.formatDateShort(
                    if (photo.dateTakenMs > 0L) photo.dateTakenMs else photo.dateModifiedSec * 1000L
                )
            )

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                        .weight(1f)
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
                Button(
                    onClick = {
                        onToggleSelect()
                        onDismiss()
                    },
                    cornerRadius = 24.dp,
                    minHeight = 46.dp,
                    colors = if (selected) {
                        ButtonDefaults.buttonColors(
                            color = MiuixTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MiuixTheme.colorScheme.onSurface
                        )
                    } else {
                        ButtonDefaults.buttonColorsPrimary()
                    },
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text(
                        text = stringResource(if (selected) R.string.action_deselect else R.string.action_select),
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
}

@Composable
private fun DetailRow(
    symbol: VariableSymbol,
    label: String,
    value: String,
    iconTint: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    valueColor: Color = MiuixTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol(
                symbol = symbol,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.5.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailBadge(
    text: String,
    bg: Color,
    fg: Color,
    symbol: VariableSymbol? = null
) {
    Surface(
        shape = HyperSquircleShape(6.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (symbol != null) {
                Symbol(
                    symbol = symbol,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = text,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg
            )
        }
    }
}
