package com.zhuzhang.app.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

data class RecordScreenRequest(
    val editingPayment: PaymentEntity? = null,
    val presetProjectId: Long? = null,
    val presetType: PaymentType? = null,
    val presetVendorName: String? = null,
    val fulfillingPlan: PaymentPlanEntity? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickRecordScreen(
    request: RecordScreenRequest,
    uiState: MainUiState,
    attachmentManager: AttachmentManager,
    newlyCreatedProjectId: Long?,
    onConsumeNewlyCreatedProjectId: () -> Unit,
    enableBackHandler: Boolean,
    onBack: () -> Unit,
    onSave: (
        payment: PaymentEntity,
        tagNames: List<String>,
        newUris: List<Uri>,
        fulfillingPlanId: Long?,
        onFinished: (Long?) -> Unit
    ) -> Unit,
    onDeletePayment: ((Long) -> Unit)? = null,
    onDeleteSavedAttachment: ((AttachmentEntity) -> Unit)? = null,
    onQuickCreateProject: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    val initialEditing = request.editingPayment
    val initialPlan = request.fulfillingPlan

    var currentPaymentId by remember { mutableLongStateOf(initialEditing?.id ?: 0L) }
    var currentCreatedAt by remember { mutableLongStateOf(initialEditing?.createdAt ?: System.currentTimeMillis()) }
    var remainingPlanId by remember { mutableStateOf(initialPlan?.id) }

    val initialProjectId = initialEditing?.projectId ?: initialPlan?.projectId ?: request.presetProjectId
    val initialType = initialEditing?.paymentTypeEnum()
        ?: request.presetType
        ?: if (initialPlan != null || initialProjectId != null) PaymentType.CONTRACT else PaymentType.LOOSE

    var selectedType by remember { mutableStateOf(initialType) }
    var selectedProjectId by remember { mutableStateOf(initialProjectId) }

    val defaultCatId = initialEditing?.categoryId
        ?: selectedProjectId?.let { uiState.projectById(it)?.project?.categoryId }
        ?: uiState.categories.firstOrNull()?.id ?: 1L
    var selectedCategoryId by remember { mutableLongStateOf(defaultCatId) }

    var amountText by remember {
        mutableStateOf(
            when {
                initialEditing != null -> MoneyFormat.fenToEditString(initialEditing.amountFen)
                initialPlan != null -> MoneyFormat.fenToEditString(initialPlan.amountFen)
                else -> ""
            }
        )
    }
    var stageLabel by remember {
        mutableStateOf(
            when {
                initialEditing != null -> initialEditing.stageLabel
                initialPlan != null -> initialPlan.title
                else -> ""
            }
        )
    }
    var paidAt by remember { mutableLongStateOf(initialEditing?.paidAt ?: System.currentTimeMillis()) }

    val methods = uiState.config.paymentMethodList().ifEmpty { listOf("微信支付", "支付宝", "银行卡") }
    val payers = uiState.config.payerList().ifEmpty { listOf("我", "伴侣") }

    var selectedMethod by remember { mutableStateOf(initialEditing?.paymentMethod?.ifBlank { methods.first() } ?: methods.first()) }
    var selectedPayer by remember { mutableStateOf(initialEditing?.payer?.ifBlank { payers.first() } ?: payers.first()) }
    var vendorName by remember {
        mutableStateOf(
            initialEditing?.vendorName
                ?: request.presetVendorName
                ?: initialProjectId?.let { uiState.projectById(it)?.project?.vendorName }
                ?: ""
        )
    }
    var note by remember { mutableStateOf(initialEditing?.note ?: initialPlan?.triggerCondition ?: "") }
    var affectsContract by remember {
        mutableStateOf(
            initialEditing?.affectsContract ?: (initialType != PaymentType.ADDON)
        )
    }
    var isDeposit by remember { mutableStateOf(initialEditing?.isDeposit ?: false) }

    val existingTags = initialEditing?.let { uiState.paymentTagsMap[it.id].orEmpty().map { t -> t.name } } ?: emptyList()
    val selectedTags = remember { mutableStateListOf<String>().apply { addAll(existingTags) } }
    var newTagInput by remember { mutableStateOf("") }

    val savedAttachments = if (currentPaymentId != 0L) {
        uiState.paymentAttachmentsMap[currentPaymentId].orEmpty()
    } else {
        emptyList()
    }
    val pendingUris = remember { mutableStateListOf<Uri>() }

    var showMoreFields by remember {
        mutableStateOf(initialEditing != null || vendorName.isNotBlank() || note.isNotBlank() || selectedTags.isNotEmpty())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Auto-select newly created project when returning from "+ 新建项目"
    LaunchedEffect(newlyCreatedProjectId, uiState.projectSummaries) {
        if (newlyCreatedProjectId != null) {
            val created = uiState.projectById(newlyCreatedProjectId)
            if (created != null) {
                if (selectedType == PaymentType.LOOSE) {
                    selectedType = PaymentType.CONTRACT
                    affectsContract = true
                }
                selectedProjectId = created.project.id
                selectedCategoryId = created.project.categoryId
                if (vendorName.isBlank()) vendorName = created.project.vendorName
                onConsumeNewlyCreatedProjectId()
            }
        }
    }

    // Track unsaved changes cleanly by comparing against last saved/initial snapshot
    fun currentSnapshot(): String = listOf(
        selectedType.name,
        selectedProjectId?.toString().orEmpty(),
        selectedCategoryId.toString(),
        amountText.trim(),
        stageLabel.trim(),
        paidAt.toString(),
        selectedMethod,
        selectedPayer,
        vendorName.trim(),
        note.trim(),
        affectsContract.toString(),
        isDeposit.toString(),
        selectedTags.sorted().joinToString(","),
        pendingUris.size.toString()
    ).joinToString("|")

    var savedBaseline by remember { mutableStateOf(currentSnapshot()) }
    val hasUnsavedChanges = currentSnapshot() != savedBaseline

    fun attemptBack() {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = enableBackHandler) {
        attemptBack()
    }

    fun submit(andReturn: Boolean) {
        if (isSaving) return
        val fen = MoneyFormat.parseYuanToFen(amountText)
        if (fen == null || fen <= 0L) {
            errorMsg = "请输入大于 0 的有效金额"
            return
        }
        if ((selectedType == PaymentType.CONTRACT || selectedType == PaymentType.ADDON) && selectedProjectId == null) {
            errorMsg = "请先选择一个所属项目（或切换为“零星单笔”）"
            return
        }
        val finalStage = stageLabel.trim().ifBlank {
            when (selectedType) {
                PaymentType.CONTRACT -> "分期付款"
                PaymentType.ADDON -> "合同增项"
                PaymentType.REFUND -> "退款"
                PaymentType.LOOSE -> "零星支出"
            }
        }
        val entity = PaymentEntity(
            id = currentPaymentId,
            projectId = if (selectedType == PaymentType.LOOSE) null else selectedProjectId,
            categoryId = selectedProjectId?.let { uiState.projectById(it)?.project?.categoryId } ?: selectedCategoryId,
            type = selectedType.name,
            stageLabel = finalStage,
            amountFen = fen,
            affectsContract = when (selectedType) {
                PaymentType.CONTRACT -> true
                PaymentType.ADDON -> false
                PaymentType.REFUND -> affectsContract
                PaymentType.LOOSE -> false
            },
            paidAt = paidAt,
            paymentMethod = selectedMethod,
            payer = selectedPayer,
            vendorName = vendorName.trim(),
            note = note.trim(),
            createdAt = currentCreatedAt,
            isDeposit = if (selectedType == PaymentType.REFUND) false else isDeposit,
            depositRefunded = initialEditing?.depositRefunded ?: false,
            depositRefundPaymentId = initialEditing?.depositRefundPaymentId
        )
        val urisCopy = pendingUris.toList()
        val tagsCopy = selectedTags.toList()
        val planIdToFulfill = remainingPlanId
        isSaving = true
        onSave(entity, tagsCopy, urisCopy, planIdToFulfill) { savedId ->
            isSaving = false
            if (savedId != null) {
                currentPaymentId = savedId
                remainingPlanId = null
                stageLabel = finalStage
                pendingUris.clear()
                savedBaseline = currentSnapshot()
                if (andReturn) {
                    onBack()
                }
            }
        }
    }

    val stageSuggestions = when {
        isDeposit && selectedType != PaymentType.REFUND -> listOf("物业装修押金", "垃圾清运押金", "样板/借用押金", "可退定金")
        selectedType == PaymentType.CONTRACT -> listOf("定金", "预付款", "首期款", "中期款", "尾款", "全款")
        selectedType == PaymentType.ADDON -> listOf("水电增项", "泥木增项", "加项费用", "材料补差")
        selectedType == PaymentType.REFUND -> listOf("退货退款", "退押金", "退余料", "返现/国补")
        else -> listOf("五金辅料", "灯具开关", "日用杂项", "运费/搬楼", "全款购买")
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = { attemptBack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = p.textPrimary
                    )
                }
                Text(
                    text = when {
                        initialPlan != null && currentPaymentId == 0L -> "确认待付 · ${initialPlan.title}"
                        currentPaymentId != 0L -> "编辑支付记录"
                        else -> "记一笔装修花费"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
            }
            if (currentPaymentId != 0L && onDeletePayment != null) {
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = p.overrunRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("删除", color = p.overrunRed)
                }
            }
        }
        HorizontalDivider(color = p.border)

        // Scrollable Form Content (no swipe-to-dismiss interference!)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Type segmented selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.chipBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val types = listOf(
                    PaymentType.CONTRACT to "项目分期",
                    PaymentType.LOOSE to "零星单笔",
                    PaymentType.ADDON to "合同增项",
                    PaymentType.REFUND to "退款"
                )
                types.forEach { (type, label) ->
                    val selected = selectedType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) p.terracotta else Color.Transparent)
                            .clickable {
                                selectedType = type
                                if (type == PaymentType.LOOSE) {
                                    selectedProjectId = null
                                } else if (selectedProjectId == null && type != PaymentType.REFUND) {
                                    val firstProj = uiState.activeProjects.firstOrNull()?.project
                                    if (firstProj != null) {
                                        selectedProjectId = firstProj.id
                                        selectedCategoryId = firstProj.categoryId
                                        if (vendorName.isBlank()) vendorName = firstProj.vendorName
                                    }
                                }
                                affectsContract = (type != PaymentType.ADDON)
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else p.textSecondary
                        )
                    }
                }
            }

            // Amount Card
            SurfaceCard(contentPadding = 14) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text(if (selectedType == PaymentType.REFUND) "退款金额（元，冲减已付）" else "实付金额（元）") },
                    prefix = {
                        Text(
                            "¥ ",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = if (selectedType == PaymentType.REFUND) p.paidGreen else p.terracotta
                        )
                    },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = p.textPrimary
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Project & Stage Card
            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (selectedType != PaymentType.LOOSE) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedType == PaymentType.REFUND) "关联项目（可选，不选则为零星退款）" else "所属组合项目",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = p.textSecondary
                                )
                                Text(
                                    text = "+ 新建项目",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = p.terracotta,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(p.terracottaSoft)
                                        .clickable(onClick = onQuickCreateProject)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (uiState.projectSummaries.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = p.terracottaSoft,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onQuickCreateProject)
                                ) {
                                    Text(
                                        text = "还没有项目，点这里去新建（如“全屋窗户”“装修公司”），建完自动回到本页并保留已填内容",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = p.terracotta,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (selectedType == PaymentType.REFUND) {
                                        item(key = "proj_none") {
                                            FilterChip(
                                                selected = selectedProjectId == null,
                                                onClick = { selectedProjectId = null },
                                                label = { Text("零星退款") }
                                            )
                                        }
                                    }
                                    items(uiState.projectSummaries, key = { it.project.id }) { summary ->
                                        val isSel = selectedProjectId == summary.project.id
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                selectedProjectId = summary.project.id
                                                selectedCategoryId = summary.project.categoryId
                                                if (vendorName.isBlank()) vendorName = summary.project.vendorName
                                            },
                                            label = { Text(summary.project.name) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = p.terracotta,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }

                            if (selectedType == PaymentType.ADDON) {
                                Text(
                                    text = "提示：合同外增项会计入实际总花费，不会错误扣减原合同的待付尾款。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.dueOrange
                                )
                            } else if (selectedType == PaymentType.REFUND && selectedProjectId != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "此退款冲减原合同已付进度",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = p.textSecondary
                                    )
                                    Switch(checked = affectsContract, onCheckedChange = { affectsContract = it })
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = stageLabel,
                            onValueChange = { stageLabel = it },
                            label = {
                                Text(
                                    if (selectedType == PaymentType.LOOSE) "款项名称（如 潜水艇角阀/地漏）"
                                    else "款项节点（如 定金 / 中期款 / 尾款）"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(stageSuggestions) { suggestion ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (stageLabel == suggestion) p.terracottaSoft else p.chipBg)
                                        .border(
                                            1.dp,
                                            if (stageLabel == suggestion) p.terracotta else p.border,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { stageLabel = suggestion }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (stageLabel == suggestion) p.terracotta else p.chipFg
                                    )
                                }
                            }
                        }
                    }

                    if (selectedProjectId == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("所属大类", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.categories, key = { it.id }) { cat ->
                                    FilterChip(
                                        selected = selectedCategoryId == cat.id,
                                        onClick = { selectedCategoryId = cat.id },
                                        label = { Text(cat.name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = p.terracotta,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    DatePickerField(
                        label = "付款日期",
                        epochMillis = paidAt,
                        onDateSelected = { paidAt = it }
                    )

                    if (selectedType != PaymentType.REFUND) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDeposit) p.dueOrangeSoft else p.chipBg)
                                .clickable { isDeposit = !isDeposit }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "标记为待退押金 / 可退定金",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isDeposit) p.dueOrange else p.textPrimary
                                )
                                Text(
                                    text = "如物业装修押金、样板押金；退回前首页提醒，退回后一键冲减",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.textMuted
                                )
                            }
                            Switch(checked = isDeposit, onCheckedChange = { isDeposit = it })
                        }
                    }

                    // Merchant / Store selector right in the primary card so same-store loose expenses are 1-tap!
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = vendorName,
                            onValueChange = { vendorName = it },
                            label = {
                                Text(
                                    if (selectedType == PaymentType.LOOSE) "购买商家 / 店铺（同店自动归组，选填）"
                                    else "商家 / 收款方（选填）"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (uiState.allVendorNames.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(uiState.allVendorNames, key = { "qv_$it" }) { existingVendor ->
                                    val chosen = vendorName.trim() == existingVendor
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (chosen) p.terracottaSoft else p.chipBg)
                                            .border(
                                                1.dp,
                                                if (chosen) p.terracotta else p.border,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { vendorName = existingVendor }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = existingVendor,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (chosen) p.terracotta else p.chipFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Attachments Card
            SurfaceCard(contentPadding = 14) {
                Text("凭证照片（发票 / 收据 / 转账截图）", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                Spacer(Modifier.height(8.dp))
                AttachmentPickerStrip(
                    attachmentManager = attachmentManager,
                    savedAttachments = savedAttachments,
                    pendingUris = pendingUris,
                    onAddUris = { pendingUris.addAll(it) },
                    onDeleteSaved = onDeleteSavedAttachment,
                    onRemovePending = { pendingUris.remove(it) }
                )
            }

            // Extra Metadata Card
            SurfaceCard(contentPadding = 14) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showMoreFields = !showMoreFields }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "付款方式 · 付款人 · 标签 · 备注（选填）",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textSecondary
                    )
                    Icon(
                        imageVector = if (showMoreFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = p.textSecondary
                    )
                }

                if (showMoreFields) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("付款方式", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            methods.forEach { method ->
                                FilterChip(
                                    selected = selectedMethod == method,
                                    onClick = { selectedMethod = method },
                                    label = { Text(method) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = p.terracottaSoft,
                                        selectedLabelColor = p.terracotta
                                    )
                                )
                            }
                        }

                        Text("付款人", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            payers.forEach { payer ->
                                FilterChip(
                                    selected = selectedPayer == payer,
                                    onClick = { selectedPayer = payer },
                                    label = { Text(payer) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = p.terracottaSoft,
                                        selectedLabelColor = p.terracotta
                                    )
                                )
                            }
                        }

                        Text("自由标签", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newTagInput,
                                onValueChange = { newTagInput = it },
                                label = { Text("新增标签（如 客厅 / 国补）") },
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
                                    if (t.isNotEmpty() && !selectedTags.contains(t)) {
                                        selectedTags.add(t)
                                    }
                                    newTagInput = ""
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "添加标签",
                                    tint = p.terracotta,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        val allCandidateTags = (uiState.tags.map { it.name } + selectedTags).distinct()
                        if (allCandidateTags.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allCandidateTags.forEach { tagName ->
                                    val isChosen = selectedTags.contains(tagName)
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            if (isChosen) selectedTags.remove(tagName) else selectedTags.add(tagName)
                                        },
                                        label = { Text("#$tagName") }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("备注说明") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = p.terracotta,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(48.dp)
            ) {
                Text(
                    text = if (remainingPlanId != null) "确认已付并返回" else "保存并返回",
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
            text = { Text("当前页面有尚未保存的内容，直接返回不会保留此次填写。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onBack()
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

    if (showDeleteConfirm && currentPaymentId != 0L && onDeletePayment != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除这笔记录？") },
            text = { Text("删除后将自动重算总预算与项目待付尾款。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeletePayment(currentPaymentId)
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
