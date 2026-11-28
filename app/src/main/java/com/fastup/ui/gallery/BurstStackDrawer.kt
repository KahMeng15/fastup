package com.fastup.ui.gallery

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fastup.model.PhotoItem
import com.fastup.model.ServerStagingPhoto
import com.fastup.ui.theme.*
import com.fastup.ui.viewmodel.MainViewModel

// hellomyphotos Lightbox Burst Stack Palette:
// Active border: #38bdf8 (Sky 400), Active bg: rgba(56, 189, 248, 0.08)
// Hero left accent: #38bdf8 (3dp), Hero badge: #7dd3fc on rgba(56, 189, 248, 0.12)
// Curated / Shown: #4ade80 (Green 400), bg rgba(34, 197, 94, 0.18), border rgba(34, 197, 94, 0.4)
// Hidden: #94a3b8 (Slate 400), bg rgba(148, 163, 184, 0.12), border rgba(148, 163, 184, 0.25)
private val LightboxBg = Color(0xFF060A14)
private val SidebarBg = Color(0xFF0F172A)
private val Sky400 = Color(0xFF38BDF8)
private val Sky300 = Color(0xFF7DD3FC)
private val ActiveCardBg = Color(0x1438BDF8)
private val Green400 = Color(0xFF4ADE80)
private val GreenBg = Color(0x2E22C55E)
private val GreenBorder = Color(0x6622C55E)
private val HiddenBg = Color(0x1F94A3B8)
private val HiddenBorder = Color(0x4094A3B8)

