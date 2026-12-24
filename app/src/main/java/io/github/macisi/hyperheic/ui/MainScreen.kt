package io.github.macisi.hyperheic.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.ScanFilter
import io.github.macisi.hyperheic.model.SortOrder
import io.github.macisi.hyperheic.ui.components.BatchSummaryDialog
import io.github.macisi.hyperheic.ui.components.ConversionProgressDialog
import io.github.macisi.hyperheic.ui.components.HyperGlassToast
import io.github.macisi.hyperheic.ui.components.NoPhotosEmptyStateSection
import io.github.macisi.hyperheic.ui.components.PermissionEmptyStateSection
import io.github.macisi.hyperheic.ui.components.PhotoCompareDialog
import io.github.macisi.hyperheic.ui.components.PhotoDetailDialog
import io.github.macisi.hyperheic.ui.components.PhotoGridCell
import io.github.macisi.hyperheic.ui.components.ScanningStateSection
import io.github.macisi.hyperheic.ui.components.SettingsSheet
import io.github.macisi.hyperheic.ui.components.StatsCard
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.icon.symbol.Compress
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var compareItem by remember { mutableStateOf<ItemConversionResult?>(null) }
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

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.startConversion()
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

    // Re-check permissions on initial launch AND whenever returning from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checkPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Tactile feedback on toast arrival
    LaunchedEffect(state.toast?.id) {
        val toast = state.toast ?: return@LaunchedEffect
        val haptic = when (toast.tone) {
            ToastTone.SUCCESS -> HapticFeedbackConstants.CONFIRM
            ToastTone.ERROR -> HapticFeedbackConstants.REJECT
            ToastTone.INFO -> HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(haptic)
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

    fun launchConversionWithOptionalNotifPrompt() {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        val needsNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotifPerm) {
            askedNotificationPermission = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startConversion()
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 540.dp
        val minCellSize = if (isWideScreen) 128.dp else 108.dp
        val horizontalGutter = if (isWideScreen) 24.dp else 16.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    GlassTopAppBar(
                        title = stringResource(R.string.app_name),
                        largeTitle = stringResource(R.string.app_name),
                        subtitle = "",
                        expandable = !isCompactHeight,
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
                    // Full-bleed adaptive grid behind GlassTopAppBar for true HyperOS 4 progressive blur
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = minCellSize),
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(backdrop)
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            start = horizontalGutter,
                            end = horizontalGutter,
                            top = innerPadding.calculateTopPadding() + 6.dp,
                            bottom = 120.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        item(key = "stats", span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                StatsCard(
                                    stats = state.cumulativeStats,
                                    settings = state.settings,
                                    onOpenSettings = { showSettings = true },
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .padding(bottom = 6.dp)
                                )
                            }
                        }

                        item(key = "tabs", span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassSegmentedTabRow(
                                    tabs = filterLabels,
                                    selectedIndex = state.scanFilter.ordinal,
                                    onSelect = { index ->
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        val next = ScanFilter.entries[index.coerceIn(0, ScanFilter.entries.lastIndex)]
                                        viewModel.setScanFilter(next)
                                    },
                                    backdrop = backdrop,
                                    trackColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                                    indicatorColor = MiuixTheme.colorScheme.surfaceContainer,
                                    selectedContentColor = MiuixTheme.colorScheme.onSurface,
                                    contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }

                        item(key = "toolbar", span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    viewModel.setCameraOnly(!state.cameraOnly)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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

                                        val sortBySize = state.settings.sortOrder == SortOrder.SIZE_DESC
                                        Surface(
                                            shape = CircleShape,
                                            color = if (sortBySize) {
                                                MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            } else {
                                                MiuixTheme.colorScheme.surfaceContainer
                                            },
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    viewModel.toggleSortOrder()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Symbol(
                                                    symbol = MiuixIcons.Symbol.Sort1,
                                                    contentDescription = null,
                                                    tint = if (sortBySize) {
                                                        MiuixTheme.colorScheme.primary
                                                    } else {
                                                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                                                    },
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = stringResource(
                                                        if (sortBySize) R.string.sort_size else R.string.sort_date
                                                    ),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (sortBySize) {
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
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                            )
                                        }
                                    }

                                    if (photos.isNotEmpty()) {
                                        val isDeselectingAll = state.selectedUris.isNotEmpty() && state.selectedUris.size >= photos.size
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    if (isDeselectingAll) {
                                                        viewModel.clearSelection()
                                                    } else {
                                                        viewModel.selectAll()
                                                    }
                                                }
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        ) {
                                            Symbol(
                                                symbol = if (isDeselectingAll) MiuixIcons.Symbol.Clear else MiuixIcons.Symbol.SelectAll,
                                                contentDescription = null,
                                                tint = MiuixTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(
                                                    if (isDeselectingAll) {
                                                        R.string.action_deselect_all
                                                    } else {
                                                        R.string.action_select_all
                                                    }
                                                ),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MiuixTheme.colorScheme.primary
                                            )
                                        }
                                    }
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
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        PermissionEmptyStateSection(
                                            onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                                            onPickManually = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier.widthIn(max = 460.dp)
                                        )
                                    }
                                }
                            }
                            photos.isEmpty() -> {
                                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        NoPhotosEmptyStateSection(
                                            onPickManually = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier.widthIn(max = 460.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                items(photos, key = { it.uri.toString() }) { photo ->
                                    PhotoGridCell(
                                        photo = photo,
                                        selected = state.selectedUris.contains(photo.uri.toString()),
                                        thumbnailCache = viewModel.thumbnailCache,
                                        onClick = { viewModel.toggleSelection(photo) },
                                        onLongClick = { viewModel.inspectPhotoDetail(photo) }
                                    )
                                }
                            }
                        }
                    }

                    // HyperOS 4 Liquid Glass Floating Action Toolbar
                    AnimatedVisibility(
                        visible = state.selectedUris.isNotEmpty(),
                        enter = slideInVertically(
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
                            initialOffsetY = { it + 48 }
                        ) + fadeIn(tween(180)),
                        exit = slideOutVertically(
                            animationSpec = tween(180),
                            targetOffsetY = { it + 48 }
                        ) + fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = horizontalGutter, vertical = 14.dp)
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                    ) {
                        GlassFloatingToolbar(
                            backdrop = backdrop,
                            cornerRadius = 28.dp,
                            modifier = Modifier.fillMaxWidth()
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
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        color = MiuixTheme.colorScheme.onSurface
                                    )
                                    val origLabel = stringResource(
                                        R.string.selected_original_size,
                                        FormatUtils.formatSize(state.selectedTotalBytes)
                                    )
                                    val estSave = state.selectedEstimatedSavedBytes
                                    val subLine = if (estSave > 0L) {
                                        "$origLabel · ${stringResource(R.string.selected_estimated_save, FormatUtils.formatSize(estSave))}"
                                    } else {
                                        origLabel
                                    }
                                    Text(
                                        text = subLine,
                                        fontSize = 12.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    )
                                }
                                Button(
                                    onClick = { launchConversionWithOptionalNotifPrompt() },
                                    cornerRadius = 22.dp,
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    minHeight = 40.dp,
                                    insideMargin = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Symbol(
                                            symbol = MiuixIcons.Symbol.Compress,
                                            contentDescription = null,
                                            tint = MiuixTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_start_convert),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MiuixTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HyperGlassToast(
                toast = state.toast,
                backdrop = backdrop,
                onDismiss = { viewModel.dismissToast() },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    SettingsSheet(
        show = showSettings,
        settings = state.settings,
        onSettingsChange = { viewModel.updateSettings(it) },
        onDismiss = { showSettings = false }
    )

    PhotoDetailDialog(
        detail = state.detailPhoto,
        settings = state.settings,
        selected = state.detailPhoto?.let { state.selectedUris.contains(it.photo.uri.toString()) } ?: false,
        thumbnailCache = viewModel.thumbnailCache,
        onToggleSelect = {
            state.detailPhoto?.let { viewModel.toggleSelection(it.photo) }
        },
        onDismiss = { viewModel.dismissPhotoDetail() }
    )

    ConversionProgressDialog(
        progress = state.conversionProgress,
        onCancel = { viewModel.cancelConversion() }
    )

    BatchSummaryDialog(
        summary = state.batchSummary,
        originalHandling = state.settings.originalHandling,
        onTrashOriginals = { viewModel.requestTrashForSummary() },
        onOpenGallery = {
            val first = state.batchSummary?.succeededItems?.firstOrNull()
            val outputUri = first?.outputUri
            if (first != null && outputUri != null) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(outputUri, first.outputMimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                } catch (_: Throwable) {
                }
            }
        },
        onCompareItem = { compareItem = it },
        onDismiss = { viewModel.dismissSummary() }
    )

    PhotoCompareDialog(
        item = compareItem,
        onDismiss = { compareItem = null }
    )
}
