package io.github.macisi.hyperheic.ui.components

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.BuildConfig
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.ResolutionCalculator
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.ResolutionPreset
import io.github.macisi.hyperheic.ui.theme.ApplyHyperDialogWindowBlur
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
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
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
            SmallTitle(text = stringResource(R.string.settings_group_output))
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
                    summary = stringResource(R.string.settings_quality_summary),
                    value = settings.quality.toFloat(),
                    valueRange = 60f..98f,
                    valueText = settings.quality.toString(),
                    onValueChange = { raw ->
                        onSettingsChange(settings.copy(quality = raw.roundToInt().coerceIn(60, 98)))
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            SmallTitle(text = stringResource(R.string.settings_group_storage))
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surfaceContainer
                )
            ) {
                WindowDropdownPreference(
                    title = stringResource(R.string.settings_original_handling_title),
                    summary = stringResource(R.string.settings_original_handling_summary),
                    items = handlingItems,
                    selectedIndex = settings.originalHandling.ordinal,
                    onSelectedIndexChange = { index ->
                        val handling = OriginalHandling.entries[index.coerceIn(0, OriginalHandling.entries.lastIndex)]
                        onSettingsChange(settings.copy(originalHandling = handling))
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
                    onCheckedChange = { onSettingsChange(settings.copy(preserveColorProfile = it)) }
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
                    onCheckedChange = { onSettingsChange(settings.copy(preserveOriginalFolder = it)) }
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
                    onCheckedChange = { onSettingsChange(settings.copy(preserveUltraHdr = it)) }
                )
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
                Text(
                    text = stringResource(R.string.about_version_title, BuildConfig.VERSION_NAME),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_privacy_summary),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.about_watermark_note),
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