@Composable
fun BurstStackDrawer(
    viewModel: MainViewModel,
    onPhotoSelect: ((String) -> Unit)? = null
) {
    val selectedBurstGroupId by viewModel.selectedBurstGroupId.collectAsState()
    val alternates by viewModel.burstAlternates.collectAsState()
    val isLoading by viewModel.isLoadingBurstAlternates.collectAsState()
    val allPhotos by viewModel.photos.collectAsState()

    if (selectedBurstGroupId == null) return

    // Track currently previewed photo in the stack (default to hero or first item)
    var activePhotoId by remember(selectedBurstGroupId) { mutableStateOf<String?>(null) }

    LaunchedEffect(alternates) {
        if (alternates.isNotEmpty() && alternates.none { it.id == activePhotoId }) {
            activePhotoId = alternates.firstOrNull { it.isHero }?.id ?: alternates.first().id
        }
    }

    val activeIndex = alternates.indexOfFirst { it.id == activePhotoId }.let { if (it >= 0) it else 0 }
    val activeAlt = alternates.getOrNull(activeIndex)

    fun findLocalPhoto(alt: ServerStagingPhoto): PhotoItem? {
        return allPhotos.find {
            it.serverMediaId == alt.id ||
                it.id == alt.id ||
                it.fileName == alt.fileName ||
                it.fileName.substringBeforeLast(".") == alt.fileName.substringBeforeLast(".")
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    Dialog(
        onDismissRequest = { viewModel.closeBurstDrawer() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LightboxBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            ) {
                if (isLandscape) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left: Active Photo Lightbox Preview
                        Box(
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                        ) {
                            BurstPreviewStage(
                                alt = activeAlt,
                                index = activeIndex + 1,
                                total = alternates.size,
                                localPhoto = activeAlt?.let { findLocalPhoto(it) },
                                isLoading = isLoading,
                                onPrev = if (activeIndex > 0) {
                                    { activePhotoId = alternates[activeIndex - 1].id }
                                } else null,
                                onNext = if (activeIndex < alternates.lastIndex) {
                                    { activePhotoId = alternates[activeIndex + 1].id }
                                } else null,
                                onOpenDetail = if (activeAlt != null && onPhotoSelect != null) {
                                    {
                                        findLocalPhoto(activeAlt)?.let { local ->
                                            viewModel.closeBurstDrawer()
                                            onPhotoSelect(local.id)
                                        }
                                    }
                                } else null,
                                onToggleFavorite = if (activeAlt != null) {
                                    {
                                        val local = findLocalPhoto(activeAlt)
                                        if (local != null) viewModel.toggleFavorite(local)
                                        else viewModel.toggleFavorite(activeAlt.id, explicitFavorite = !activeAlt.isFavorite)
                                    }
                                } else null
                            )
                        }

                        // Right: Burst Sidebar (hellomyphotos style)
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(Color.White.copy(alpha = 0.1f))
                        )
                        BurstSidebarPanel(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            alternates = alternates,
                            activePhotoId = activeAlt?.id,
                            isLoading = isLoading,
                            findLocalPhoto = ::findLocalPhoto,
                            onSelectCard = { alt -> activePhotoId = alt.id },
                            onSetHero = { alt -> viewModel.setHeroPhoto(alt.id) },
                            onToggleVisibility = { alt -> viewModel.togglePhotoVisibility(alt.id, alt.isHero) },
                            onClose = { viewModel.closeBurstDrawer() }
                        )
                    }
                } else {
                    // Portrait: Top Lightbox Preview + Bottom Burst Stack Sidebar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.95f)
                    ) {
                        BurstPreviewStage(
                            alt = activeAlt,
                            index = activeIndex + 1,
                            total = alternates.size,
                            localPhoto = activeAlt?.let { findLocalPhoto(it) },
                            isLoading = isLoading,
                            onPrev = if (activeIndex > 0) {
                                { activePhotoId = alternates[activeIndex - 1].id }
                            } else null,
                            onNext = if (activeIndex < alternates.lastIndex) {
                                { activePhotoId = alternates[activeIndex + 1].id }
                            } else null,
                            onOpenDetail = if (activeAlt != null && onPhotoSelect != null) {
                                {
                                    findLocalPhoto(activeAlt)?.let { local ->
                                        viewModel.closeBurstDrawer()
                                        onPhotoSelect(local.id)
                                    }
                                }
                            } else null,
                            onToggleFavorite = if (activeAlt != null) {
                                {
                                    val local = findLocalPhoto(activeAlt)
                                    if (local != null) viewModel.toggleFavorite(local)
                                    else viewModel.toggleFavorite(activeAlt.id, explicitFavorite = !activeAlt.isFavorite)
                                }
                            } else null
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.1f))
                    )

                    BurstSidebarPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.05f),
                        alternates = alternates,
                        activePhotoId = activeAlt?.id,
                        isLoading = isLoading,
                        findLocalPhoto = ::findLocalPhoto,
                        onSelectCard = { alt -> activePhotoId = alt.id },
                        onSetHero = { alt -> viewModel.setHeroPhoto(alt.id) },
                        onToggleVisibility = { alt -> viewModel.togglePhotoVisibility(alt.id, alt.isHero) },
                        onClose = { viewModel.closeBurstDrawer() }
                    )
                }
            }
        }
    }
}

@Composable
private fun BurstPreviewStage(
    alt: ServerStagingPhoto?,
    index: Int,
    total: Int,
    localPhoto: PhotoItem?,
    isLoading: Boolean,
    onPrev: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onOpenDetail: (() -> Unit)?,
    onToggleFavorite: (() -> Unit)?
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading && alt == null) {
            CircularProgressIndicator(color = Sky400, strokeWidth = 2.dp)
        } else if (alt != null && localPhoto != null) {
            AsyncImage(
                model = localPhoto.displayFile,
                contentDescription = alt.fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .let { mod ->
                        if (onOpenDetail != null) mod.clickable(onClick = onOpenDetail) else mod
                    }
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = Slate600,
                    modifier = Modifier.size(48.dp)
                )
                if (alt != null) {
                    Text(alt.fileName, color = Slate400, fontSize = 12.sp)
                }
            }
        }

        // Top-left index & hero/curated indicator (hellomyphotos style)
        if (alt != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = "#$index / $total",
                        color = Slate200,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (alt.isHero) {
                    Surface(
                        color = Sky400.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Sky400.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = Amber400,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Primary Pick",
                                color = Sky300,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Top-right favorite toggle in preview stage
            if (onToggleFavorite != null) {
                val isPreviewFav = alt.isFavorite || (localPhoto?.isFavorite == true)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = if (isPreviewFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isPreviewFav) "Remove from favorites" else "Add to favorites",
                        tint = if (isPreviewFav) Color(0xFFEF4444) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Bottom filename overlay + open full details button
        if (alt != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = alt.fileName,
                    color = Slate200,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onOpenDetail != null && localPhoto != null) {
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clickable(onClick = onOpenDetail)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Details",
                                tint = Slate200,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Details",
                                color = Slate200,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Left / Right Stack Navigation Arrows
        if (onPrev != null) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous in stack",
                    tint = Slate100
                )
            }
        }
        if (onNext != null) {
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next in stack",
                    tint = Slate100
                )
            }
        }
    }
}

