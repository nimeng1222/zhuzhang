package com.zhuzhang.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.AttachmentPickerStrip
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.BentoTopBar
import com.zhuzhang.app.ui.components.FullScreenImageViewerDialog
import com.zhuzhang.app.ui.components.PillStyle
import com.zhuzhang.app.ui.components.categoryAccentColor
import com.zhuzhang.app.ui.components.BentoPillButton
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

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
            BentoTopBar(
                title = if (currentId == 0L) "添加预估待购" else "编辑预估待购",
                subtitle = "只占预算预估，不计入实付",
                onBack = { attemptBack() },
                actions = {
                    if (currentId != 0L && onDelete != null) {
                        BentoPillButton(
                            text = "删除",
                            onClick = { showDeleteConfirm = true },
                            style = PillStyle.Danger,
                            icon = Icons.Rounded.Delete
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoCard(contentPadding = PaddingValues(14.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text("预估预算金额（元）") },
                        prefix = { Text("¥ ", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = p.accent) },
                        textStyle = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = p.textPrimary
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; errorMsg = null },
                        label = { Text("待购物品/项目名（如 嵌入式冰箱 / 全屋定制 / 沙发）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                BentoCard(contentPadding = PaddingValues(14.dp)) {
                    Text("所属大类", color = p.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.categories, key = { it.id }) { cat ->
                            val selected = categoryId == cat.id
                            val accent = categoryAccentColor(cat.iconKey, cat.colorHex)
                            Row(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) accent else p.chipBg)
                                    .clickable { categoryId = cat.id }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) p.accentOn else accent)
                                )
                                Text(
                                    text = cat.name,
                                    color = if (selected) p.accentOn else p.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                BentoCard(contentPadding = PaddingValues(14.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("型号尺寸 / 比价备注 / 预计入手渠道（选填）") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "商品图 / 比价截图 / 尺寸参考（转正式购买时自动带入）",
                        color = p.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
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
                    Text(
                        text = errorMsg!!,
                        color = p.redText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surface)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.accentSoft)
                        .clickable(enabled = !isSaving) { submit(andReturn = false) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("保存", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .weight(0.58f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSaving) p.trackMuted else p.accent)
                        .clickable(enabled = !isSaving) { submit(andReturn = true) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("保存并返回", color = p.accentOn, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                    Text("不保存返回", color = p.red, fontWeight = FontWeight.Bold)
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
                    Text("确认删除", color = p.red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}

/**
 * 待购清单：像系统提醒事项一样，一行一件，只显示物品名称、预计价格、分类和购买状态。
 * 顶部只有「还要买几件 · 预计合计」和分类筛选；参考图、转购买、编辑、删除都在详情里。
 */
@Composable
fun WishlistListScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenItem: (Long) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var filterCategoryId by remember { mutableStateOf<Long?>(null) }

    val allItems = uiState.wishlistItems.filter {
        it.status == WishlistStatus.PLANNED.name || it.status == WishlistStatus.CONVERTED.name
    }
    val usedCategoryIds = allItems.map { it.categoryId }.toSet()
    val filterCategories = uiState.categories.filter { it.id in usedCategoryIds }
    val activeFilter = filterCategoryId?.takeIf { it in usedCategoryIds }
    val visible = if (activeFilter == null) allItems else allItems.filter { it.categoryId == activeFilter }
    val toBuy = visible.filter { it.status == WishlistStatus.PLANNED.name }
    val bought = visible.filter { it.status == WishlistStatus.CONVERTED.name }

    Surface(modifier = Modifier.fillMaxSize(), color = p.canvas) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            BentoTopBar(
                title = "待购清单",
                onBack = onBack,
                actions = {
                    BentoPillButton(text = "添加", onClick = onAdd, icon = Icons.Rounded.Add)
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "还要买 ${toBuy.size} 件 · 预计合计 ${MoneyFormat.formatYuan(toBuy.sumOf { it.estimatedAmountFen })}",
                    color = p.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )

                if (filterCategories.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "all") {
                            WishlistFilterChip(
                                text = "全部",
                                selected = activeFilter == null,
                                onClick = { filterCategoryId = null }
                            )
                        }
                        items(filterCategories, key = { it.id }) { cat ->
                            WishlistFilterChip(
                                text = cat.name,
                                selected = activeFilter == cat.id,
                                onClick = { filterCategoryId = cat.id }
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                }

                when {
                    allItems.isEmpty() -> {
                        Text(
                            text = "还没有待购的东西",
                            color = p.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                        )
                        Text(
                            text = "先记下还没买的大件和预估价，占住预算。",
                            color = p.textMuted,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        BentoPillButton(text = "添加待购", onClick = onAdd, height = 36.dp, fontSize = 13.sp)
                    }

                    visible.isEmpty() -> {
                        Text(
                            text = "这个分类下没有待购项",
                            color = p.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                        )
                    }

                    else -> {
                        if (toBuy.isNotEmpty()) {
                            WishlistRowGroup(rows = toBuy, uiState = uiState, onOpenItem = onOpenItem)
                        }
                        if (bought.isNotEmpty()) {
                            if (toBuy.isNotEmpty()) {
                                Text(
                                    text = "已买",
                                    color = p.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 6.dp)
                                )
                            }
                            WishlistRowGroup(rows = bought, uiState = uiState, onOpenItem = onOpenItem)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WishlistFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) p.accent else p.chipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) p.accentOn else p.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun WishlistRowGroup(
    rows: List<WishlistItemEntity>,
    uiState: MainUiState,
    onOpenItem: (Long) -> Unit
) {
    val p = ZhuZhangTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(p.surface)
    ) {
        rows.forEachIndexed { index, item ->
            WishlistRow(
                item = item,
                categoryName = uiState.categoryById(item.categoryId)?.name ?: "未分类",
                onClick = { onOpenItem(item.id) }
            )
            if (index < rows.lastIndex) {
                HorizontalDivider(color = p.hairline, modifier = Modifier.padding(start = 16.dp))
            }
        }
    }
}

@Composable
private fun WishlistRow(
    item: WishlistItemEntity,
    categoryName: String,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    val isBought = item.status == WishlistStatus.CONVERTED.name
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = item.name,
                color = if (isBought) p.textSecondary else p.textPrimary,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$categoryName · ${if (isBought) "已买" else "待买"}",
                color = if (isBought) p.greenText else p.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Text(
            text = MoneyFormat.formatYuan(item.estimatedAmountFen),
            color = if (isBought) p.textSecondary else p.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * 待购详情：记下实际成交价并标记已买；参考图、转购买、编辑、删除都在这里。
 */
@Composable
fun WishlistDetailScreen(
    itemId: Long,
    uiState: MainUiState,
    attachmentManager: AttachmentManager,
    enableBackHandler: Boolean,
    onBack: () -> Unit,
    onEdit: (WishlistItemEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onConvert: (WishlistItemEntity) -> Unit,
    onMarkBought: (WishlistItemEntity, Long) -> Unit,
    onOpenPayment: (PaymentEntity) -> Unit,
    onOpenProject: (Long) -> Unit
) {
    val p = ZhuZhangTheme.palette
    val item = uiState.wishlistById(itemId)
    var amountText by remember(itemId) {
        mutableStateOf(item?.let { MoneyFormat.fenToEditString(it.estimatedAmountFen) } ?: "")
    }
    var errorMsg by remember(itemId) { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = enableBackHandler) { onBack() }

    if (item == null) {
        LaunchedEffect(itemId) { onBack() }
        return
    }

    val isBought = item.status == WishlistStatus.CONVERTED.name
    val categoryName = uiState.categoryById(item.categoryId)?.name ?: "未分类"
    val attachments = uiState.wishlistAttachmentsMap[item.id].orEmpty()
    val linkedPayment = if (item.convertedType == "PAYMENT") {
        item.convertedTargetId?.let { uiState.paymentById(it) }
    } else {
        null
    }
    val linkedProject = if (item.convertedType == "PROJECT") {
        item.convertedTargetId?.let { uiState.projectById(it) }
    } else {
        null
    }

    Surface(modifier = Modifier.fillMaxSize(), color = p.canvas) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            BentoTopBar(
                title = "待购详情",
                onBack = onBack,
                actions = {
                    BentoPillButton(text = "编辑", onClick = { onEdit(item) }, style = PillStyle.Soft)
                    BentoPillButton(
                        text = "删除",
                        onClick = { showDeleteConfirm = true },
                        style = PillStyle.Danger,
                        icon = Icons.Rounded.Delete
                    )
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = item.name,
                        color = p.textPrimary,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "$categoryName · ${if (isBought) "已买" else "待买"}",
                        color = if (isBought) p.greenText else p.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "预计价格", color = p.textSecondary, fontSize = 13.sp)
                        Text(
                            text = MoneyFormat.formatYuan(item.estimatedAmountFen),
                            color = p.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (item.note.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(text = "备注", color = p.textMuted, fontSize = 12.sp)
                        Text(
                            text = item.note,
                            color = p.textPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                if (!isBought) {
                    BentoCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "记下实际成交价",
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it; errorMsg = null },
                            label = { Text("实际成交价（元）") },
                            prefix = { Text("¥ ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Text(
                            text = "标记已买后，这件会移出待购，并在流水中记一笔实付。",
                            color = p.textMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        if (errorMsg != null) {
                            Text(
                                text = errorMsg!!,
                                color = p.redText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        WishlistPrimaryButton(
                            text = "标记已买",
                            onClick = {
                                val fen = MoneyFormat.parseYuanToFen(amountText)
                                if (fen == null || fen <= 0L) {
                                    errorMsg = "请填写大于 0 的实际成交价"
                                } else {
                                    onMarkBought(item, fen)
                                }
                            }
                        )
                    }
                } else {
                    BentoCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "已买",
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        when {
                            item.convertedType == "PAYMENT" && linkedPayment != null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "实际成交价", color = p.textSecondary, fontSize = 13.sp)
                                    Text(
                                        text = MoneyFormat.formatYuan(linkedPayment.amountFen),
                                        color = p.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "已记入流水 · ${DateFormatters.formatDateCn(linkedPayment.paidAt)} · ${linkedPayment.paymentMethod}",
                                    color = p.textMuted,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                BentoPillButton(
                                    text = "查看记录",
                                    onClick = { onOpenPayment(linkedPayment) },
                                    style = PillStyle.Soft,
                                    height = 34.dp,
                                    fontSize = 13.sp
                                )
                            }

                            item.convertedType == "PAYMENT" -> {
                                Text(
                                    text = "对应的流水记录已删除。",
                                    color = p.textMuted,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                )
                            }

                            item.convertedType == "PROJECT" -> {
                                Text(
                                    text = "已转为分期项目${linkedProject?.project?.name?.let { "「$it」" }.orEmpty()}。",
                                    color = p.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                                if (linkedProject != null) {
                                    Spacer(Modifier.height(10.dp))
                                    BentoPillButton(
                                        text = "查看项目",
                                        onClick = { onOpenProject(linkedProject.project.id) },
                                        style = PillStyle.Soft,
                                        height = 34.dp,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            else -> {
                                Text(
                                    text = "已标记为已买。",
                                    color = p.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "参考图",
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    if (attachments.isEmpty()) {
                        Text(
                            text = "还没有参考图。点右上角「编辑」可以添加比价截图或尺寸图。",
                            color = p.textMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(attachments, key = { _, att -> att.id }) { index, att ->
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, p.border, RoundedCornerShape(12.dp))
                                        .clickable { viewerIndex = index }
                                ) {
                                    AsyncImage(
                                        model = attachmentManager.resolveFile(att.relativePath),
                                        contentDescription = "参考图",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isBought) {
                    BentoCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "转购买",
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "要选付款方式、付款人，或把它转成分期项目时用这里。",
                            color = p.textMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        BentoPillButton(
                            text = "转购买",
                            onClick = { onConvert(item) },
                            style = PillStyle.Soft,
                            height = 34.dp,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    val openIdx = viewerIndex
    if (openIdx != null && attachments.isNotEmpty()) {
        FullScreenImageViewerDialog(
            models = attachments.map { attachmentManager.resolveFile(it.relativePath) },
            initialIndex = openIdx,
            onDismiss = { viewerIndex = null }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除这件待购？") },
            text = {
                Text(
                    if (isBought) "删除后，已记下的流水或项目不受影响。"
                    else "删除后将从待购预估总额中移除。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(item.id)
                }) {
                    Text("确认删除", color = p.red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun WishlistPrimaryButton(
    text: String,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(p.accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = p.accentOn, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
