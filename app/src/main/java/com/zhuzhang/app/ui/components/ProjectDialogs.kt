package com.zhuzhang.app.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectEditorScreen(
    editingSummary: ProjectSummary? = null,
    uiState: MainUiState,
    attachmentManager: AttachmentManager,
    enableBackHandler: Boolean,
    onBack: (savedProjectId: Long?) -> Unit,
    onSave: (
        project: ProjectEntity,
        tags: List<String>,
        newUris: List<Uri>,
        onFinished: (Long?) -> Unit
    ) -> Unit,
    onDeleteAttachment: ((AttachmentEntity) -> Unit)? = null
) {
    val p = ZhuZhangTheme.palette
    val initialEditing = editingSummary?.project

    var currentProjectId by remember { mutableLongStateOf(initialEditing?.id ?: 0L) }
    var currentCreatedAt by remember { mutableLongStateOf(initialEditing?.createdAt ?: System.currentTimeMillis()) }
    var wasNewlyCreated by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf(initialEditing?.name ?: "") }
    var categoryId by remember {
        mutableLongStateOf(initialEditing?.categoryId ?: uiState.categories.firstOrNull()?.id ?: 1L)
    }
    var contractText by remember {
        mutableStateOf(initialEditing?.contractTotalFen?.let { MoneyFormat.fenToEditString(it) } ?: "")
    }
    var vendorName by remember { mutableStateOf(initialEditing?.vendorName ?: "") }
    var vendorContact by remember { mutableStateOf(initialEditing?.vendorContact ?: "") }
    var vendorPhone by remember { mutableStateOf(initialEditing?.vendorPhone ?: "") }
    var note by remember { mutableStateOf(initialEditing?.note ?: "") }

    val selectedTags = remember {
        mutableStateListOf<String>().apply {
            addAll(editingSummary?.tags?.map { it.name }.orEmpty())
        }
    }
    var newTagInput by remember { mutableStateOf("") }
    val pendingUris = remember { mutableStateListOf<Uri>() }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val liveSavedAttachments = if (currentProjectId != 0L) {
        uiState.projectById(currentProjectId)?.attachments.orEmpty()
    } else {
        emptyList()
    }

    fun currentSnapshot(): String = listOf(
        name.trim(),
        categoryId.toString(),
        contractText.trim(),
        vendorName.trim(),
        vendorContact.trim(),
        vendorPhone.trim(),
        note.trim(),
        selectedTags.sorted().joinToString(","),
        pendingUris.size.toString()
    ).joinToString("|")

    var savedBaseline by remember { mutableStateOf(currentSnapshot()) }
    val hasUnsavedChanges = currentSnapshot() != savedBaseline

    fun leavePage() {
        onBack(if (wasNewlyCreated && currentProjectId != 0L) currentProjectId else null)
    }

    fun attemptBack() {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            leavePage()
        }
    }

    BackHandler(enabled = enableBackHandler) {
        attemptBack()
    }

    fun submit(andReturn: Boolean) {
        if (isSaving) return
        if (name.trim().isEmpty()) {
            errorMsg = "请输入项目名称"
            return
        }
        val contractFen = if (contractText.trim().isEmpty()) {
            null
        } else {
            val parsed = MoneyFormat.parseYuanToFen(contractText)
            if (parsed == null || parsed < 0L) {
                errorMsg = "合同总价格式有误"
                return
            }
            parsed
        }
        val latest = if (currentProjectId != 0L) uiState.projectById(currentProjectId)?.project else null
        val entity = ProjectEntity(
            id = currentProjectId,
            name = name.trim(),
            categoryId = categoryId,
            status = latest?.status ?: initialEditing?.status ?: "ACTIVE",
            contractTotalFen = contractFen,
            vendorName = vendorName.trim(),
            vendorContact = vendorContact.trim(),
            vendorPhone = vendorPhone.trim(),
            note = note.trim(),
            createdAt = currentCreatedAt,
            settledAt = latest?.settledAt ?: initialEditing?.settledAt
        )
        val urisCopy = pendingUris.toList()
        val tagsCopy = selectedTags.toList()
        val creatingNow = currentProjectId == 0L
        isSaving = true
        onSave(entity, tagsCopy, urisCopy) { savedId ->
            isSaving = false
            if (savedId != null) {
                if (creatingNow) wasNewlyCreated = true
                currentProjectId = savedId
                pendingUris.clear()
                savedBaseline = currentSnapshot()
                if (andReturn) {
                    onBack(if (wasNewlyCreated) savedId else null)
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = p.canvas
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Fixed Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.navBg)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { attemptBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = p.textPrimary
                )
            }
            Text(
                text = if (currentProjectId == 0L) "新建组合项目" else "编辑项目信息",
                style = MaterialTheme.typography.titleLarge,
                color = p.textPrimary
            )
        }
        HorizontalDivider(color = p.border)

        // Scrollable Form Content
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
                        value = name,
                        onValueChange = { name = it; errorMsg = null },
                        label = { Text("项目名称（如 全屋窗户 / 装修公司 / 全屋定制）") },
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
                        value = contractText,
                        onValueChange = { contractText = it; errorMsg = null },
                        label = { Text("原合同总价（元，选填；不填则仅按实付/计划汇总）") },
                        prefix = { Text("¥ ", fontWeight = FontWeight.Bold, color = p.terracotta) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("商家与售后信息（选填）", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = vendorName,
                            onValueChange = { vendorName = it },
                            label = { Text("商家/品牌") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = vendorContact,
                            onValueChange = { vendorContact = it },
                            label = { Text("联系人") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    OutlinedTextField(
                        value = vendorPhone,
                        onValueChange = { vendorPhone = it },
                        label = { Text("联系电话（售后一键拨打）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("标签与合同照片（选填）", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTagInput,
                            onValueChange = { newTagInput = it },
                            label = { Text("添加标签（如 阳台 / 主卧）") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = p.terracottaSoft,
                            border = BorderStroke(1.dp, p.terracotta),
                            modifier = Modifier.clickable {
                                val t = newTagInput.trim().removePrefix("#")
                                if (t.isNotEmpty() && !selectedTags.contains(t)) selectedTags.add(t)
                                newTagInput = ""
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "添加", tint = p.terracotta, modifier = Modifier.padding(14.dp))
                        }
                    }
                    val candidateTags = (uiState.tags.map { it.name } + selectedTags).distinct()
                    if (candidateTags.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            candidateTags.forEach { t ->
                                val chosen = selectedTags.contains(t)
                                FilterChip(
                                    selected = chosen,
                                    onClick = { if (chosen) selectedTags.remove(t) else selectedTags.add(t) },
                                    label = { Text("#$t") }
                                )
                            }
                        }
                    }

                    Text("合同 / 报价单照片", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    AttachmentPickerStrip(
                        attachmentManager = attachmentManager,
                        savedAttachments = liveSavedAttachments,
                        pendingUris = pendingUris,
                        onAddUris = { pendingUris.addAll(it) },
                        onDeleteSaved = onDeleteAttachment,
                        onRemovePending = { pendingUris.remove(it) }
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("质保约定 / 备注") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(12.dp))
        }

        // Fixed Bottom Action Bar: 「保存」 + 「保存并返回」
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
                Text(
                    text = "保存并返回",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("不保存并返回？") },
            text = { Text("当前项目有尚未保存的填写内容，直接返回将不会保存。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    leavePage()
                }) {
                    Text("不保存返回", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("继续填写", color = p.textPrimary)
                }
            }
        )
    }
}

@Composable
fun PaymentPlanDialog(
    projectId: Long,
    editingPlan: PaymentPlanEntity? = null,
    onDismiss: () -> Unit,
    onSave: (PaymentPlanEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val p = ZhuZhangTheme.palette
    var title by remember { mutableStateOf(editingPlan?.title ?: "") }
    var amountText by remember { mutableStateOf(editingPlan?.amountFen?.let { MoneyFormat.fenToEditString(it) } ?: "") }
    var condition by remember { mutableStateOf(editingPlan?.triggerCondition ?: "") }
    var dueDate by remember { mutableStateOf(editingPlan?.dueDate) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingPlan == null) "添加待付计划节点" else "编辑待付节点") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("节点名称（如 中期款 / 尾款）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("定金", "中期款", "安装款", "验收尾款")) { preset ->
                        StatusPill(
                            text = preset,
                            bg = p.chipBg,
                            fg = p.chipFg,
                            modifier = Modifier.clickable { title = preset }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("预计应付金额（元）") },
                    prefix = { Text("¥ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = condition,
                    onValueChange = { condition = it },
                    label = { Text("付款触发条件（如 玻璃安装验收后）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = "预计付款日期（选填）",
                    epochMillis = dueDate,
                    onDateSelected = { dueDate = it },
                    onClear = { dueDate = null }
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val fen = MoneyFormat.parseYuanToFen(amountText)
                if (title.trim().isEmpty()) {
                    errorMsg = "请填写节点名称"
                    return@TextButton
                }
                if (fen == null || fen <= 0L) {
                    errorMsg = "请填写有效金额"
                    return@TextButton
                }
                onSave(
                    PaymentPlanEntity(
                        id = editingPlan?.id ?: 0L,
                        projectId = projectId,
                        title = title.trim(),
                        amountFen = fen,
                        triggerCondition = condition.trim(),
                        dueDate = dueDate,
                        status = editingPlan?.status ?: "PENDING",
                        linkedPaymentId = editingPlan?.linkedPaymentId,
                        sortOrder = editingPlan?.sortOrder ?: 0
                    )
                )
                onDismiss()
            }) {
                Text("保存", color = p.terracotta, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (editingPlan != null && onDelete != null) {
                    TextButton(onClick = { onDelete(editingPlan.id); onDismiss() }) {
                        Text("删除", color = p.overrunRed)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

@Composable
fun ConvertWishlistDialog(
    item: WishlistItemEntity,
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onConvertToProject: (name: String, contractFen: Long?, vendor: String) -> Unit,
    onConvertToPayment: (amountFen: Long, method: String, payer: String, vendor: String) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var mode by remember { mutableStateOf("PROJECT") }
    var amountText by remember { mutableStateOf(MoneyFormat.fenToEditString(item.estimatedAmountFen)) }
    var vendor by remember { mutableStateOf("") }
    val methods = uiState.config.paymentMethodList().ifEmpty { listOf("微信支付") }
    val payers = uiState.config.payerList().ifEmpty { listOf("我") }
    var selectedMethod by remember { mutableStateOf(methods.first()) }
    var selectedPayer by remember { mutableStateOf(payers.first()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("买定离手 · ${item.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.chipBg)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("PROJECT" to "转为分期项目", "PAYMENT" to "一次买断记账").forEach { (k, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (mode == k) p.terracotta else Color.Transparent)
                                .clickable { mode = k }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (mode == k) Color.White else p.textSecondary)
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text(if (mode == "PROJECT") "成交合同总价（元，可留空）" else "实际支付金额（元）") },
                    prefix = { Text("¥ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("商家/平台（选填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == "PAYMENT") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(methods) { m ->
                            FilterChip(selected = selectedMethod == m, onClick = { selectedMethod = m }, label = { Text(m) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(payers) { py ->
                            FilterChip(selected = selectedPayer == py, onClick = { selectedPayer = py }, label = { Text(py) })
                        }
                    }
                }
                if (errorMsg != null) Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (mode == "PROJECT") {
                    val fen = if (amountText.isBlank()) null else MoneyFormat.parseYuanToFen(amountText)
                    if (amountText.isNotBlank() && fen == null) {
                        errorMsg = "金额格式有误"
                        return@TextButton
                    }
                    onConvertToProject(item.name, fen, vendor.trim())
                } else {
                    val fen = MoneyFormat.parseYuanToFen(amountText)
                    if (fen == null || fen <= 0L) {
                        errorMsg = "请输入实付金额"
                        return@TextButton
                    }
                    onConvertToPayment(fen, selectedMethod, selectedPayer, vendor.trim())
                }
                onDismiss()
            }) {
                Text("确认转化", color = p.terracotta, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun BatchMergeToProjectDialog(
    selectedCount: Int,
    uiState: MainUiState,
    presetTargetProjectId: Long? = null,
    onDismiss: () -> Unit,
    onMergeToExisting: (projectId: Long, asAddon: Boolean) -> Unit,
    onCreateNewAndMerge: (project: ProjectEntity, asAddon: Boolean) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var createNew by remember { mutableStateOf(presetTargetProjectId == null && uiState.projectSummaries.isEmpty()) }
    var targetProjectId by remember {
        mutableStateOf(presetTargetProjectId ?: uiState.activeProjects.firstOrNull()?.project?.id ?: uiState.projectSummaries.firstOrNull()?.project?.id)
    }
    var newProjName by remember { mutableStateOf("") }
    var newProjCategoryId by remember { mutableLongStateOf(uiState.categories.firstOrNull()?.id ?: 1L) }
    var newProjContractText by remember { mutableStateOf("") }
    var asAddon by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自由组合 · 归并 $selectedCount 笔支出") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (presetTargetProjectId == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.chipBg)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(false to "归入已有项目", true to "打包为新项目").forEach { (isNew, label) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (createNew == isNew) p.terracotta else Color.Transparent)
                                    .clickable { createNew = isNew }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (createNew == isNew) Color.White else p.textSecondary)
                            }
                        }
                    }
                }

                if (!createNew) {
                    if (uiState.projectSummaries.isEmpty()) {
                        Text("暂无已有项目，请切换为“打包为新项目”", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            uiState.projectSummaries.forEach { summary ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { targetProjectId = summary.project.id }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = targetProjectId == summary.project.id,
                                        onClick = { targetProjectId = summary.project.id }
                                    )
                                    Column {
                                        Text(summary.project.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            summary.category?.name ?: "未分类",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = newProjName,
                        onValueChange = { newProjName = it; errorMsg = null },
                        label = { Text("新项目名称（如 窗户 / 全屋灯具）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newProjContractText,
                        onValueChange = { newProjContractText = it },
                        label = { Text("合同总价（元，选填）") },
                        prefix = { Text("¥ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(uiState.categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = newProjCategoryId == cat.id,
                                onClick = { newProjCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                Text("归入后的计账口径", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !asAddon,
                        onClick = { asAddon = false },
                        label = { Text("计入原合同进度") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracottaSoft,
                            selectedLabelColor = p.terracotta
                        )
                    )
                    FilterChip(
                        selected = asAddon,
                        onClick = { asAddon = true },
                        label = { Text("作为合同外增项") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.dueOrangeSoft,
                            selectedLabelColor = p.dueOrange
                        )
                    )
                }

                if (errorMsg != null) Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (createNew) {
                    if (newProjName.trim().isEmpty()) {
                        errorMsg = "请填写新项目名称"
                        return@TextButton
                    }
                    val cFen = if (newProjContractText.isBlank()) null else MoneyFormat.parseYuanToFen(newProjContractText)
                    onCreateNewAndMerge(
                        ProjectEntity(
                            name = newProjName.trim(),
                            categoryId = newProjCategoryId,
                            contractTotalFen = cFen
                        ),
                        asAddon
                    )
                } else {
                    val pid = targetProjectId
                    if (pid == null) {
                        errorMsg = "请选择目标项目"
                        return@TextButton
                    }
                    onMergeToExisting(pid, asAddon)
                }
                onDismiss()
            }) {
                Text("确认组合", color = p.terracotta, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
