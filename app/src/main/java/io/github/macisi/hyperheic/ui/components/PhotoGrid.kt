package io.github.macisi.hyperheic.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.data.ThumbnailCache
import io.github.macisi.hyperheic.model.PhotoItem
import io.github.macisi.hyperheic.ui.theme.HyperAmber8K
import io.github.macisi.hyperheic.ui.theme.HyperSquircleShape
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PhotoGrid(
    photos: List<PhotoItem>,
    selectedUris: Set<String>,
    isScanning: Boolean,
    hasPermission: Boolean,
    thumbnailCache: ThumbnailCache,
    onToggleSelect: (PhotoItem) -> Unit,
    onRequestPermission: () -> Unit,
    onPickManually: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        isScanning && photos.isEmpty() -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    InfiniteProgressIndicator()
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.scanning_message),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }
        !hasPermission && photos.isEmpty() -> {
            PermissionEmptyState(
                onRequestPermission = onRequestPermission,
                onPickManually = onPickManually,
                modifier = modifier
            )
        }
        photos.isEmpty() -> {
            NoPhotosEmptyState(
                onPickManually = onPickManually,
                modifier = modifier
            )
        }
        else -> {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(photos, key = { it.uri.toString() }) { photo ->
                    PhotoGridCell(
                        photo = photo,
                        selected = selectedUris.contains(photo.uri.toString()),
                        thumbnailCache = thumbnailCache,
                        onClick = { onToggleSelect(photo) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoGridCell(
    photo: PhotoItem,
    selected: Boolean,
    thumbnailCache: ThumbnailCache,
    onClick: () -> Unit
) {
    var bitmap by remember(photo.uri) { mutableStateOf<Bitmap?>(thumbnailCache.getCached(photo.uri)) }
    LaunchedEffect(photo.uri) {
        if (bitmap == null) {
            bitmap = thumbnailCache.loadThumbnail(photo.uri)
        }
    }

    val shape = remember { HyperSquircleShape(14.dp) }
    val borderColor by animateColorAsState(
        targetValue = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent,
        label = "cellBorder"
    )

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = if (selected) 3.dp else 0.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_photo_library),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f),
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.Center)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                    )
                )
        )

        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.16f))
            )
        }

        val badgeColor = when {
            photo.longEdge >= 7000 -> HyperAmber8K
            photo.isOver4K -> MiuixTheme.colorScheme.primary
            else -> Color.Black.copy(alpha = 0.56f)
        }
        Surface(
            shape = HyperSquircleShape(7.dp),
            color = badgeColor,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
        ) {
            Text(
                text = photo.resolutionLabel ?: stringResource(R.string.resolution_unknown),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MiuixTheme.colorScheme.primary else Color.Black.copy(alpha = 0.34f)
                )
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = stringResource(R.string.badge_selected),
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Text(
            text = FormatUtils.formatSize(photo.sizeBytes),
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )

        if (photo.isManualPick) {
            Surface(
                shape = HyperSquircleShape(5.dp),
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.badge_manual),
                    color = Color(0xFF0F172A),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionEmptyState(
    onRequestPermission: () -> Unit,
    onPickManually: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            cornerRadius = 24.dp,
            insideMargin = PaddingValues(24.dp),
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_photo_library),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.empty_permission_title),
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.empty_permission_desc),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                TextButton(
                    text = stringResource(R.string.action_grant_permission),
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    text = stringResource(R.string.action_pick_manually),
                    onClick = onPickManually,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun NoPhotosEmptyState(
    onPickManually: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            cornerRadius = 24.dp,
            insideMargin = PaddingValues(24.dp),
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add_photo),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.empty_no_photos_title),
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_no_photos_desc),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    text = stringResource(R.string.action_pick_manually),
                    onClick = onPickManually,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
