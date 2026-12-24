package io.github.macisi.hyperheic.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.CumulativeStats
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.ResolutionPreset
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsCard(
    stats: CumulativeStats,
    settings: ConversionSettings,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        insideMargin = PaddingValues(18.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainerHigh
        ),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onOpenSettings
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_auto_awesome),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.stats_title),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (stats.totalConvertedCount > 0) {
                            FormatUtils.formatSize(stats.totalSavedBytes)
                        } else {
                            "0 MB"
                        },
                        style = MiuixTheme.textStyles.title1,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (stats.totalConvertedCount > 0) {
                            stringResource(
                                R.string.stats_summary,
                                stats.totalConvertedCount,
                                stats.savedPercent
                            )
                        } else {
                            stringResource(R.string.stats_empty_hint)
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }

                Surface(
                    shape = HyperSquircleShape(14.dp),
                    color = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tune),
                            contentDescription = stringResource(R.string.action_settings),
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_preset),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val resText = when (settings.resolutionPreset) {
                    ResolutionPreset.TARGET_4K -> stringResource(R.string.preset_4k)
                    ResolutionPreset.HALF_SCALE -> stringResource(R.string.preset_half)
                    ResolutionPreset.ORIGINAL -> stringResource(R.string.preset_original)
                    ResolutionPreset.CUSTOM -> stringResource(R.string.pill_custom_px, settings.customLongEdge)
                }
                PresetPill(text = resText)
                PresetPill(text = stringResource(R.string.pill_quality, settings.quality))
                PresetPill(
                    text = if (settings.originalHandling == OriginalHandling.TRASH_AFTER_CONVERT) {
                        stringResource(R.string.pill_trash)
                    } else {
                        stringResource(R.string.pill_keep)
                    }
                )
                if (settings.preserveExif) {
                    PresetPill(text = stringResource(R.string.pill_exif))
                }
                if (settings.preserveUltraHdr) {
                    PresetPill(text = stringResource(R.string.pill_hdr))
                }
            }
        }
    }
}

@Composable
private fun PresetPill(text: String) {
    Surface(
        shape = CircleShape,
        color = MiuixTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
