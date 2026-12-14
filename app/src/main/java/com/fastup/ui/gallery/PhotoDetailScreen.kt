package com.fastup.ui.gallery

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fastup.model.PhotoItem
import com.fastup.model.UploadStatus
import com.fastup.ui.theme.*
import com.fastup.ui.viewmodel.MainViewModel
import kotlin.math.abs
import kotlin.math.max

/**
 * Photo detail screen with:
 * - Horizontal swipe (pager) to move between photos in the current view
 * - Tap on the image to toggle fullscreen mode (hides top bar & metadata card)
 * - Pinch-to-zoom on the image in both modes
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PhotoDetailScreen(
    photoId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val photos by viewModel.photos.collectAsState()
    val curationMode by viewModel.curationViewMode.collectAsState()
    var showShareDialog by remember { mutableStateOf(false) }

    // Mirror the gallery's filter so swiping navigates within the same view.
    // Keep the tapped photo visible even if the current filter would exclude it.
    val swipeList = remember(photos, curationMode) {
        val filtered = when (curationMode) {
            "favorites" -> photos.filter { it.isFavorite }
            "curated" -> photos.filter { it.isHero || it.burstGroupId == null }
            else -> photos
        }
        val tapped = photos.find { it.id == photoId }
        if (tapped != null && filtered.none { it.id == photoId }) {
            filtered + tapped
        } else {
            filtered
        }
    }

    val pagerState = rememberPagerState(
        initialPage = max(0, swipeList.indexOfFirst { it.id == photoId }),
        pageCount = { swipeList.size }
    )

    // Keep pager in sync if the photo list changes underneath us (e.g. filter switch)
    LaunchedEffect(swipeList.size) {
        if (pagerState.currentPage >= swipeList.size && swipeList.isNotEmpty()) {
            pagerState.scrollToPage(swipeList.size - 1)
        }
    }

    val currentPhoto = swipeList.getOrNull(pagerState.currentPage)
    var isFullscreen by remember { mutableStateOf(false) }
    var isZoomed by remember { mutableStateOf(false) }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Reset fullscreen/zoom when navigating to a different photo via swipe or re-entry
    LaunchedEffect(pagerState.currentPage) { isZoomed = false }

    if (currentPhoto == null) {
        Box(modifier = Modifier.fillMaxSize().background(Slate900), contentAlignment = Alignment.Center) {
            Text("Photo not found", color = Slate400)
        }
        return
    }

    Scaffold(
        topBar = {
            AnimatedVisibility(visible = !isFullscreen, enter = fadeIn(), exit = fadeOut()) {
                TopAppBar(
                    title = {
                        Text(
                            text = currentPhoto.displayFileName,
                            color = Slate100,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Slate100)
                        }
                    },
                    actions = {
                        Text(
                            text = "${pagerState.currentPage + 1}/${swipeList.size}",
                            color = Slate400,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        IconButton(onClick = { viewModel.toggleFavorite(currentPhoto) }) {
                            Icon(
                                imageVector = if (currentPhoto.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (currentPhoto.isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (currentPhoto.isFavorite) Color(0xFFEF4444) else Slate400
                            )
                        }
                        IconButton(onClick = { showShareDialog = true }) {
                            Icon(Icons.Default.Share, contentDescription = "Share Links & QR", tint = Color(0xFF38BDF8))
                        }
                        IconButton(onClick = { viewModel.retryPhoto(currentPhoto.id) }) {
                            Icon(Icons.Default.Upload, contentDescription = "Upload", tint = Blue500)
                        }
                        if (currentPhoto.burstGroupId != null || currentPhoto.burstCount > 1) {
                            IconButton(onClick = { viewModel.openBurstDrawer(currentPhoto) }) {
                                Icon(Icons.Default.Layers, contentDescription = "View Burst Stack", tint = Color(0xFF38BDF8))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Slate900)
                )
            }
        },
        containerColor = Slate900
    ) { padding ->
        val contentPadding = if (isFullscreen) PaddingValues(0.dp) else padding

        if (isFullscreen) {
            // Fullscreen: pager only, image fills the screen, tap anywhere to exit.
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                PhotoPager(
                    photos = swipeList,
                    pagerState = pagerState,
                    contentScale = ContentScale.Fit,
                    fillMaxSize = true,
                    onTap = { isFullscreen = false },
                    onZoomChanged = { isZoomed = it },
                    modifier = Modifier.fillMaxSize()
                )
                // Position indicator overlay in fullscreen
                AnimatedVisibility(
                    visible = !isZoomed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${swipeList.size}",
                            color = Slate200,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        } else {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        PhotoPager(
                            photos = swipeList,
                            pagerState = pagerState,
                            contentScale = ContentScale.Fit,
                            fillMaxSize = false,
                            onTap = { isFullscreen = true },
                            onZoomChanged = { isZoomed = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PhotoMetadataCard(
                            photo = currentPhoto,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Full Screen Image Preview (swipeable + zoomable)
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                                .background(Color.Black)
                        ) {
                            PhotoPager(
                                photos = swipeList,
                                pagerState = pagerState,
                                contentScale = ContentScale.Fit,
                                fillMaxSize = false,
                                onTap = { isFullscreen = true },
                                onZoomChanged = { isZoomed = it },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    item {
                        PhotoMetadataCard(
                            photo = currentPhoto,
                            viewModel = viewModel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        BurstStackDrawer(
            viewModel = viewModel,
            onPhotoSelect = { /* Already in detail screen */ }
        )

        if (showShareDialog) {
            com.fastup.ui.share.ShareModalDialog(
                title = currentPhoto.fileName,
                targetPhoto = currentPhoto,
                viewModel = viewModel,
                onDismiss = { showShareDialog = false }
            )
        }
    }
}

