package io.github.macisi.hyperheic.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.BuildConfig
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.ResolutionCalculator
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.EncoderMode
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.model.QualityScenario
import io.github.macisi.hyperheic.model.ResolutionPreset
import io.github.macisi.hyperheic.ui.theme.ApplyHyperDialogWindowBlur
import io.github.macisi.hyperheic.ui.theme.HyperAmber8K
import io.github.macisi.hyperheic.ui.theme.HyperGreenSavings
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import io.github.macisi.hyperheic.ui.theme.rememberCrossWindowBlurEnabled
import io.github.macisi.hyperheic.ui.theme.resolveHyperModalColor
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Compress
import top.yukonga.miuix.kmp.icon.symbol.ConvertFile
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Hd
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.LeicaMoment
import top.yukonga.miuix.kmp.icon.symbol.MoreSettings
import top.yukonga.miuix.kmp.icon.symbol.MotionPhoto
import top.yukonga.miuix.kmp.icon.symbol.PrivacySecurity
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Resolution
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

private val QUICK_EDGE_PRESETS = listOf(2560, 3072, 3840, 4096, 6144)

@Composable
fun SettingsSheet(
    show: Boolean,
    settings: ConversionSettings,
    onSettingsChange: (ConversionSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val supportsUltraHdr = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    val customEdgeState = rememberTextFieldState(settings.customLongEdge.toString())

    LaunchedEffect(settings.customLongEdge) {
        val target = settings.customLongEdge.toString()
        if (customEdgeState.text.toString() != target) {
            customEdgeState.setTextAndPlaceCursorAtEnd(target)
        }
    }

    LaunchedEffect(customEdgeState) {
        snapshotFlow { customEdgeState.text.toString() }
            .collect { raw ->
                val filtered = raw.filter { it.isDigit() }
                if (filtered != raw) {
                    customEdgeState.setTextAndPlaceCursorAtEnd(filtered)
                    return@collect
                }
                val parsed = filtered.toIntOrNull()
                if (parsed != null &&
                    parsed in ResolutionCalculator.MIN_CUSTOM_LONG_EDGE..ResolutionCalculator.MAX_CUSTOM_LONG_EDGE &&
                    parsed != settings.customLongEdge
                ) {
                    onSettingsChange(settings.copy(customLongEdge = parsed))
                }
            }
    }

    val blurActive = rememberCrossWindowBlurEnabled()
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val modalBg = resolveHyperModalColor(
        baseColor = MiuixTheme.colorScheme.surface,
        blurActive = blurActive,
        isDark = isDark,
        lightAlpha = 0.88f,
        darkAlpha = 0.80f
    )
    val behindBlur by animateDpAsState(if (show) 26.dp else 0.dp, tween(180), label = "sheetBlur")
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val chevronAngle by animateFloatAsState(
        targetValue = if (settings.showAdvancedSettings) 90f else 0f,
        animationSpec = tween(200),
        label = "proChevron"
    )

    val formatItems = listOf(
        stringResource(R.string.format_heic),
        stringResource(R.string.format_avif_10bit)
    )
    val encoderItems = listOf(
        stringResource(R.string.encoder_hardware_fast),
        stringResource(R.string.encoder_software_hq)
    )
    val presetItems = listOf(
        stringResource(R.string.preset_4k),
        stringResource(R.string.preset_half),
        stringResource(R.string.preset_original),
        stringResource(R.string.preset_custom)
    )
    val handlingItems = listOf(
        stringResource(R.string.original_trash),
        stringResource(R.string.original_keep)
    )
    val activeScenario = settings.detectScenario()

    val isResizing = settings.resolutionPreset != ResolutionPreset.ORIGINAL
    val activeResShort = when (settings.resolutionPreset) {
        ResolutionPreset.TARGET_4K -> "4K"
        ResolutionPreset.HALF_SCALE -> stringResource(R.string.preset_half_short)
        ResolutionPreset.CUSTOM -> stringResource(R.string.pill_custom_px, settings.customLongEdge)
        ResolutionPreset.ORIGINAL -> stringResource(R.string.preset_original_short)
    }

    val qualityLabel = when {
        settings.quality >= 94 && !isResizing -> stringResource(R.string.quality_label_archival, settings.quality)
        settings.quality >= 94 && isResizing -> stringResource(R.string.quality_label_high_bitrate, settings.quality)
        settings.quality >= 88 -> stringResource(R.string.quality_label_near_lossless, settings.quality)
        settings.quality >= 78 -> stringResource(R.string.quality_label_balanced, settings.quality)
        else -> stringResource(R.string.quality_label_compact, settings.quality)
    }

    val qualitySummary = if (isResizing && settings.quality >= 94) {
        stringResource(R.string.settings_quality_resize_hint, activeResShort)
    } else {
        stringResource(R.string.settings_quality_summary)
    }

    val proSummaryParts = buildList {
        add(if (settings.outputFormat == OutputFormat.AVIF_10BIT) "AVIF" else "HEIC")
        add(stringResource(if (settings.encoderMode == EncoderMode.SOFTWARE_HQ) R.string.pro_sum_sw else R.string.pro_sum_hw))
        if (settings.skipMotionPhotos) add(stringResource(R.string.pro_sum_live))
        val keepList = buildList {
            if (settings.preserveExif) add("EXIF")
            if (settings.preserveColorProfile) add("P3")
            if (supportsUltraHdr && settings.preserveUltraHdr) add("HDR")
        }
        if (keepList.isNotEmpty()) {
            add(stringResource(R.string.pro_sum_keep, keepList.joinToString("/")))
        }
    }
    val proSummary = proSummaryParts.joinToString(" · ")

    WindowBottomSheet(
        show = show,
        title = stringResource(R.string.settings_title),
        backgroundColor = modalBg,
        cornerRadius = 32.dp,
        sheetMaxWidth = 560.dp,
        outsideMargin = DpSize.Zero,
        insideMargin = DpSize(16.dp, 0.dp),
        onDismissRequest = onDismiss,
        endAction = {
            TextButton(
                text = stringResource(R.string.action_done),
                onClick = onDismiss,
                cornerRadius = 18.dp,
                minHeight = 34.dp,
                colors = ButtonDefaults.textButtonColorsPrimary(),
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    ) {
        ApplyHyperDialogWindowBlur(blurBehindRadius = behindBlur)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = navBottom + 24.dp)
        ) {
            // Layer 1: 3 plain-language scenario cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallTitle(text = stringResource(R.string.settings_group_scenario))
                if (activeScenario == null) {
                    Surface(
                        shape = CircleShape,
                        color = MiuixTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.scenario_custom_badge),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScenarioCard(
                    symbol = MiuixIcons.Symbol.Starred,
                    title = stringResource(R.string.scenario_balanced_title),
                    subtitle = stringResource(R.string.scenario_balanced_sub),
                    hint = stringResource(R.string.scenario_balanced_hint),
                    selected = activeScenario == QualityScenario.BALANCED,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSettingsChange(settings.applyScenario(QualityScenario.BALANCED))
                    },
                    modifier = Modifier.weight(1f)
                )
                ScenarioCard(
                    symbol = MiuixIcons.Symbol.LeicaMoment,
                    title = stringResource(R.string.scenario_quality_title),
                    subtitle = stringResource(R.string.scenario_quality_sub),
                    hint = stringResource(R.string.scenario_quality_hint),
                    selected = activeScenario == QualityScenario.QUALITY_FIRST,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSettingsChange(settings.applyScenario(QualityScenario.QUALITY_FIRST))
                    },
                    modifier = Modifier.weight(1f)
                )
                ScenarioCard(
                    symbol = MiuixIcons.Symbol.Compress,
                    title = stringResource(R.string.scenario_compact_title),
                    subtitle = stringResource(R.string.scenario_compact_sub),
                    hint = stringResource(R.string.scenario_compact_hint),
                    selected = activeScenario == QualityScenario.COMPACT,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSettingsChange(settings.applyScenario(QualityScenario.COMPACT))
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Layer 2: Everyday 3 essentials (plain language)
            SmallTitle(text = stringResource(R.string.settings_group_everyday))
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surfaceContainer
                )
            ) {
                WindowDropdownPreference(
                    title = stringResource(R.string.settings_resolution_title),
                    items = presetItems,
                    selectedIndex = settings.resolutionPreset.ordinal,
                    startAction = {
                        SettingRowIcon(
                            symbol = MiuixIcons.Symbol.Resolution,
                            tint = MiuixTheme.colorScheme.primary
                        )
                    },
                    onSelectedIndexChange = { index ->
                        val preset = ResolutionPreset.entries[index.coerceIn(0, ResolutionPreset.entries.lastIndex)]
                        onSettingsChange(settings.copy(resolutionPreset = preset))
                    }
                )

                if (settings.resolutionPreset == ResolutionPreset.CUSTOM) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.dividerLine
                    )
                    SliderPreference(
                        title = stringResource(R.string.settings_custom_edge_title),
                        value = settings.customLongEdge.toFloat().coerceIn(
                            ResolutionCalculator.MIN_CUSTOM_LONG_EDGE.toFloat(),
                            8192f
                        ),
                        valueRange = ResolutionCalculator.MIN_CUSTOM_LONG_EDGE.toFloat()..8192f,
                        valueText = stringResource(R.string.pill_custom_px, settings.customLongEdge),
                        onValueChange = { raw ->
                            val snapped = ((raw / 64f).roundToInt() * 64)
                                .coerceIn(ResolutionCalculator.MIN_CUSTOM_LONG_EDGE, 8192)
                            onSettingsChange(settings.copy(customLongEdge = snapped))
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_EDGE_PRESETS.forEach { edge ->
                            val isSelected = settings.customLongEdge == edge
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onSettingsChange(settings.copy(customLongEdge = edge))
                                    }
                            ) {
                                Text(
                                    text = "${edge}px",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = if (isSelected) {
                                        MiuixTheme.colorScheme.onPrimary
                                    } else {
                                        MiuixTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    TextField(
                        state = customEdgeState,
                        label = stringResource(R.string.settings_custom_edge_hint),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MiuixTheme.colorScheme.dividerLine
                )

                SliderPreference(
                    title = stringResource(R.string.settings_quality_title),
                    summary = qualitySummary,
                    value = settings.quality.toFloat(),
                    valueRange = 60f..98f,
                    valueText = qualityLabel,
                    startAction = {
                        SettingRowIcon(
                            symbol = MiuixIcons.Symbol.Hd,
                            tint = HyperGreenSavings
                        )
                    },
                    onValueChange = { raw ->
                        onSettingsChange(settings.copy(quality = raw.roundToInt().coerceIn(60, 98)))
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MiuixTheme.colorScheme.dividerLine
                )

                WindowDropdownPreference(
                    title = stringResource(R.string.settings_original_handling_title),
                    summary = stringResource(R.string.settings_original_handling_summary),
                    items = handlingItems,
                    selectedIndex = settings.originalHandling.ordinal,
                    startAction = {
                        val isTrash = settings.originalHandling == OriginalHandling.TRASH_AFTER_CONVERT
                        SettingRowIcon(
                            symbol = if (isTrash) MiuixIcons.Symbol.Delete else MiuixIcons.Symbol.Save,
                            tint = if (isTrash) HyperAmber8K else MiuixTheme.colorScheme.primary
                        )
                    },
                    onSelectedIndexChange = { index ->
                        val handling = OriginalHandling.entries[index.coerceIn(0, OriginalHandling.entries.lastIndex)]
                        onSettingsChange(settings.copy(originalHandling = handling))
                    }
                )
            }

            // Layer 3: Collapsible Pro & Imaging Options (remembers user preference!)
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSettingsChange(settings.copy(showAdvancedSettings = !settings.showAdvancedSettings))
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingRowIcon(
                        symbol = MiuixIcons.Symbol.MoreSettings,
                        tint = MiuixTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_group_pro),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = proSummary,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Symbol(
                        symbol = MiuixIcons.Symbol.ChevronForward,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronAngle)
                    )
                }

                AnimatedVisibility(
                    visible = settings.showAdvancedSettings,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        WindowDropdownPreference(
                            title = stringResource(R.string.settings_format_title),
                            summary = stringResource(R.string.settings_format_summary),
                            items = formatItems,
                            selectedIndex = settings.outputFormat.ordinal,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.ConvertFile,
                                    tint = MiuixTheme.colorScheme.primary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onSelectedIndexChange = { index ->
                                val fmt = OutputFormat.entries[index.coerceIn(0, OutputFormat.entries.lastIndex)]
                                onSettingsChange(settings.copy(outputFormat = fmt))
                            }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        WindowDropdownPreference(
                            title = stringResource(R.string.settings_encoder_title),
                            summary = stringResource(R.string.settings_encoder_summary),
                            items = encoderItems,
                            selectedIndex = settings.encoderMode.ordinal,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.Processor,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onSelectedIndexChange = { index ->
                                val mode = EncoderMode.entries[index.coerceIn(0, EncoderMode.entries.lastIndex)]
                                onSettingsChange(settings.copy(encoderMode = mode))
                            }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_skip_motion_title),
                            summary = stringResource(R.string.settings_skip_motion_summary),
                            checked = settings.skipMotionPhotos,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.MotionPhoto,
                                    tint = if (settings.skipMotionPhotos) HyperAmber8K else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onCheckedChange = { onSettingsChange(settings.copy(skipMotionPhotos = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_preserve_exif_title),
                            summary = stringResource(R.string.settings_preserve_exif_summary),
                            checked = settings.preserveExif,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.Info,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onCheckedChange = { onSettingsChange(settings.copy(preserveExif = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_preserve_color_title),
                            summary = stringResource(R.string.settings_preserve_color_summary),
                            checked = settings.preserveColorProfile,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.Theme,
                                    tint = if (settings.preserveColorProfile) HyperGreenSavings else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onCheckedChange = { onSettingsChange(settings.copy(preserveColorProfile = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_preserve_hdr_title),
                            summary = stringResource(
                                if (supportsUltraHdr) {
                                    R.string.settings_preserve_hdr_summary
                                } else {
                                    R.string.settings_preserve_hdr_unsupported
                                }
                            ),
                            checked = supportsUltraHdr && settings.preserveUltraHdr,
                            enabled = supportsUltraHdr,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.DisplayBrightness,
                                    tint = if (supportsUltraHdr && settings.preserveUltraHdr) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onCheckedChange = { onSettingsChange(settings.copy(preserveUltraHdr = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MiuixTheme.colorScheme.dividerLine
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_preserve_folder_title),
                            summary = stringResource(R.string.settings_preserve_folder_summary),
                            checked = settings.preserveOriginalFolder,
                            startAction = {
                                SettingRowIcon(
                                    symbol = MiuixIcons.Symbol.Folder,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                    cornerRadius = 8.dp
                                )
                            },
                            onCheckedChange = { onSettingsChange(settings.copy(preserveOriginalFolder = it)) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            SmallTitle(text = stringResource(R.string.settings_group_about))
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingRowIcon(
                        symbol = MiuixIcons.Symbol.PrivacySecurity,
                        tint = HyperGreenSavings,
                        size = 34.dp,
                        iconSize = 18.dp,
                        cornerRadius = 10.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_version_title, BuildConfig.VERSION_NAME),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.about_privacy_summary),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.about_watermark_note),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_postprocess_note),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "github.com/macisi/HyperHeic",
                    fontSize = 11.5.sp,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SettingRowIcon(
    symbol: VariableSymbol,
    tint: Color,
    size: Dp = 30.dp,
    iconSize: Dp = 16.dp,
    cornerRadius: Dp = 9.dp
) {
    Box(
        modifier = Modifier
            .padding(end = 12.dp)
            .size(size)
            .clip(HyperSquircleShape(cornerRadius))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Symbol(
            symbol = symbol,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun ScenarioCard(
    symbol: VariableSymbol,
    title: String,
    subtitle: String,
    hint: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = HyperSquircleShape(16.dp),
        color = if (selected) {
            MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MiuixTheme.colorScheme.surfaceContainer
        },
        modifier = modifier
            .clip(HyperSquircleShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(HyperSquircleShape(10.dp))
                    .background(
                        if (selected) {
                            MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MiuixTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Symbol(
                    symbol = symbol,
                    contentDescription = null,
                    tint = if (selected) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = if (selected) {
                    MiuixTheme.colorScheme.primary.copy(alpha = 0.85f)
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = hint,
                fontSize = 9.5.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