@Composable
private fun BurstSidebarPanel(
    modifier: Modifier,
    alternates: List<ServerStagingPhoto>,
    activePhotoId: String?,
    isLoading: Boolean,
    findLocalPhoto: (ServerStagingPhoto) -> PhotoItem?,
    onSelectCard: (ServerStagingPhoto) -> Unit,
    onSetHero: (ServerStagingPhoto) -> Unit,
    onToggleVisibility: (ServerStagingPhoto) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = modifier
            .background(SidebarBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // .burst-sidebar-header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = Sky400,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Burst Stack",
                        color = Color(0xFFF8FAFC),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${alternates.size} photos in sequence",
                    color = Slate400,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close Stack View",
                    tint = Slate400,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.1f))
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Sky400, strokeWidth = 2.dp)
            }
        } else if (alternates.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text("No burst alternates found", color = Slate400, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(alternates, key = { _, alt -> alt.id }) { index, alt ->
                    val localPhoto = findLocalPhoto(alt)
                    BurstStackItemCard(
                        alt = alt,
                        index = index + 1,
                        isActive = alt.id == activePhotoId,
                        localPhoto = localPhoto,
                        onSelect = { onSelectCard(alt) },
                        onSetHero = { onSetHero(alt) },
                        onToggleVisibility = { onToggleVisibility(alt) }
                    )
                }
            }
        }
    }
}

@Composable
fun BurstStackItemCard(
    alt: ServerStagingPhoto,
    index: Int,
    isActive: Boolean,
    localPhoto: PhotoItem?,
    onSelect: () -> Unit,
    onSetHero: () -> Unit,
    onToggleVisibility: () -> Unit
) {
    val isHero = alt.isHero

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) ActiveCardBg else Color.White.copy(alpha = 0.04f))
            .border(
                width = 1.dp,
                color = if (isActive) Sky400 else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp)
            )
            .drawBehind {
                // .burst-stack-card.is-hero -> border-left: 3px solid #38bdf8
                if (isHero) {
                    drawRect(
                        color = Sky400,
                        topLeft = Offset.Zero,
                        size = Size(3.dp.toPx(), size.height)
                    )
                }
            }
            .clickable(onClick = onSelect)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // .burst-stack-thumb-btn (68x68)
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black)
        ) {
            if (localPhoto != null) {
                AsyncImage(
                    model = localPhoto.displayFile,
                    contentDescription = alt.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = Slate600,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // .burst-stack-index (#1, #2...)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(2.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "#$index",
                    color = Slate300,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // .card-active-pill
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .background(Sky400, RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "Active",
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // .burst-stack-details
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = alt.fileName,
                    color = Slate200,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (alt.qualityScore != null) {
                    Text(
                        text = String.format("%.1f", alt.qualityScore),
                        color = Slate400,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            // .burst-stack-actions-row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // .visibility-toggle-btn (Curated / Hidden)
                Surface(
                    color = if (isHero) GreenBg else HiddenBg,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isHero) GreenBorder else HiddenBorder
                    ),
                    modifier = Modifier.clickable(onClick = onToggleVisibility)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isHero) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = if (isHero) Green400 else Slate400,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isHero) "Curated" else "Hidden",
                            color = if (isHero) Green400 else Slate400,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // .btn-hero ("Set Best" if not hero, or "Primary Pick" indicator)
                if (!isHero) {
                    Surface(
                        color = Sky400.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = Sky400.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.clickable(onClick = onSetHero)
                    ) {
                        Text(
                            text = "Set Best",
                            color = Sky300,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Amber400,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Best",
                            color = Amber400,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
