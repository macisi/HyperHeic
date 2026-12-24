package io.github.macisi.hyperheic.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.CumulativeStats
import io.github.macisi.hyperheic.model.EncoderMode
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.model.QualityScenario
import io.github.macisi.hyperheic.model.ResolutionPreset
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Compress
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun StatsCard(
    stats: CumulativeStats,
    settings: ConversionSettings,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resShort = when (settings.resolutionPreset) {
        ResolutionPreset.TARGET_4K -> "4K"
        ResolutionPreset.HALF_SCALE -> stringResource(R.string.preset_half_short)
        ResolutionPreset.ORIGINAL -> stringResource(R.string.preset_original_short)
        ResolutionPreset.CUSTOM -> stringResource(R.string.pill_custom_px, settings.customLongEdge)
    }
    val handlingText = if (settings.originalHandling == OriginalHandling.TRASH_AFTER_CONVERT) {
        stringResource(R.string.pill_trash)
    } else {
        stringResource(R.string.pill_keep)
    }
    val scenario = settings.detectScenario()
    val summaryParts = buildList {
        when (scenario) {
            QualityScenario.BALANCED -> add(stringResource(R.string.scenario_balanced_title))
            QualityScenario.QUALITY_FIRST -> add(stringResource(R.string.scenario_quality_title))
            QualityScenario.COMPACT -> add(stringResource(R.string.scenario_compact_title))
            null -> Unit
        }
        if (settings.outputFormat == OutputFormat.AVIF_10BIT) {
            add("AVIF")
        }
        add(resShort)
        add(stringResource(R.string.pill_quality, settings.quality))
        if (scenario == null && settings.encoderMode == EncoderMode.SOFTWARE_HQ) {
            add(stringResource(R.string.badge_sw_hq))
        }
        add(handlingText)
        if (!settings.preserveExif) add(stringResource(R.string.pill_no_exif))
        if (!settings.preserveUltraHdr) add(stringResource(R.string.pill_no_hdr))
    }
    val presetSummary = summaryParts.joinToString(" · ")
    val heroValue = if (stats.totalConvertedCount > 0) {
        FormatUtils.formatSize(stats.totalSavedBytes)
    } else {
        "0 MB"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top KPI header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Compress,
                            contentDescription = null,
                            tint = HyperGreenSavings,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.stats_title),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    AnimatedContent(
                        targetState = heroValue,
                        transitionSpec = {
                            (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(200)))
                                .togetherWith(slideOutVertically(tween(180)) { -it / 3 } + fadeOut(tween(140)))
                        },
                        label = "statsHeroRoll"
                    ) { value ->
                        Text(
                            text = value,
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = MiuixTheme.colorScheme.onSurface
                        )
                    }
                }

                if (stats.totalConvertedCount > 0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "-${stats.savedPercent}%",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = HyperGreenSavings
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.stats_summary,
                                stats.totalConvertedCount,
                                stats.savedPercent
                            ).substringBefore(" ·"),
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                thickness = 0.5.dp,
                color = MiuixTheme.colorScheme.dividerLine
            )

            // HyperOS 4 preference row to open conversion preset sheet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(HyperSquircleShape(10.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Tune,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.action_preset),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = presetSummary,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Symbol(
                    symbol = MiuixIcons.Symbol.ChevronForward,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
