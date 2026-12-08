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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.BatchMergeToProjectDialog
import com.zhuzhang.app.ui.components.CategoryGlyph
import com.zhuzhang.app.ui.components.StatusPill
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LedgerScreen(
    uiState: MainUiState,
    onEditPayment: (PaymentEntity) -> Unit,
    onOpenVendor: (String) -> Unit,
    onMergeToExisting: (paymentIds: List<Long>, projectId: Long, asAddon: Boolean) -> Unit,
    onCreateProjectAndMerge: (project: ProjectEntity, paymentIds: List<Long>, asAddon: Boolean) -> Unit,
    onAssignVendorToPayments: (paymentIds: List<Long>, vendorName: String, contact: String, phone: String, address: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette

    var query by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<PaymentType?>(null) }
    var filterDepositOnly by remember { mutableStateOf(false) }
    var filterCategoryId by remember { mutableStateOf<Long?>(null) }
    var filterPayer by remember { mutableStateOf<String?>(null) }
    var filterVendor by remember { mutableStateOf<String?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showVendorMergeDialog by remember { mutableStateOf(false) }

    val projNameMap = remember(uiState.projectSummaries) {
        uiState.projectSummaries.associate { it.project.id to it.project.name }
    }
    val projVendorMap = remember(uiState.projectSummaries) {
        uiState.projectSummaries.associate { it.project.id to it.project.vendorName.trim() }
    }
    val catMap = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }

    val filtered = remember(uiState.payments, query, filterType, filterDepositOnly, filterCategoryId, filterPayer, filterVendor, projNameMap, projVendorMap, uiState.paymentTagsMap) {
        val q = query.trim().lowercase()
        uiState.payments.filter { pay ->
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
    }

    val groupedByMonth = remember(filtered) {
        filtered.groupBy { DateFormatters.toYearMonth(it.paidAt) }
            .entries
            .sortedByDescending { it.key }
    }

    val filteredTotalNet = remember(filtered) {
        filtered.sumOf { AccountingEngine.signedPaymentFen(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "支出明细",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = p.textPrimary
                    )
                    Text(
                        text = "共 ${filtered.size} 笔 · 净实付 ${MoneyFormat.formatYuan(filteredTotalNet)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = p.textMuted
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selectionMode) p.terracotta else p.chipBg)
                        .clickable {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedIds.clear()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (selectionMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.MergeType,
                        contentDescription = null,
                        tint = if (selectionMode) Color.White else p.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (selectionMode) "退出多选" else "自由组合",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectionMode) Color.White else p.textPrimary
                    )
                }
            }

            // Search bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索项目、节点、商家、标签或备注", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Type + Vendor + Category + Payer filter strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "t_all") {
                    FilterChip(
                        selected = filterType == null && !filterDepositOnly && filterCategoryId == null && filterPayer == null && filterVendor == null,
                        onClick = {
                            filterType = null
                            filterDepositOnly = false
                            filterCategoryId = null
                            filterPayer = null
                            filterVendor = null
                        },
                        label = { Text("全部") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracotta,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item(key = "t_deposit") {
                    FilterChip(
                        selected = filterDepositOnly,
                        onClick = { filterDepositOnly = !filterDepositOnly },
                        label = { Text("待退押金(${uiState.pendingDeposits.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.dueOrange,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                val typeChips = listOf(
                    PaymentType.CONTRACT to "项目分期",
                    PaymentType.LOOSE to "零星单笔",
                    PaymentType.ADDON to "合同增项",
                    PaymentType.REFUND to "退款"
                )
                items(typeChips) { (t, lbl) ->
                    FilterChip(
                        selected = filterType == t,
                        onClick = { filterType = if (filterType == t) null else t },
                        label = { Text(lbl) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracotta,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(uiState.allVendorNames, key = { "fv_$it" }) { vName ->
                    FilterChip(
                        selected = filterVendor == vName,
                        onClick = { filterVendor = if (filterVendor == vName) null else vName },
                        label = { Text("店:$vName") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracottaSoft,
                            selectedLabelColor = p.terracotta
                        )
                    )
                }
                items(uiState.categories, key = { "fc_${it.id}" }) { cat ->
                    FilterChip(
                        selected = filterCategoryId == cat.id,
                        onClick = { filterCategoryId = if (filterCategoryId == cat.id) null else cat.id },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracottaSoft,
                            selectedLabelColor = p.terracotta
                        )
                    )
                }
                val payers = uiState.payments.map { it.payer }.filter { it.isNotBlank() }.distinct()
                items(payers, key = { "fp_$it" }) { payer ->
                    FilterChip(
                        selected = filterPayer == payer,
                        onClick = { filterPayer = if (filterPayer == payer) null else payer },
                        label = { Text("付款人:$payer") }
                    )
                }
            }

            if (selectionMode) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "勾选任意多笔支付，可一键「归为同商家」（同店零星组合）或「合并为项目」",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.terracotta
                )
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (groupedByMonth.isEmpty()) {
                    item {
                        SurfaceCard(contentPadding = 22) {
                            Text("没有匹配的支出记录", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text("试试清空筛选条件，或点右下角「+ 记一笔」新增记录。", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                        }
                    }
                } else {
                    groupedByMonth.forEach { (ym, monthList) ->
                        val monthSum = monthList.sumOf { AccountingEngine.signedPaymentFen(it) }
                        item(key = "hdr_$ym") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = DateFormatters.formatYearMonth(ym),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = p.textSecondary
                                )
                                Text(
                                    text = "${monthList.size} 笔 · ${MoneyFormat.formatYuan(monthSum)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = p.textMuted
                                )
                            }
                        }

                        items(monthList, key = { it.id }) { pay ->
                            val cat = catMap[pay.categoryId]
                            val projName = pay.projectId?.let { projNameMap[it] }
                            val payType = pay.paymentTypeEnum()
                            val tags = uiState.paymentTagsMap[pay.id].orEmpty()
                            val attCount = uiState.paymentAttachmentsMap[pay.id].orEmpty().size
                            val isSelected = selectedIds.contains(pay.id)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) p.terracottaSoft else p.surface)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) p.terracotta else p.border,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (selectionMode) {
                                                if (isSelected) selectedIds.remove(pay.id) else selectedIds.add(pay.id)
                                            } else {
                                                onEditPayment(pay)
                                            }
                                        },
                                        onLongClick = {
                                            if (!selectionMode) selectionMode = true
                                            if (!selectedIds.contains(pay.id)) selectedIds.add(pay.id)
                                        }
                                    )
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (selectionMode) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (isSelected) p.terracotta else p.textMuted
                                        )
                                    } else {
                                        CategoryGlyph(
                                            iconKey = cat?.iconKey ?: "category",
                                            colorHex = cat?.colorHex,
                                            sizeDp = 36
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = if (projName != null) "$projName · ${pay.stageLabel}" else pay.stageLabel.ifBlank { "零星支出" },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = p.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            when (payType) {
                                                PaymentType.ADDON -> StatusPill("增项", p.dueOrangeSoft, p.dueOrange)
                                                PaymentType.REFUND -> StatusPill("退款", p.paidGreenSoft, p.paidGreen)
                                                PaymentType.LOOSE -> StatusPill("零星", p.chipBg, p.chipFg)
                                                PaymentType.CONTRACT -> {}
                                            }
                                            if (pay.isPendingDeposit()) {
                                                StatusPill("待退押金", p.dueOrangeSoft, p.dueOrange)
                                            } else if (pay.isDeposit && pay.depositRefunded) {
                                                StatusPill("押金已退", p.paidGreenSoft, p.paidGreen)
                                            }
                                        }

                                        Spacer(Modifier.height(3.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = listOf(
                                                    DateFormatters.formatMonthDay(pay.paidAt),
                                                    cat?.name ?: "",
                                                    pay.paymentMethod,
                                                    pay.payer
                                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = p.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (attCount > 0) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(12.dp))
                                                    Text("$attCount", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                                }
                                            }
                                        }

                                        if (pay.vendorName.isNotBlank() || tags.isNotEmpty() || pay.note.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (pay.vendorName.isNotBlank()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(p.terracottaSoft)
                                                            .clickable(enabled = !selectionMode) {
                                                                onOpenVendor(pay.vendorName.trim())
                                                            }
                                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(11.dp))
                                                        Text(
                                                            text = pay.vendorName.trim(),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = p.terracotta,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                val extra = buildString {
                                                    if (tags.isNotEmpty()) append(tags.joinToString(" ") { "#${it.name}" })
                                                    if (pay.note.isNotBlank()) {
                                                        if (isNotEmpty()) append(" · ")
                                                        append(pay.note)
                                                    }
                                                }
                                                if (extra.isNotEmpty()) {
                                                    Text(
                                                        text = extra,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = p.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = if (payType == PaymentType.REFUND) {
                                            "-${MoneyFormat.formatYuan(pay.amountFen)}"
                                        } else {
                                            MoneyFormat.formatYuan(pay.amountFen)
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (payType == PaymentType.REFUND) p.paidGreen else p.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Multi-Select Merge Bar
        if (selectionMode && selectedIds.isNotEmpty()) {
            val selectedSum = uiState.payments
                .filter { selectedIds.contains(it.id) }
                .sumOf { AccountingEngine.signedPaymentFen(it) }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = p.heroStart,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "已选 ${selectedIds.size} 笔",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.heroMuted
                        )
                        Text(
                            text = MoneyFormat.formatYuan(selectedSum),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = p.heroText
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                .clickable { showVendorMergeDialog = true }
                                .padding(horizontal = 11.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "归为同商家",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.heroText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.terracotta)
                                .clickable { showMergeDialog = true }
                                .padding(horizontal = 11.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "合并为项目",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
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