/**
 * Horizontal pager over [photos] where each page is a zoomable image.
 * While the image is zoomed in, horizontal paging is disabled so pans work;
 * pinching back to scale 1.0 re-enables swiping.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoPager(
    photos: List<PhotoItem>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    contentScale: ContentScale,
    fillMaxSize: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // Track zoom state per page (by photo id) so swiping is locked only while
    // the *current* image is zoomed in.
    var zoomedPageId by remember { mutableStateOf<String?>(null) }

    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        userScrollEnabled = zoomedPageId == null ||
            zoomedPageId != photos.getOrNull(pagerState.currentPage)?.id,
        key = { index -> photos.getOrNull(index)?.id ?: "index_$index" }
    ) { page ->
        val pagePhoto = photos.getOrNull(page) ?: return@HorizontalPager
        ZoomableImage(
            photo = pagePhoto,
            contentScale = contentScale,
            fillMaxSize = fillMaxSize,
            onTap = onTap,
            onZoomChanged = { zoomed ->
                if (zoomed) zoomedPageId = pagePhoto.id
                else if (zoomedPageId == pagePhoto.id) zoomedPageId = null
                onZoomChanged(zoomed)
            }
        )
    }
}

@Composable
private fun ZoomableImage(
    photo: PhotoItem,
    contentScale: ContentScale,
    fillMaxSize: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {    var scale by remember(photo.id) { mutableFloatStateOf(1f) }
    var offset by remember(photo.id) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    // Largest allowed pan for the current scale: keeps part of the image onscreen.
    // At scale 1 the image fills its fit bounds, so no pan is allowed at all.
    fun clampOffset(newScale: Float, rawOffset: Offset): Offset {
        if (newScale <= 1f || viewportSize == androidx.compose.ui.unit.IntSize.Zero) {
            return Offset.Zero
        }
        val maxX = viewportSize.width * (newScale - 1f) / 2f
        val maxY = viewportSize.height * (newScale - 1f) / 2f
        return Offset(
            rawOffset.x.coerceIn(-maxX, maxX),
            rawOffset.y.coerceIn(-maxY, maxY)
        )
    }

    val imageModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
        .onSizeChanged { viewportSize = it }
        .pointerInput(photo.id) {
            detectTapGestures(
                onTap = { onTap() },
                onDoubleTap = {
                    if (scale > 1f) {
                        scale = 1f
                        offset = Offset.Zero
                        onZoomChanged(false)
                    } else {
                        scale = 2.5f
                        offset = Offset.Zero
                        onZoomChanged(true)
                    }
                }
            )
        }
        .pointerInput(photo.id) {
            // Custom transform detection that leaves single-finger drags
            // unconsumed at 1x so the pager can swipe. Only consumes events
            // while actually pinching or zoomed in.
            awaitEachGesture {
                var zoomConsumed = false
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val zoomChange = event.calculateZoom()
                    val panChange = event.calculatePan()
                    if (zoomChange != 1f || zoomConsumed || scale > 1f) {
                        // Two-finger pinch or a pan while zoomed: consume & apply
                        val newScale = (scale * zoomChange).coerceIn(1f, 6f)
                        val newOffset = if (newScale > 1f) {
                            clampOffset(newScale, offset + panChange * newScale)
                        } else {
                            // Zoomed back out to 1x: snap to the original state
                            Offset.Zero
                        }
                        if (newScale == 1f && scale > 1f) onZoomChanged(false)
                        else if (newScale > 1f && scale == 1f) onZoomChanged(true)
                        scale = newScale
                        offset = newOffset
                        zoomConsumed = true
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
                // Pinch ended: if it landed back at 1x, fully reset to original state
                if (scale <= 1f) {
                    scale = 1f
                    offset = Offset.Zero
                    zoomConsumed = false
                }
            }
        }

    AsyncImage(
        // Always load the best available file so zooming never reveals
        // low-res pixels: the full JPEG when a RAW+JPEG pair exists,
        // otherwise the original file. Local files decode fast enough
        // that the lightweight camera preview isn't needed here.
        model = photo.jpegFile ?: photo.localFile,
        contentDescription = photo.fileName,
        contentScale = contentScale,
        modifier = Modifier.fillMaxSize().then(imageModifier)
    )
}

@Composable
fun PhotoMetadataCard(
    photo: com.fastup.model.PhotoItem,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Slate800),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Camera & EXIF Data",
                color = Slate100,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ExifParamItem(label = "Shutter", value = photo.exif.shutterSpeed ?: "--")
                ExifParamItem(label = "Aperture", value = photo.exif.aperture ?: "--")
                ExifParamItem(label = "ISO", value = photo.exif.iso ?: "--")
                ExifParamItem(label = "Focal", value = photo.exif.focalLength ?: "--")
            }

            HorizontalDivider(color = Slate700, thickness = 1.dp)

            photo.exif.lensModel?.let { lens ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Lens", color = Slate400, fontSize = 13.sp)
                    Text(lens, color = Slate100, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Camera", color = Slate400, fontSize = 13.sp)
                Text(photo.exif.cameraModel ?: "Sony ILCE-7M3", color = Slate100, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("File Size", color = Slate400, fontSize = 13.sp)
                Text(
                    String.format("%.2f MB", photo.fileSize.toDouble() / (1024 * 1024)),
                    color = Slate100,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Upload Status", color = Slate400, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        photo.status.name,
                        color = when (photo.status) {
                            UploadStatus.COMPLETED -> Emerald500
                            UploadStatus.UPLOADING -> Blue500
                            UploadStatus.PENDING -> Amber500
                            UploadStatus.FAILED -> Rose500
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    if (photo.status != UploadStatus.UPLOADING) {
                        OutlinedButton(
                            onClick = {
                                viewModel.retryPhoto(photo.id)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp),
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (photo.status == UploadStatus.PENDING) Amber500 else Blue400
                            ),
                            border = BorderStroke(1.dp, if (photo.status == UploadStatus.PENDING) Amber500 else Blue400)
                        ) {
                            Icon(
                                imageVector = if (photo.status == UploadStatus.PENDING) Icons.Default.CloudUpload else Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (photo.status == UploadStatus.PENDING) "Upload Now" else "Retry",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (photo.burstGroupId != null || photo.burstCount > 1) {
                HorizontalDivider(color = Slate700, thickness = 1.dp)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("AI Curation Role", color = Slate400, fontSize = 13.sp)
                    Text(
                        if (photo.isHero) "★ Primary Pick (Hero)" else "Alternate Shot",
                        color = if (photo.isHero) Amber400 else Slate300,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Burst Sequence Size", color = Slate400, fontSize = 13.sp)
                    Text(
                        "${photo.burstCount} shots",
                        color = Slate100,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                photo.qualityScore?.let { score ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Quality / Sharpness", color = Slate400, fontSize = 13.sp)
                        Text(
                            String.format("%.1f", score),
                            color = Slate100,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Button(
                    onClick = { viewModel.openBurstDrawer(photo) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF38BDF8).copy(alpha = 0.15f),
                        contentColor = Color(0xFF7DD3FC)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "View Burst Stack (${photo.burstCount} shots)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }

            HorizontalDivider(color = Slate700, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (photo.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (photo.isFavorite) Color(0xFFEF4444) else Slate400,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Favorite Status", color = Slate400, fontSize = 13.sp)
                }

                Surface(
                    color = if (photo.isFavorite) Color(0x33EF4444) else Color(0x1F94A3B8),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        1.dp,
                        if (photo.isFavorite) Color(0x80EF4444) else Color(0x3394A3B8)
                    ),
                    modifier = Modifier.clickable { viewModel.toggleFavorite(photo) }
                ) {
                    Text(
                        text = if (photo.isFavorite) "❤️ Favorited" else "Add to Favorites",
                        color = if (photo.isFavorite) Color(0xFFEF4444) else Slate300,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            photo.errorMessage?.let { err ->
                Text("Error: $err", color = Rose500, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ExifParamItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = Slate100, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(text = label, color = Slate400, fontSize = 11.sp)
    }
}
