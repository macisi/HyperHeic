package io.github.macisi.hyperheic.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.ResolutionCalculator
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.ResolutionPreset
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsSheet(
    show: Boolean,
    backdrop: Backdrop?,
    settings: ConversionSettings,
    onSettingsChange: (ConversionSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val supportsUltraHdr = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    var customEdgeText by remember(settings.customLongEdge) {
        mutableStateOf(settings.customLongEdge.toString())
    }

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

    GlassBottomSheet(
        onDismissRequest = onDismiss,
        show = show,
        backdrop = backdrop,
        title = stringResource(R.string.settings_title),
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(bottom = 24.dp)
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
                GlassDropdownPreference(
                    title = stringResource(R.string.settings_resolution_title),
                    items = presetItems,
                    selectedIndex = settings.resolutionPreset.ordinal,
                    backdrop = backdrop,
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
                            customEdgeText = snapped.toString()
                            onSettingsChange(settings.copy(customLongEdge = snapped))
                        }
                    )
                    @Suppress("DEPRECATION")
                    TextField(
                        value = customEdgeText,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() }
                            customEdgeText = filtered
                            val parsed = filtered.toIntOrNull()
                            if (parsed != null &&
                                parsed in ResolutionCalculator.MIN_CUSTOM_LONG_EDGE..ResolutionCalculator.MAX_CUSTOM_LONG_EDGE
                            ) {
                                onSettingsChange(settings.copy(customLongEdge = parsed))
                            }
                        },
                        label = stringResource(R.string.settings_custom_edge_hint),
                        singleLine = true,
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
                GlassDropdownPreference(
                    title = stringResource(R.string.settings_original_handling_title),
                    summary = stringResource(R.string.settings_original_handling_summary),
                    items = handlingItems,
                    selectedIndex = settings.originalHandling.ordinal,
                    backdrop = backdrop,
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
        }
    }
}
