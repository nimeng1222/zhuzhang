package com.zhuzhang.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.AttachmentPickerStrip
import com.zhuzhang.app.ui.components.CategoryGlyph
import com.zhuzhang.app.ui.components.HeroDarkCard
import com.zhuzhang.app.ui.components.SectionHeader
import com.zhuzhang.app.ui.components.StatusPill
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@Composable
fun WishlistScreen(
    uiState: MainUiState,
    onAddWishlist: () -> Unit,
    onEditWishlist: (WishlistItemEntity) -> Unit,
    onConvertWishlist: (WishlistItemEntity) -> Unit,
    onToggleIncludeWishlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    var filterCatId by remember { mutableStateOf<Long?>(null) }

    val filteredPlanned = remember(uiState.plannedWishlistItems, filterCatId) {
        uiState.plannedWishlistItems.filter { filterCatId == null || it.categoryId == filterCatId }
    }
    val convertedItems = remember(uiState.wishlistItems) {
        uiState.wishlistItems.filter { it.status == WishlistStatus.CONVERTED.name }
    }
    val totalPlannedFen = uiState.overview.wishlistPlannedFen
    val includeInBudget = uiState.config.includeWishlistInRemaining

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
            .padding(horizontal = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "预估待购",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = p.textPrimary
                )
                Text(
                    text = "还没买的大件先记预估价，提前守住总预算",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(p.terracottaSoft)
                    .clickable(onClick = onAddWishlist)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(16.dp))
                Text("添待购", style = MaterialTheme.typography.labelMedium, color = p.terracotta)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero summary card
            item(key = "wish_hero") {
                HeroDarkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text("待购预估总额", style = MaterialTheme.typography.bodySmall, color = p.heroMuted)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = MoneyFormat.formatYuan(totalPlannedFen),
                                style = MaterialTheme.typography.headlineLarge,
                                color = p.heroText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("待买项数", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                            Text(
                                text = "${uiState.plannedWishlistItems.size} 项",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = p.plannedSlate
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (includeInBudget) "当前已从总预算剩余中预扣" else "当前仅作参考，未扣减总预算",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.heroMuted
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (includeInBudget) p.terracotta.copy(alpha = 0.28f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                                .border(
                                    1.dp,
                                    if (includeInBudget) p.terracotta else p.heroDivider,
                                    CircleShape
                                )
                                .clickable(onClick = onToggleIncludeWishlist)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (includeInBudget) "计入预算 ✓" else "不计入预算",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.heroText
                            )
                        }
                    }
                }
            }

            // Category filter strip
            item(key = "wish_cat_filter") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "wcat_all") {
                        FilterChip(
                            selected = filterCatId == null,
                            onClick = { filterCatId = null },
                            label = { Text("全部大类") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.terracotta,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items(uiState.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = filterCatId == cat.id,
                            onClick = { filterCatId = if (filterCatId == cat.id) null else cat.id },
                            label = { Text(cat.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.terracotta,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (filteredPlanned.isEmpty()) {
                item(key = "wish_empty") {
                    SurfaceCard(contentPadding = 22) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = p.terracotta)
                            Text("还没有预估待购项", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "比如还没下单的全屋定制、冰箱、洗衣机、沙发、灯具，可以先在这里列个预估价占住预算；决定下单时点「转购买」，一键变成正式项目或单笔支付，不会重复占预算。",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onAddWishlist,
                            colors = ButtonDefaults.buttonColors(containerColor = p.terracotta, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("添加预估待购项", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                items(filteredPlanned, key = { it.id }) { item ->
                    val cat = uiState.categoryById(item.categoryId)
                    val attCount = uiState.wishlistAttachmentsMap[item.id].orEmpty().size
                    SurfaceCard(onClick = { onEditWishlist(item) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CategoryGlyph(
                                    iconKey = cat?.iconKey ?: "category",
                                    colorHex = cat?.colorHex,
                                    sizeDp = 38
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StatusPill(text = cat?.name ?: "未分类", bg = p.chipBg, fg = p.chipFg)
                                        if (attCount > 0) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(p.terracottaSoft)
                                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(Icons.Rounded.Image, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(11.dp))
                                                Text("$attCount", style = MaterialTheme.typography.labelSmall, color = p.terracotta)
                                            }
                                        }
                                        if (item.note.isNotBlank()) {
                                            Text(
                                                text = item.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = p.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.width(8.dp))

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "估 ${MoneyFormat.formatYuan(item.estimatedAmountFen)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = p.plannedSlate
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(p.terracotta)
                                        .clickable { onConvertWishlist(item) }
                                        .padding(horizontal = 11.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "转购买",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (convertedItems.isNotEmpty()) {
                item(key = "wish_conv_hdr") {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "已转入正式记账（${convertedItems.size}）")
                }
                items(convertedItems, key = { "wconv_${it.id}" }) { item ->
                    SurfaceCard(onClick = { onEditWishlist(item) }, contentPadding = 12) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = p.textSecondary)
                                Text(
                                    text = if (item.convertedType == "PROJECT") "已转为分期项目" else "已转为单笔实付",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.paidGreen
                                )
                            }
                            Text(
                                text = "原估 ${MoneyFormat.formatYuan(item.estimatedAmountFen)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WishlistEditorScreen(
    editingItem: WishlistItemEntity? = null,
    uiState: MainUiState,
    attachmentManager: AttachmentManager,
    enableBackHandler: Boolean,
    onBack: () -> Unit,
    onSave: (item: WishlistItemEntity, newUris: List<Uri>, onFinished: (Long?) -> Unit) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onDeleteAttachment: ((AttachmentEntity) -> Unit)? = null
) {
    val p = ZhuZhangTheme.palette
    var currentId by remember { mutableLongStateOf(editingItem?.id ?: 0L) }
    var currentCreatedAt by remember { mutableLongStateOf(editingItem?.createdAt ?: System.currentTimeMillis()) }

    var name by remember { mutableStateOf(editingItem?.name ?: "") }
    var categoryId by remember {
        mutableLongStateOf(editingItem?.categoryId ?: uiState.categories.firstOrNull()?.id ?: 1L)
    }
    var amountText by remember {
        mutableStateOf(editingItem?.estimatedAmountFen?.let { MoneyFormat.fenToEditString(it) } ?: "")
    }
    var note by remember { mutableStateOf(editingItem?.note ?: "") }
    val pendingUris = remember { mutableStateListOf<Uri>() }
    val savedAttachments = if (currentId != 0L) uiState.wishlistAttachmentsMap[currentId].orEmpty() else emptyList()
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun currentSnapshot() = listOf(name.trim(), categoryId.toString(), amountText.trim(), note.trim(), pendingUris.size.toString()).joinToString("|")
    var savedBaseline by remember { mutableStateOf(currentSnapshot()) }
    val hasUnsavedChanges = currentSnapshot() != savedBaseline

    fun attemptBack() {
        if (hasUnsavedChanges) showDiscardConfirm = true else onBack()
    }

    BackHandler(enabled = enableBackHandler) {
        attemptBack()
    }

    fun submit(andReturn: Boolean) {
        if (isSaving) return
        val fen = MoneyFormat.parseYuanToFen(amountText)
        if (name.trim().isEmpty()) {
            errorMsg = "请填写待购物品或项目名称"
            return
        }
        if (fen == null || fen <= 0L) {
            errorMsg = "请填写大于 0 的预估金额"
            return
        }
        val urisCopy = pendingUris.toList()
        isSaving = true
        onSave(
            WishlistItemEntity(
                id = currentId,
                name = name.trim(),
                categoryId = categoryId,
                estimatedAmountFen = fen,
                status = editingItem?.status ?: WishlistStatus.PLANNED.name,
                convertedType = editingItem?.convertedType,
                convertedTargetId = editingItem?.convertedTargetId,
                note = note.trim(),
                createdAt = currentCreatedAt
            ),
            urisCopy
        ) { savedId ->
            isSaving = false
            if (savedId != null) {
                currentId = savedId
                pendingUris.clear()
                savedBaseline = currentSnapshot()
                if (andReturn) onBack()
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = p.canvas) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.navBg)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { attemptBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
                    }
                    Text(
                        text = if (currentId == 0L) "添加预估待购项" else "编辑预估待购项",
                        style = MaterialTheme.typography.titleLarge,
                        color = p.textPrimary
                    )
                }
                if (currentId != 0L && onDelete != null) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = p.overrunRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("删除", color = p.overrunRed)
                    }
                }
            }
            HorizontalDivider(color = p.border)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SurfaceCard(contentPadding = 14) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it; errorMsg = null },
                            label = { Text("预估预算金额（元）") },
                            prefix = { Text("¥ ", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = p.terracotta) },
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = p.textPrimary
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; errorMsg = null },
                            label = { Text("待购物品/项目名（如 嵌入式冰箱 / 全屋定制 / 沙发）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("所属大类", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.categories, key = { it.id }) { cat ->
                                    FilterChip(
                                        selected = categoryId == cat.id,
                                        onClick = { categoryId = cat.id },
                                        label = { Text(cat.name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = p.terracotta,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("型号尺寸 / 比价备注 / 预计入手渠道（选填）") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("商品图 / 比价截图 / 尺寸参考（转正式购买时自动带入）", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                            AttachmentPickerStrip(
                                attachmentManager = attachmentManager,
                                savedAttachments = savedAttachments,
                                pendingUris = pendingUris,
                                onAddUris = { pendingUris.addAll(it) },
                                onDeleteSaved = onDeleteAttachment,
                                onRemovePending = { pendingUris.remove(it) }
                            )
                        }

                        if (errorMsg != null) {
                            Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            HorizontalDivider(color = p.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.navBg)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    enabled = !isSaving,
                    onClick = { submit(andReturn = false) },
                    border = BorderStroke(1.dp, p.terracotta),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.42f)
                        .height(48.dp)
                ) {
                    Text("保存", color = p.terracotta, fontWeight = FontWeight.Bold)
                }
                Button(
                    enabled = !isSaving,
                    onClick = { submit(andReturn = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = p.terracotta, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.58f)
                        .height(48.dp)
                ) {
                    Text("保存并返回", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("不保存并返回？") },
            text = { Text("当前待购项有未保存的填写内容，直接返回将放弃修改。") },
            confirmButton = {
                TextButton(onClick = { showDiscardConfirm = false; onBack() }) {
                    Text("不保存返回", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("继续填写") }
            }
        )
    }

    if (showDeleteConfirm && currentId != 0L && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除该待购项？") },
            text = { Text("删除后将从待购预估总额中移除。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(currentId)
                    onBack()
                }) {
                    Text("确认删除", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}
