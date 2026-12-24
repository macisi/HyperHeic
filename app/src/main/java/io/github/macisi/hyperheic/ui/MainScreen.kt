package io.github.macisi.hyperheic.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.ScanFilter
import io.github.macisi.hyperheic.ui.components.BatchSummaryDialog
import io.github.macisi.hyperheic.ui.components.ConversionProgressDialog
import io.github.macisi.hyperheic.ui.components.NoPhotosEmptyStateSection
import io.github.macisi.hyperheic.ui.components.PermissionEmptyStateSection
import io.github.macisi.hyperheic.ui.components.PhotoGridCell
import io.github.macisi.hyperheic.ui.components.ScanningStateSection
import io.github.macisi.hyperheic.ui.components.SettingsSheet
import io.github.macisi.hyperheic.ui.components.StatsCard
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        }
    }

    fun checkPermissions() {
        val hasFull = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
            PackageManager.PERMISSION_GRANTED
        val hasPartial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        viewModel.updatePermissionState(hasFullAccess = hasFull, hasPartialAccess = hasPartial)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        checkPermissions()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addManualPicks(uris)
        }
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val count = state.batchSummary?.succeededCount ?: 0
        viewModel.onTrashCompleted(success = result.resultCode == Activity.RESULT_OK, count = count)
    }

    LaunchedEffect(Unit) {
        checkPermissions()
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    LaunchedEffect(state.pendingTrashUris) {
        val uris = state.pendingTrashUris
        if (uris.isEmpty()) return@LaunchedEffect
        runCatching {
            val pendingIntent = MediaStore.createTrashRequest(context.contentResolver, uris, true)
            val req = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            trashLauncher.launch(req)
        }.onFailure {
            viewModel.clearPendingTrashRequest()
        }
    }

    val filterLabels = listOf(
        stringResource(R.string.filter_over_4k),
        stringResource(R.string.filter_over_5mb),
        stringResource(R.string.filter_all_jpeg)
    )
    val glassButtonFill = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
    val hasPermission = state.hasImagePermission || state.isPartialPermission
    val photos = state.displayPhotos

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            GlassTopAppBar(
                title = stringResource(R.string.app_name),
                largeTitle = stringResource(R.string.app_name),
                subtitle = "",
                backdrop = backdrop,
                fill = glassButtonFill,
                progressiveBlur = true,
                scrollBehavior = scrollBehavior,
                actions = {
                    GlassIconButton(
                        fill = glassButtonFill,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Add,
                            contentDescription = stringResource(R.string.action_pick_photos),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassIconButton(
                        fill = glassButtonFill,
                        onClick = { viewModel.refreshScan() }
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassIconButton(
                        fill = glassButtonFill,
                        onClick = { showSettings = true }
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Full-bleed scrollable grid behind GlassTopAppBar for true HyperOS 4 progressive blur
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 6.dp,
                    bottom = 120.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item(key = "stats", span = { GridItemSpan(maxLineSpan) }) {
                    StatsCard(
                        stats = state.cumulativeStats,
                        settings = state.settings,
                        onOpenSettings = { showSettings = true },
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                item(key = "tabs", span = { GridItemSpan(maxLineSpan) }) {
                    GlassSegmentedTabRow(
                        tabs = filterLabels,
                        selectedIndex = state.scanFilter.ordinal,
                        onSelect = { index ->
                            val next = ScanFilter.entries[index.coerceIn(0, ScanFilter.entries.lastIndex)]
                            viewModel.setScanFilter(next)
                        },
                        backdrop = backdrop,
                        trackColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                        indicatorColor = MiuixTheme.colorScheme.surfaceContainer,
                        selectedContentColor = MiuixTheme.colorScheme.onSurface,
                        contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    )
                }

                item(key = "toolbar", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (state.cameraOnly) {
                                    MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                                } else {
                                    MiuixTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.setCameraOnly(!state.cameraOnly) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Symbol(
                                        symbol = MiuixIcons.Symbol.Camera1,
                                        contentDescription = null,
                                        tint = if (state.cameraOnly) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.filter_camera_only),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (state.cameraOnly) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }

                            if (photos.isNotEmpty()) {
                                Text(
                                    text = if (state.selectedUris.isNotEmpty()) {
                                        stringResource(
                                            R.string.found_photos_selected,
                                            photos.size,
                                            state.selectedUris.size
                                        )
                                    } else {
                                        stringResource(R.string.found_photos, photos.size)
                                    },
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }

                        if (photos.isNotEmpty()) {
                            val allSelected = state.selectedUris.size >= photos.size
                            Text(
                                text = stringResource(
                                    if (allSelected) R.string.action_deselect_all else R.string.action_select_all
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable {
                                        if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                when {
                    state.isScanning && photos.isEmpty() -> {
                        item(key = "scanning", span = { GridItemSpan(maxLineSpan) }) {
                            ScanningStateSection()
                        }
                    }
                    !hasPermission && photos.isEmpty() -> {
                        item(key = "permission", span = { GridItemSpan(maxLineSpan) }) {
                            PermissionEmptyStateSection(
                                onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                                onPickManually = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }
                    photos.isEmpty() -> {
                        item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                            NoPhotosEmptyStateSection(
                                onPickManually = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }
                    else -> {
                        items(photos, key = { it.uri.toString() }) { photo ->
                            PhotoGridCell(
                                photo = photo,
                                selected = state.selectedUris.contains(photo.uri.toString()),
                                thumbnailCache = viewModel.thumbnailCache,
                                onClick = { viewModel.toggleSelection(photo) }
                            )
                        }
                    }
                }
            }

            // HyperOS 4 Liquid Glass Floating Action Toolbar
            if (state.selectedUris.isNotEmpty()) {
                GlassFloatingToolbar(
                    backdrop = backdrop,
                    cornerRadius = 28.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.selected_count, state.selectedUris.size),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    R.string.selected_original_size,
                                    FormatUtils.formatSize(state.selectedTotalBytes)
                                ),
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                        TextButton(
                            text = stringResource(R.string.action_start_convert),
                            onClick = { viewModel.startConversion() },
                            cornerRadius = 22.dp,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            minHeight = 40.dp,
                            insideMargin = PaddingValues(horizontal = 22.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    SettingsSheet(
        show = showSettings,
        backdrop = backdrop,
        settings = state.settings,
        onSettingsChange = { viewModel.updateSettings(it) },
        onDismiss = { showSettings = false }
    )

    ConversionProgressDialog(
        progress = state.conversionProgress,
        backdrop = backdrop,
        onCancel = { viewModel.cancelConversion() }
    )

    BatchSummaryDialog(
        summary = state.batchSummary,
        backdrop = backdrop,
        onTrashOriginals = { viewModel.requestTrashForSummary() },
        onDismiss = { viewModel.dismissSummary() }
    )
}
