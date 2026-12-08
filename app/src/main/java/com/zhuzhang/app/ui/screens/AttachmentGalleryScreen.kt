package com.zhuzhang.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.AttachmentOwnerType
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.GalleryPhotoItem
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@Composable
fun AttachmentGalleryScreen(
    uiState: MainUiState,
    attachmentManager: AttachmentManager,
    enableBackHandler: Boolean,
    onBack: () -> Unit,
    onJumpToOwner: (AttachmentOwnerType, Long) -> Unit,
    onDeleteAttachment: (AttachmentEntity) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var filterTab by remember { mutableIntStateOf(0) } // 0: 全部, 1: 合同报价, 2: 付款凭证, 3: 待购参考
    var query by remember { mutableStateOf("") }
    var openViewerIndex by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = enableBackHandler) {
        onBack()
    }

    val allItems = uiState.galleryItems
    val contractCount = remember(allItems) { allItems.count { it.ownerType == AttachmentOwnerType.PROJECT } }
    val paymentCount = remember(allItems) { allItems.count { it.ownerType == AttachmentOwnerType.PAYMENT } }
    val wishCount = remember(allItems) { allItems.count { it.ownerType == AttachmentOwnerType.WISHLIST } }

    val filtered = remember(allItems, filterTab, query) {
        val q = query.trim().lowercase()
        allItems.filter { item ->
            val matchType = when (filterTab) {
                1 -> item.ownerType == AttachmentOwnerType.PROJECT
                2 -> item.ownerType == AttachmentOwnerType.PAYMENT
                3 -> item.ownerType == AttachmentOwnerType.WISHLIST
                else -> true
            }
            val matchQuery = q.isEmpty() || item.searchText.contains(q)
            matchType && matchQuery
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = p.canvas) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.navBg)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
                }
                Column {
                    Text("凭证图库", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    Text("共 ${allItems.size} 张 · 合同 / 发票收据 / 待购截图集中管理", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
            HorizontalDivider(color = p.border)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))

                // Search bar
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜项目名、商品名、商家名（如 窗户 / 冰箱）", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                // 4 filter pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.chipBg)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        0 to "全部(${allItems.size})",
                        1 to "合同($contractCount)",
                        2 to "凭证($paymentCount)",
                        3 to "待购($wishCount)"
                    )
                    tabs.forEach { (idx, label) ->
                        val sel = filterTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) p.surface else Color.Transparent)
                                .clickable { filterTab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (sel) p.textPrimary else p.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (filtered.isEmpty()) {
                    SurfaceCard(contentPadding = 24) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = p.terracotta)
                            Text("还没有相关凭证照片", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "在「记一笔」「项目信息」或「预估待购」中拍照或从相册上传发票、转账截图、合同页或商品比价图，都会自动汇集到这里，随搜随查。",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        itemsIndexed(filtered, key = { _, it -> it.attachment.id }) { idx, item ->
                            val file = attachmentManager.resolveFile(item.attachment.relativePath)
                            val badgeText = when (item.ownerType) {
                                AttachmentOwnerType.PROJECT -> "合同"
                                AttachmentOwnerType.PAYMENT -> "凭证"
                                AttachmentOwnerType.WISHLIST -> "待购"
                            }
                            val badgeColor = when (item.ownerType) {
                                AttachmentOwnerType.PROJECT -> p.terracotta
                                AttachmentOwnerType.PAYMENT -> p.paidGreen
                                AttachmentOwnerType.WISHLIST -> p.plannedSlate
                            }

                            Box(
                                modifier = Modifier
                                    .aspectRatio(0.88f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                                    .clickable { openViewerIndex = idx }
                            ) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Top-left type badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(badgeColor.copy(alpha = 0.90f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = badgeText,
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // Bottom gradient label
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                            )
                                        )
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val idx = openViewerIndex
    if (idx != null && filtered.isNotEmpty()) {
        GalleryDetailViewerDialog(
            items = filtered,
            initialIndex = idx.coerceIn(0, filtered.lastIndex),
            attachmentManager = attachmentManager,
            onDismiss = { openViewerIndex = null },
            onJumpToOwner = { ownerType, ownerId ->
                openViewerIndex = null
                onJumpToOwner(ownerType, ownerId)
            },
            onDelete = { att ->
                onDeleteAttachment(att)
                if (filtered.size <= 1) openViewerIndex = null
            }
        )
    }
}

@Composable
private fun GalleryDetailViewerDialog(
    items: List<GalleryPhotoItem>,
    initialIndex: Int,
    attachmentManager: AttachmentManager,
    onDismiss: () -> Unit,
    onJumpToOwner: (AttachmentOwnerType, Long) -> Unit,
    onDelete: (AttachmentEntity) -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    val safeIndex = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val current = items.getOrNull(safeIndex) ?: return

    var scale by remember(current.attachment.id) { mutableFloatStateOf(1f) }
    var offset by remember(current.attachment.id) { mutableStateOf(Offset.Zero) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AsyncImage(
                model = attachmentManager.resolveFile(current.attachment.relativePath),
                contentDescription = current.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(current.attachment.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) offset + pan else Offset.Zero
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            // Top overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White)
                }
                Text(
                    text = "${safeIndex + 1} / ${items.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "删除照片", tint = Color(0xFFF06062))
                }
            }

            // Bottom metadata + jump-to-owner bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = current.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = current.subtitle,
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFC85A32))
                            .clickable { onJumpToOwner(current.ownerType, current.ownerId) }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("查看记录", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }

                if (items.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            enabled = safeIndex > 0,
                            onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (safeIndex > 0) 0.22f else 0.08f))
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "上一张", tint = Color.White)
                        }
                        IconButton(
                            enabled = safeIndex < items.lastIndex,
                            onClick = { if (safeIndex < items.lastIndex) currentIndex = safeIndex + 1 },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (safeIndex < items.lastIndex) 0.22f else 0.08f))
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "下一张", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除这张凭证照片？") },
            text = { Text("仅删除照片文件，不会影响账单金额记录。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(current.attachment)
                }) {
                    Text("确认删除", color = Color(0xFFD9383A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}
