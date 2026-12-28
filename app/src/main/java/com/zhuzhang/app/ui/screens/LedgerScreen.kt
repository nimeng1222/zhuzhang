package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.components.BatchMergeToProjectDialog
import com.zhuzhang.app.ui.components.BentoBadge
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.BentoPillButton
import com.zhuzhang.app.ui.components.BentoSheet
import com.zhuzhang.app.ui.components.PillStyle
import com.zhuzhang.app.ui.components.SegmentedPill
import com.zhuzhang.app.ui.components.SubBar
import com.zhuzhang.app.ui.components.TicketCut
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import kotlin.math.ceil

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LedgerScreen(
    uiState: MainUiState,
    onEditPayment: (PaymentEntity) -> Unit,
    onOpenVendor: (String) -> Unit,
    onRefundDeposit: (PaymentEntity) -> Unit,
    onMergeToExisting: (paymentIds: List<Long>, projectId: Long, asAddon: Boolean) -> Unit,
    onCreateProjectAndMerge: (project: ProjectEntity, paymentIds: List<Long>, asAddon: Boolean) -> Unit,
    onAssignVendorToPayments: (paymentIds: List<Long>, vendorName: String, contact: String, phone: String, address: String) -> Unit,
    modifier: Modifier = Modifier,
    initialStripView: Boolean = false,
    onViewChanged: (Boolean) -> Unit = {}
) {
    val p = ZhuZhangTheme.palette
    val now = remember { System.currentTimeMillis() }

    var stripView by remember { mutableStateOf(initialStripView) }
    var query by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<PaymentType?>(null) }
    var filterDepositOnly by remember { mutableStateOf(false) }
    var filterCategoryId by remember { mutableStateOf<Long?>(null) }
    var filterPayer by remember { mutableStateOf<String?>(null) }
    var filterVendor by remember { mutableStateOf<String?>(null) }
    var showMoreFilters by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showVendorMergeDialog by remember { mutableStateOf(false) }
    var detailPaymentId by remember { mutableStateOf<Long?>(null) }

    val projNameMap = remember(uiState.projectSummaries) {
        uiState.projectSummaries.associate { it.project.id to it.project.name }
    }
    val projVendorMap = remember(uiState.projectSummaries) {
        uiState.projectSummaries.associate { it.project.id to it.project.vendorName.trim() }
    }
    val catMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }

    val filtered = remember(
        uiState.payments, query, filterType, filterDepositOnly, filterCategoryId, filterPayer, filterVendor,
        projNameMap, projVendorMap, uiState.paymentTagsMap
    ) {
        val q = query.trim().lowercase()
        uiState.payments
            .filter { pay ->
                val effectiveVendor = pay.vendorName.trim().ifBlank { pay.projectId?.let { projVendorMap[it] }.orEmpty() }
                val matchType = filterType == null || pay.paymentTypeEnum() == filterType
                val matchDeposit = !filterDepositOnly || pay.isPendingDeposit()
                val matchCat = filterCategoryId == null || pay.categoryId == filterCategoryId
                val matchPayer = filterPayer == null || pay.payer == filterPayer
                val matchVendor = filterVendor == null || effectiveVendor == filterVendor
                val matchQuery = if (q.isEmpty()) true else {
                    val pName = pay.projectId?.let { projNameMap[it] }.orEmpty()
                    val tagStr = uiState.paymentTagsMap[pay.id].orEmpty().joinToString(" ") { it.name }
                    pay.stageLabel.lowercase().contains(q) ||
                        pName.lowercase().contains(q) ||
                        effectiveVendor.lowercase().contains(q) ||
                        pay.note.lowercase().contains(q) ||
                        tagStr.lowercase().contains(q)
                }
                matchType && matchDeposit && matchCat && matchPayer && matchVendor && matchQuery
            }
            .sortedWith(compareByDescending<PaymentEntity> { it.paidAt }.thenByDescending { it.id })
    }

    val filteredTotalNet = remember(filtered) { filtered.sumOf { AccountingEngine.signedPaymentFen(it) } }
    val ribbon = remember(uiState.payments, uiState.overview.committedDueFen, now) {
        BentoLogic.monthRibbon(uiState.payments, now, uiState.overview.committedDueFen)
    }

    fun typeColor(pay: PaymentEntity): Color = when (pay.paymentTypeEnum()) {
        PaymentType.CONTRACT -> p.accent
        PaymentType.ADDON -> p.orange
        PaymentType.LOOSE -> p.teal
        PaymentType.REFUND -> p.green
    }

    fun titleOf(pay: PaymentEntity): String {
        val projName = pay.projectId?.let { projNameMap[it] }
        return when {
            pay.stageLabel.isNotBlank() -> pay.stageLabel
            projName != null -> projName
            else -> "零星支出"
        }
    }

    fun footerOf(pay: PaymentEntity): String {
        if (pay.isPendingDeposit()) return "可退回 · 点击确认"
        val vendor = pay.vendorName.trim().ifBlank { pay.projectId?.let { projVendorMap[it] }.orEmpty() }
        return listOf(vendor, pay.note.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    fun amountText(pay: PaymentEntity): String {
        return if (pay.paymentTypeEnum() == PaymentType.REFUND) {
            "+${MoneyFormat.formatYuan(pay.amountFen)}"
        } else {
            MoneyFormat.formatYuan(pay.amountFen)
        }
    }

    // 票据瀑布：按估算高度把卡片分到两列，保持时间倒序
    val masonryPairs = remember(filtered) {
        val left = mutableListOf<PaymentEntity>()
        val right = mutableListOf<PaymentEntity>()
        var leftH = 0
        var rightH = 0
        filtered.forEach { pay ->
            val titleLines = ceil(titleOf(pay).length / 9f).toInt().coerceIn(1, 3)
            val footerLines = ceil(footerOf(pay).length / 12f).toInt().coerceIn(0, 3)
            val est = 92 + titleLines * 18 + (if (footerLines > 0) 14 + footerLines * 15 else 0) +
                (if (pay.isPendingDeposit()) 10 else 0)
            if (leftH <= rightH) {
                left += pay
                leftH += est
            } else {
                right += pay
                rightH += est
            }
        }
        val rows = maxOf(left.size, right.size)
        (0 until rows).map { left.getOrNull(it) to right.getOrNull(it) }
    }

    val groupedByMonth = remember(filtered) {
        filtered.groupBy { DateFormatters.toYearMonth(it.paidAt) }
            .entries
            .sortedByDescending { it.key }
    }

    val hasActiveFilter = filterType != null || filterDepositOnly || filterCategoryId != null ||
        filterPayer != null || filterVendor != null || query.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
    ) {
        SubBar(title = "账目流水") {
            SegmentedPill(
                options = listOf(false to "票据瀑布", true to "色带流"),
                selected = stripView,
                onSelect = {
                    stripView = it
                    onViewChanged(it)
                }
            )
        }

        // 账本时间轴
        BentoCard(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "账本时间轴",
                    color = p.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${ribbon.labels[ribbon.currentIndex].substringBefore("当前")}月净实付 ${MoneyFormat.formatYuan(ribbon.currentNetFen)}",
                    color = p.accent,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(p.trackMuted)
                )
                val fraction = (ribbon.currentIndex + 0.5f) / ribbon.labels.size.toFloat()
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(p.green, p.accent)))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(fraction)
                        .height(18.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(p.surface)
                            .border(3.5.dp, p.accent, CircleShape)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ribbon.labels.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        color = if (idx == ribbon.currentIndex) p.accent else p.textMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 类型筛选（两种视图共用）
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "f_all") {
                LedgerFilterPill(
                    text = "全部",
                    selected = filterType == null && !filterDepositOnly,
                    onClick = {
                        filterType = null
                        filterDepositOnly = false
                    }
                )
            }
            items(
                listOf(
                    PaymentType.CONTRACT to "项目分期",
                    PaymentType.LOOSE to "零星",
                    PaymentType.ADDON to "增项",
                    PaymentType.REFUND to "退款"
                )
            ) { (type, label) ->
                LedgerFilterPill(
                    text = label,
                    selected = filterType == type,
                    onClick = { filterType = if (filterType == type) null else type }
                )
            }
            item(key = "f_deposit") {
                LedgerFilterPill(
                    text = "待退押金 ${uiState.pendingDeposits.size}",
                    selected = filterDepositOnly,
                    accent = p.orange,
                    onClick = { filterDepositOnly = !filterDepositOnly }
                )
            }
            item(key = "f_more") {
                LedgerFilterPill(
                    text = if (showMoreFilters) "收起筛选" else "更多筛选",
                    selected = showMoreFilters || filterCategoryId != null || filterPayer != null || filterVendor != null,
                    icon = Icons.Rounded.Tune,
                    onClick = { showMoreFilters = !showMoreFilters }
                )
            }
            item(key = "f_select") {
                LedgerFilterPill(
                    text = if (selectionMode) "退出多选" else "自由组合",
                    selected = selectionMode,
                    onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selectedIds.clear()
                    }
                )
            }
        }

        if (showMoreFilters) {
            Spacer(Modifier.height(8.dp))
            BentoSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索项目、节点、商家、标签或备注",
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(uiState.allVendorNames, key = { "fv_$it" }) { vName ->
                    LedgerFilterPill(
                        text = "店:$vName",
                        selected = filterVendor == vName,
                        onClick = { filterVendor = if (filterVendor == vName) null else vName }
                    )
                }
                items(uiState.categories, key = { "fc_${it.id}" }) { cat ->
                    LedgerFilterPill(
                        text = cat.name,
                        selected = filterCategoryId == cat.id,
                        onClick = { filterCategoryId = if (filterCategoryId == cat.id) null else cat.id }
                    )
                }
                val payers = uiState.payments.map { it.payer }.filter { it.isNotBlank() }.distinct()
                items(payers, key = { "fp_$it" }) { payer ->
                    LedgerFilterPill(
                        text = "付款人:$payer",
                        selected = filterPayer == payer,
                        onClick = { filterPayer = if (filterPayer == payer) null else payer }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "共 ${filtered.size} 笔 · 净实付 ${MoneyFormat.formatYuan(filteredTotalNet)}",
                color = p.textMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (selectionMode) {
                Text(
                    text = "点选多笔后可归为同商家或合并为项目",
                    color = p.accent,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (hasActiveFilter) {
                Text(
                    text = "清除筛选",
                    color = p.accent,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        query = ""
                        filterType = null
                        filterDepositOnly = false
                        filterCategoryId = null
                        filterPayer = null
                        filterVendor = null
                    }
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (filtered.isEmpty()) {
                BentoCard(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    contentPadding = PaddingValues(22.dp)
                ) {
                    Text(
                        text = "没有匹配的支出记录",
                        color = p.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "试试清空筛选条件，或点下方加号新增记录。",
                        color = p.textMuted,
                        fontSize = 12.sp
                    )
                }
            } else if (stripView) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 128.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groupedByMonth.forEach { (ym, monthList) ->
                        val monthSum = monthList.sumOf { AccountingEngine.signedPaymentFen(it) }
                        item(key = "hdr_$ym") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 1.dp, start = 4.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = DateFormatters.formatYearMonth(ym),
                                    color = p.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${monthList.size} 笔 · ${MoneyFormat.formatYuan(monthSum)}",
                                    color = p.textMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        items(monthList, key = { "s_${it.id}" }) { pay ->
                            val isSelected = selectedIds.contains(pay.id)
                            val attCount = uiState.paymentAttachmentsMap[pay.id].orEmpty().size
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) p.accentSoft else p.surface)
                                    .border(
                                        1.dp,
                                        if (isSelected) p.accent else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (selectionMode) {
                                                if (isSelected) selectedIds.remove(pay.id) else selectedIds.add(pay.id)
                                            } else {
                                                detailPaymentId = pay.id
                                            }
                                        },
                                        onLongClick = {
                                            if (!selectionMode) selectionMode = true
                                            if (!selectedIds.contains(pay.id)) selectedIds.add(pay.id)
                                        }
                                    )
                                    .padding(start = 0.dp, end = 11.dp, top = 9.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(36.dp)
                                        .background(typeColor(pay))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = titleOf(pay) + if (pay.isPendingDeposit()) "（待退）" else "",
                                            color = p.textPrimary,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (attCount > 0) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.Image,
                                                    contentDescription = null,
                                                    tint = p.textMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text("$attCount", color = p.textMuted, fontSize = 10.sp)
                                            }
                                        }
                                    }
                                    val sub = listOf(
                                        pay.vendorName.trim().ifBlank { pay.projectId?.let { projNameMap[it] }.orEmpty() },
                                        DateFormatters.formatMonthDay(pay.paidAt),
                                        catMap[pay.categoryId]?.name.orEmpty(),
                                        pay.paymentMethod
                                    ).filter { it.isNotBlank() }.joinToString(" · ")
                                    Text(
                                        text = sub,
                                        color = p.textMuted,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selectionMode) {
                                    SelectionCheck(selected = isSelected)
                                }
                                Text(
                                    text = amountText(pay),
                                    color = if (pay.paymentTypeEnum() == PaymentType.REFUND) p.greenText else p.textPrimary,
                                    fontSize = 14.5.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 128.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(masonryPairs, key = { pair ->
                        "m_${pair.first?.id ?: "x"}_${pair.second?.id ?: "x"}"
                    }) { (leftPay, rightPay) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            listOfNotNull(leftPay, rightPay).forEach { pay ->
                                val isSelected = selectedIds.contains(pay.id)
                                LedgerTicketCard(
                                    pay = pay,
                                    meta = BentoLogic.ledgerMeta(pay),
                                    title = titleOf(pay),
                                    footer = footerOf(pay),
                                    amount = amountText(pay),
                                    stripeColor = typeColor(pay),
                                    selected = isSelected,
                                    selectionMode = selectionMode,
                                    attachmentCount = uiState.paymentAttachmentsMap[pay.id].orEmpty().size,
                                    onClick = {
                                        if (selectionMode) {
                                            if (isSelected) selectedIds.remove(pay.id) else selectedIds.add(pay.id)
                                        } else {
                                            detailPaymentId = pay.id
                                        }
                                    },
                                    onLongClick = {
                                        if (!selectionMode) selectionMode = true
                                        if (!selectedIds.contains(pay.id)) selectedIds.add(pay.id)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (leftPay == null || rightPay == null) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (selectionMode && selectedIds.isNotEmpty()) {
                val selectedSum = uiState.payments
                    .filter { selectedIds.contains(it.id) }
                    .sumOf { AccountingEngine.signedPaymentFen(it) }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 110.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.horizontalGradient(listOf(p.heroStart, p.heroEnd)))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "已选 ${selectedIds.size} 笔",
                            color = p.heroMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = MoneyFormat.formatYuan(selectedSum),
                            color = p.heroText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BentoPillButton(
                            text = "归为同商家",
                            onClick = { showVendorMergeDialog = true },
                            style = PillStyle.Neutral,
                            height = 32.dp
                        )
                        BentoPillButton(
                            text = "合并为项目",
                            onClick = { showMergeDialog = true },
                            height = 32.dp
                        )
                    }
                }
            }
        }
    }

    val detail = detailPaymentId?.let { id -> uiState.paymentById(id) }
    if (detail != null) {
        BentoSheet(onDismiss = { detailPaymentId = null }) {
            val detailType = detail.paymentTypeEnum()
            val detailCat = catMap[detail.categoryId]
            val detailTags = uiState.paymentTagsMap[detail.id].orEmpty()
            val detailAtt = uiState.paymentAttachmentsMap[detail.id].orEmpty().size
            val detailVendor = detail.vendorName.trim().ifBlank { detail.projectId?.let { projVendorMap[it] }.orEmpty() }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = BentoLogic.ledgerMeta(detail),
                    color = p.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                BentoBadge(text = "票据详情", bg = p.accentSoft, fg = p.accent)
            }
            Text(
                text = titleOf(detail),
                color = p.textPrimary,
                fontSize = 19.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = amountText(detail),
                color = if (detailType == PaymentType.REFUND) p.greenText else p.textPrimary,
                fontSize = 36.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .padding(top = 0.dp)
            ) {
                if (detail.note.isNotBlank()) {
                    Text(
                        text = detail.note,
                        color = p.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                DetailLine("日期", DateFormatters.formatDate(detail.paidAt))
                DetailLine("类型", when (detailType) {
                    PaymentType.CONTRACT -> "项目分期"
                    PaymentType.ADDON -> "合同增项"
                    PaymentType.LOOSE -> "零星单笔"
                    PaymentType.REFUND -> "退款冲减"
                })
                DetailLine("大类", detailCat?.name ?: "未分类")
                if (detail.projectId != null) {
                    DetailLine("项目", projNameMap[detail.projectId] ?: "")
                }
                if (detailVendor.isNotBlank()) {
                    DetailLine("商家", detailVendor)
                }
                DetailLine("渠道", listOf(detail.paymentMethod, detail.payer).filter { it.isNotBlank() }.joinToString(" · "))
                if (detailTags.isNotEmpty()) {
                    DetailLine("标签", detailTags.joinToString(" ") { "#${it.name}" })
                }
                DetailLine("凭证", if (detailAtt > 0) "$detailAtt 张" else "无")
                if (detail.isDeposit) {
                    DetailLine(
                        "押金",
                        if (detail.depositRefunded) "已退回" else if (detail.isPendingDeposit()) "待退回" else "已标记"
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BentoPillButton(
                    text = "关闭",
                    onClick = { detailPaymentId = null },
                    style = PillStyle.Soft,
                    height = 44.dp,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                if (detailVendor.isNotBlank()) {
                    BentoPillButton(
                        text = "看商家",
                        onClick = {
                            detailPaymentId = null
                            onOpenVendor(detailVendor)
                        },
                        style = PillStyle.Soft,
                        height = 44.dp,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (detail.isPendingDeposit()) {
                    BentoPillButton(
                        text = "确认押金已退",
                        onClick = {
                            detailPaymentId = null
                            onRefundDeposit(detail)
                        },
                        height = 44.dp,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                BentoPillButton(
                    text = "编辑",
                    onClick = {
                        detailPaymentId = null
                        onEditPayment(detail)
                    },
                    style = if (detail.isPendingDeposit()) PillStyle.Neutral else PillStyle.Primary,
                    height = 44.dp,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showVendorMergeDialog) {
        BatchAssignVendorDialog(
            selectedCount = selectedIds.size,
            uiState = uiState,
            onDismiss = { showVendorMergeDialog = false },
            onAssign = { vName, contact, phone, address ->
                onAssignVendorToPayments(selectedIds.toList(), vName, contact, phone, address)
                selectedIds.clear()
                selectionMode = false
            }
        )
    }

    if (showMergeDialog) {
        BatchMergeToProjectDialog(
            selectedCount = selectedIds.size,
            uiState = uiState,
            onDismiss = { showMergeDialog = false },
            onMergeToExisting = { projId, asAddon ->
                onMergeToExisting(selectedIds.toList(), projId, asAddon)
                selectedIds.clear()
                selectionMode = false
            },
            onCreateNewAndMerge = { proj, asAddon ->
                onCreateProjectAndMerge(proj, selectedIds.toList(), asAddon)
                selectedIds.clear()
                selectionMode = false
            }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val p = ZhuZhangTheme.palette
    if (value.isBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = p.textMuted, fontSize = 11.5.sp)
        Text(
            text = value,
            color = p.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(start = 12.dp)
        )
    }
}

@Composable
private fun SelectionCheck(selected: Boolean) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (selected) p.accent else Color.Transparent)
            .border(1.5.dp, if (selected) p.accent else p.textMuted, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "已选",
                tint = p.accentOn,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LedgerTicketCard(
    pay: PaymentEntity,
    meta: String,
    title: String,
    footer: String,
    amount: String,
    stripeColor: Color,
    selected: Boolean,
    selectionMode: Boolean,
    attachmentCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val isRefund = pay.paymentTypeEnum() == PaymentType.REFUND
    val isDeposit = pay.isPendingDeposit()
    val cardBg = when {
        selected -> p.accentSoft
        isDeposit -> p.orangeCardBg
        isRefund -> p.greenSoft.copy(alpha = if (p.isDark) 0.5f else 0.35f)
        else -> p.surface
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) p.accent else p.border,
                shape = RoundedCornerShape(20.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(vertical = 14.dp)
                .width(4.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                .background(stripeColor)
        )
        Column(modifier = Modifier.padding(start = 13.dp, end = 11.dp, top = 8.dp, bottom = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = meta,
                    color = if (isDeposit) p.orangeText else stripeColor,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isDeposit) {
                    Text(
                        text = "待退",
                        color = p.orangeText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .border(2.dp, p.orange, RoundedCornerShape(7.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                } else if (selectionMode) {
                    SelectionCheck(selected = selected)
                } else if (attachmentCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = null,
                            tint = p.textMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text("$attachmentCount", color = p.textMuted, fontSize = 10.sp)
                    }
                }
            }
            Text(
                text = title,
                color = p.textPrimary,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp)
            )
            Text(
                text = amount,
                color = if (isRefund) p.greenText else p.textPrimary,
                fontSize = 21.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp)
            )
            if (footer.isNotBlank()) {
                TicketCut(notchColor = p.canvas, modifier = Modifier.padding(vertical = 3.dp))
                Text(
                    text = footer,
                    color = if (isDeposit) p.orangeText else p.textMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (isDeposit) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LedgerFilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val p = ZhuZhangTheme.palette
    val activeColor = accent ?: p.accent
    Row(
        modifier = modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(if (selected) activeColor else p.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) p.accentOn else p.textSecondary,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = text,
            color = if (selected) p.accentOn else p.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun BentoSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(CircleShape)
            .background(p.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = p.textMuted,
            modifier = Modifier.size(17.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(text = placeholder, color = p.textMuted, fontSize = 12.5.sp, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = p.textPrimary, fontSize = 12.5.sp),
                cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "清除",
                tint = p.textMuted,
                modifier = Modifier
                    .size(17.dp)
                    .clickable { onValueChange("") }
            )
        }
    }
}
