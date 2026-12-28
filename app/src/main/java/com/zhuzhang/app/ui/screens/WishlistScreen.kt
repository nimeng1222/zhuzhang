package com.zhuzhang.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.AttachmentPickerStrip
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.BentoTopBar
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
