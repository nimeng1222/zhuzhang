package com.zhuzhang.app.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.ui.bento.BentoFormat
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import kotlinx.coroutines.delay
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class RecordScreenRequest(
    val editingPayment: PaymentEntity? = null,
    val presetProjectId: Long? = null,
    val presetType: PaymentType? = null,
    val presetVendorName: String? = null,
    val fulfillingPlan: PaymentPlanEntity? = null
)

private enum class KeyKind { Num, Fn, Go }

private val amountIntFormatter = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))

/**
 * 记一笔抽屉（V2 Bento）。
 *
 * 仍然是「组合内覆盖层」而不是 Dialog：项目编辑器可以叠在它上面，
 * 新建项目后能直接回到抽屉并保留已填内容。
 */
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
    val density = LocalDensity.current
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
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showMethodMenu by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { entered = true }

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

    fun selectType(type: PaymentType) {
        selectedType = type
        errorMsg = null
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

    fun selectProject(summary: ProjectSummary?) {
        errorMsg = null
        if (summary == null) {
            selectedProjectId = null
            return
        }
        if (selectedType == PaymentType.LOOSE) {
            selectedType = PaymentType.CONTRACT
            affectsContract = true
        }
        selectedProjectId = summary.project.id
        selectedCategoryId = summary.project.categoryId
        if (vendorName.isBlank()) vendorName = summary.project.vendorName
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
                errorMsg = null
                if (andReturn) {
                    onBack()
                }
            }
        }
    }

    fun pressKey(key: String) {
        errorMsg = null
        when (key) {
            "del" -> amountText = amountText.dropLast(1)
            "c" -> amountText = ""
            "." -> if (!amountText.contains('.')) {
                amountText = if (amountText.isEmpty()) "0." else "$amountText."
            }
            else -> {
                val dot = amountText.indexOf('.')
                when {
                    dot >= 0 && amountText.length - dot > 2 -> Unit // 最多两位小数
                    dot < 0 && amountText.length >= 9 -> Unit // 整数部分最多 9 位
                    amountText == "0" -> amountText = key
                    else -> amountText += key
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

    // 预设金额只来自真实数据：当前节点金额 + 最近用过的金额
    val presets = remember(uiState.payments, initialPlan) {
        buildList {
            initialPlan?.let { add(it.amountFen) }
            uiState.payments
                .asSequence()
                .filter { it.paymentTypeEnum() != PaymentType.REFUND && it.amountFen > 0L }
                .sortedByDescending { it.paidAt }
                .map { it.amountFen }
                .distinct()
                .take(3)
                .forEach { add(it) }
        }.distinct().take(4)
    }

    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val scrollState = rememberScrollState()
    val scrollContainerTop = remember { mutableFloatStateOf(0f) }
    val nameFieldModifier = imeAwareFieldModifier(scrollState, scrollContainerTop, imeVisible)
    val vendorFieldModifier = imeAwareFieldModifier(scrollState, scrollContainerTop, imeVisible)
    val tagFieldModifier = imeAwareFieldModifier(scrollState, scrollContainerTop, imeVisible)
    val noteFieldModifier = imeAwareFieldModifier(scrollState, scrollContainerTop, imeVisible)
    val enterProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(260),
        label = "recordDrawerEnter"
    )

    val title = when {
        initialPlan != null && currentPaymentId == 0L -> "确认待付"
        currentPaymentId != 0L -> "编辑记录"
        else -> "记一笔"
    }
    val selectedCategory: CategoryEntity? = selectedProjectId?.let { uiState.projectById(it)?.category }
        ?: uiState.categoryById(selectedCategoryId)
    val attachmentCount = savedAttachments.size + pendingUris.size

    Box(modifier = Modifier.fillMaxSize()) {
        // 遮罩：点抽屉外关闭（有未保存内容时先确认）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.scrim.copy(alpha = p.scrim.alpha * enterProgress))
                .clickable { attemptBack() }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .graphicsLayer {
                    translationY = (1f - enterProgress) * 72f
                    alpha = 0.4f + 0.6f * enterProgress
                }
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(p.canvas)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 7.dp)
                    .width(36.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(p.hairline)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "关闭",
                    color = p.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { attemptBack() }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                )
                Text(
                    text = title,
                    color = p.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "保存",
                    color = p.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !isSaving) { submit(andReturn = false) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .onGloballyPositioned { scrollContainerTop.value = it.positionInWindow().y }
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SegmentedMini(
                    options = listOf(
                        PaymentType.CONTRACT to "项目分期",
                        PaymentType.LOOSE to "零星单笔",
                        PaymentType.ADDON to "合同增项",
                        PaymentType.REFUND to "退款"
                    ),
                    selected = selectedType,
                    onSelect = { selectType(it) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // 金额区
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val scale = minOf(1f, maxWidth.value / 340f)
                    val intStr = amountText.substringBefore('.')
                    val decStr = amountText.substringAfter('.', "")
                    val intText = intStr.toLongOrNull()?.let { amountIntFormatter.format(it) } ?: "0"
                    val centsText = if (amountText.contains('.')) "." + decStr.padEnd(2, '0') else ".00"
                    val bigSize = when {
                        intText.length >= 10 -> 30.sp
                        intText.length >= 8 -> 36.sp
                        else -> 42.sp
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = (if (selectedType == PaymentType.REFUND) "退款金额" else "实付金额") + " · 点预设或按键盘",
                            color = p.textMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "¥",
                                color = p.textPrimary.copy(alpha = 0.4f),
                                fontSize = 24.sp * scale,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 3.dp, bottom = 2.dp)
                            )
                            Text(
                                text = intText,
                                color = if (selectedType == PaymentType.REFUND) p.greenText else p.textPrimary,
                                fontSize = bigSize * scale,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = centsText,
                                color = p.textPrimary.copy(alpha = 0.4f),
                                fontSize = 24.sp * scale,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        Ruler(modifier = Modifier.fillMaxWidth(0.86f).height(14.dp))
                        if (presets.isNotEmpty()) {
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                presets.forEach { fen ->
                                    Box(
                                        modifier = Modifier
                                            .height(28.dp)
                                            .clip(CircleShape)
                                            .background(p.surface)
                                            .clickable {
                                                amountText = MoneyFormat.fenToEditString(fen)
                                                errorMsg = null
                                            }
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = BentoFormat.wan(fen),
                                            color = p.accent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 票据联：关联项目 + 分类
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.surface)
                        .drawBehind {
                            val stubWidth = 30.dp.toPx()
                            drawRect(
                                color = p.accentSoft,
                                size = androidx.compose.ui.geometry.Size(stubWidth, size.height)
                            )
                            drawLine(
                                color = p.accent.copy(alpha = 0.25f),
                                start = Offset(stubWidth, 0f),
                                end = Offset(stubWidth, size.height),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .width(30.dp)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        "票据联".forEach { ch ->
                            Text(
                                text = ch.toString(),
                                color = p.accent,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 11.dp, end = 11.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedType == PaymentType.REFUND) "关联项目（可不选）" else "关联项目",
                                color = p.textMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            BentoBadge(
                                text = selectedCategory?.name ?: "未分类",
                                bg = p.accentSoft,
                                fg = p.accent
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        if (uiState.projectSummaries.isEmpty()) {
                            Text(
                                text = "还没有项目，点「+ 新建」建一个（如“全屋窗户”“装修公司”），建完自动回到本页并保留已填内容",
                                color = p.accent,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.accentSoft)
                                    .clickable(onClick = onQuickCreateProject)
                                    .padding(10.dp)
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (selectedType == PaymentType.REFUND) {
                                    RecordChip(
                                        text = "零星退款",
                                        selected = selectedProjectId == null,
                                        onClick = { selectProject(null) }
                                    )
                                }
                                uiState.projectSummaries.forEach { summary ->
                                    RecordChip(
                                        text = summary.project.name,
                                        selected = selectedProjectId == summary.project.id,
                                        onClick = { selectProject(summary) }
                                    )
                                }
                                RecordChip(
                                    text = "+ 新建",
                                    selected = false,
                                    accentText = true,
                                    onClick = onQuickCreateProject
                                )
                            }
                        }
                        if (selectedType == PaymentType.ADDON) {
                            Text(
                                text = "合同外增项会计入实际总花费，不会错误扣减原合同的待付尾款。",
                                color = p.orangeText,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        } else if (selectedType == PaymentType.REFUND && selectedProjectId != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "此退款冲减原合同已付进度",
                                    color = p.textMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                MiniSwitch(checked = affectsContract, onToggle = { affectsContract = !affectsContract })
                            }
                        } else if (selectedType == PaymentType.LOOSE) {
                            Text(
                                text = "零星单笔不关联项目；点某个项目会自动切到「项目分期」。",
                                color = p.textMuted,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                    }
                }

                // 分类磁贴（关联了项目时分类跟随项目，不单独选）
                if (selectedProjectId == null && uiState.categories.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        uiState.categories.chunked(4).forEach { rowCats ->
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                rowCats.forEach { cat ->
                                    val selected = selectedCategoryId == cat.id
                                    val accent = categoryAccentColor(cat.iconKey, cat.colorHex)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(56.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) p.accentSoft else p.surface)
                                            .border(
                                                1.5.dp,
                                                if (selected) p.accent else Color.Transparent,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable { selectedCategoryId = cat.id },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = categoryIconVector(cat.iconKey),
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = cat.name,
                                            color = if (selected) p.accent else p.textSecondary,
                                            fontSize = 10.5.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 3.dp)
                                        )
                                    }
                                }
                                repeat(4 - rowCats.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // 待退押金 + 凭证
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedType != PaymentType.REFUND) {
                        Row(
                            modifier = Modifier
                                .weight(1.35f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.surface)
                                .clickable { isDeposit = !isDeposit }
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "待退押金",
                                color = if (isDeposit) p.orangeText else p.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            MiniSwitch(checked = isDeposit, onToggle = { isDeposit = !isDeposit })
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.surface)
                            .clickable { showAttachmentSheet = true }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            tint = p.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "凭证 $attachmentCount 张 ›",
                            color = p.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 款项名 + 渠道
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1.4f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.surface)
                                .then(nameFieldModifier)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            BasicTextField(
                                value = stageLabel,
                                onValueChange = { stageLabel = it },
                                singleLine = true,
                                textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                                    color = p.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (stageLabel.isEmpty()) {
                                        Text(
                                            text = if (selectedType == PaymentType.LOOSE) "款项名（如 角阀/地漏）" else "款项节点（如 定金/尾款）",
                                            color = p.textMuted,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    inner()
                                }
                            )
                        }
                        LazyRow(
                            modifier = Modifier.padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(stageSuggestions) { suggestion ->
                                RecordChip(
                                    text = suggestion,
                                    selected = stageLabel == suggestion,
                                    onClick = { stageLabel = suggestion }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.surface)
                                .clickable { showMethodMenu = true }
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedMethod,
                                color = p.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "选择付款渠道",
                                tint = p.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMethodMenu,
                            onDismissRequest = { showMethodMenu = false }
                        ) {
                            methods.forEach { method ->
                                DropdownMenuItem(
                                    text = { Text(method) },
                                    onClick = {
                                        selectedMethod = method
                                        showMethodMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 更多选项
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showMoreFields = !showMoreFields },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "更多 · 日期 / 付款人 / 商家 / 标签 / 备注",
                            color = p.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showMoreFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = p.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (showMoreFields) {
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            DatePickerField(
                                label = if (selectedType == PaymentType.REFUND) "退款日期" else "付款日期",
                                epochMillis = paidAt,
                                onDateSelected = { paidAt = it },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("付款人", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                payers.forEach { payer ->
                                    RecordChip(
                                        text = payer,
                                        selected = selectedPayer == payer,
                                        onClick = { selectedPayer = payer }
                                    )
                                }
                            }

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
                                modifier = Modifier.fillMaxWidth().then(vendorFieldModifier),
                                shape = RoundedCornerShape(12.dp)
                            )
                            if (uiState.allVendorNames.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(uiState.allVendorNames, key = { "qv_$it" }) { existingVendor ->
                                        RecordChip(
                                            text = existingVendor,
                                            selected = vendorName.trim() == existingVendor,
                                            onClick = { vendorName = existingVendor }
                                        )
                                    }
                                }
                            }

                            Text("自由标签", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                                    modifier = Modifier.weight(1f).then(tagFieldModifier),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(p.accentSoft)
                                        .clickable {
                                            val t = newTagInput.trim().removePrefix("#")
                                            if (t.isNotEmpty() && !selectedTags.contains(t)) {
                                                selectedTags.add(t)
                                            }
                                            newTagInput = ""
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "添加标签",
                                        tint = p.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            val allCandidateTags = (uiState.tags.map { it.name } + selectedTags).distinct()
                            if (allCandidateTags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    allCandidateTags.forEach { tagName ->
                                        RecordChip(
                                            text = "#$tagName",
                                            selected = selectedTags.contains(tagName),
                                            onClick = {
                                                if (selectedTags.contains(tagName)) selectedTags.remove(tagName)
                                                else selectedTags.add(tagName)
                                            }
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
                                modifier = Modifier.fillMaxWidth().then(noteFieldModifier),
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (currentPaymentId != 0L && onDeletePayment != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(p.redSoft)
                                        .clickable { showDeleteConfirm = true },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = null,
                                        tint = p.redText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("删除这笔记录", color = p.redText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = p.redText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp)
                )
            }

            if (!imeVisible) {
                RecordKeypad(
                    onKey = { key ->
                        if (key == "ok") submit(andReturn = true) else pressKey(key)
                    },
                    okLabel = when {
                        remainingPlanId != null -> "确认"
                        currentPaymentId != 0L -> "完成"
                        else -> "入账"
                    },
                    okEnabled = !isSaving
                )
            }
        }
    }

    if (showAttachmentSheet) {
        BentoSheet(onDismiss = { showAttachmentSheet = false }) {
            Text(
                text = "凭证照片 · $attachmentCount 张",
                color = p.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            AttachmentPickerStrip(
                attachmentManager = attachmentManager,
                savedAttachments = savedAttachments,
                pendingUris = pendingUris,
                onAddUris = { pendingUris.addAll(it) },
                onDeleteSaved = onDeleteSavedAttachment,
                onRemovePending = { pendingUris.remove(it) }
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.accent)
                    .clickable { showAttachmentSheet = false },
                contentAlignment = Alignment.Center
            ) {
                Text("完成", color = p.accentOn, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                    Text("不保存返回", color = p.red, fontWeight = FontWeight.Bold)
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
 * 键盘弹出后，把刚获得焦点的输入框滚到可见位置（只滚动，不改任何数据）。
 * 每个输入框各持一份状态；[containerTop] 是滚动容器在窗口中的顶部 y。
 */
@Composable
private fun imeAwareFieldModifier(
    scrollState: ScrollState,
    containerTop: MutableFloatState,
    imeVisible: Boolean
): Modifier {
    var fieldBottom by remember { mutableFloatStateOf(0f) }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible, hasFocus) {
        if (imeVisible && hasFocus) {
            delay(260) // 等键盘与面板完成重排后再量位置
            val target = (fieldBottom - containerTop.value + scrollState.value) -
                scrollState.viewportSize + 24f
            if (target > scrollState.value) {
                scrollState.animateScrollTo(target.toInt())
            }
        }
    }
    return Modifier
        .onGloballyPositioned { fieldBottom = it.positionInWindow().y + it.size.height }
        .onFocusChanged { hasFocus = it.hasFocus }
}

/** 金额下方的装饰刻度尺（纯视觉，不改金额）。 */
@Composable
private fun Ruler(modifier: Modifier = Modifier) {
    val color = ZhuZhangTheme.palette.textPrimary
    Canvas(modifier = modifier) {
        val step = 11.dp.toPx()
        val count = (size.width / step).toInt()
        for (i in 0..count) {
            val x = i * step
            val edge = minOf(x, size.width - x) / size.width
            val fade = ((edge - 0.2f) / 0.2f).coerceIn(0f, 1f)
            drawLine(
                color = color.copy(alpha = 0.2f * fade),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}

@Composable
private fun RecordChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentText: Boolean = false
) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) p.accentSoft else p.chipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = when {
                selected -> p.accent
                accentText -> p.accent
                else -> p.textSecondary
            },
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniSwitch(checked: Boolean, onToggle: () -> Unit) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .width(38.dp)
            .height(23.dp)
            .clip(CircleShape)
            .background(if (checked) p.green else p.trackMuted)
            .clickable(onClick = onToggle),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(2.dp)
                .size(19.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun RecordKeypad(
    onKey: (String) -> Unit,
    okLabel: String,
    okEnabled: Boolean
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.keypadBg)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(3f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            ).forEach { rowKeys ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowKeys.forEach { key ->
                        KeypadKey(
                            label = key,
                            kind = KeyKind.Num,
                            onClick = { onKey(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KeypadKey(
                    label = "0",
                    kind = KeyKind.Num,
                    onClick = { onKey("0") },
                    modifier = Modifier.weight(2f)
                )
                KeypadKey(
                    label = ".",
                    kind = KeyKind.Num,
                    onClick = { onKey(".") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeypadKey(
                label = "del",
                kind = KeyKind.Fn,
                onClick = { onKey("del") },
                modifier = Modifier.fillMaxWidth()
            )
            KeypadKey(
                label = "清空",
                kind = KeyKind.Fn,
                onClick = { onKey("c") },
                modifier = Modifier.fillMaxWidth()
            )
            KeypadKey(
                label = okLabel,
                kind = KeyKind.Go,
                enabled = okEnabled,
                onClick = { onKey("ok") },
                // 固定两行高（44 + 6 + 44）。不能给 weight：父列高度无界时会吃掉整屏。
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun KeypadKey(
    label: String,
    kind: KeyKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val p = ZhuZhangTheme.palette
    val bg = when (kind) {
        KeyKind.Num -> p.keypadKey
        KeyKind.Fn -> p.keypadFnBg
        KeyKind.Go -> if (enabled) p.accent else p.trackMuted
    }
    val fg = when (kind) {
        KeyKind.Num -> p.textPrimary
        KeyKind.Fn -> p.textPrimary
        KeyKind.Go -> p.accentOn
    }
    Box(
        modifier = modifier
            .height(if (kind == KeyKind.Go) 94.dp else 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            label == "del" -> BackspaceGlyph(color = fg)
            kind == KeyKind.Num -> Text(
                text = label,
                color = fg,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            else -> Text(
                text = label,
                color = fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BackspaceGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.42f, h * 0.2f)
            lineTo(w * 0.9f, h * 0.2f)
            lineTo(w * 0.9f, h * 0.8f)
            lineTo(w * 0.42f, h * 0.8f)
            lineTo(w * 0.1f, h * 0.5f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, join = StrokeJoin.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.52f, h * 0.37f),
            end = Offset(w * 0.72f, h * 0.63f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.72f, h * 0.37f),
            end = Offset(w * 0.52f, h * 0.63f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}
