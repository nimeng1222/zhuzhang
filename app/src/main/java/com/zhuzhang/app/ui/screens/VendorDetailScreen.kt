package com.zhuzhang.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.VendorSummary
import com.zhuzhang.app.ui.components.HeroDarkCard
import com.zhuzhang.app.ui.components.ProjectProgressCard
import com.zhuzhang.app.ui.components.SectionHeader
import com.zhuzhang.app.ui.components.StatusPill
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@Composable
fun VendorSummaryCard(
    summary: VendorSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current

    SurfaceCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (p.isDark) p.terracottaSoft else p.iconBoxBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storefront,
                        contentDescription = null,
                        tint = if (p.isDark) p.terracotta else p.iconBoxFg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (summary.loosePaymentsCount > 0) {
                            StatusPill(
                                text = "${summary.loosePaymentsCount} 笔零星",
                                bg = p.terracottaSoft,
                                fg = p.terracotta
                            )
                        }
                        if (summary.projects.isNotEmpty()) {
                            StatusPill(
                                text = "${summary.projects.size} 个项目",
                                bg = p.chipBg,
                                fg = p.chipFg
                            )
                        }
                        if (summary.payments.isEmpty() && summary.projects.isEmpty()) {
                            StatusPill(text = "暂无消费", bg = p.chipBg, fg = p.textMuted)
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text("累计实付", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                Text(
                    text = MoneyFormat.formatYuan(summary.totalPaidNetFen),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = p.textPrimary
                )
            }
        }

        val infoLine = listOf(
            summary.contact.takeIf { it.isNotBlank() },
            summary.address.takeIf { it.isNotBlank() },
            summary.note.takeIf { it.isNotBlank() }
        ).filterNotNull().joinToString(" · ")

        if (infoLine.isNotBlank() || summary.phone.isNotBlank() || summary.lastPaidAt != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = infoLine.ifBlank {
                        summary.lastPaidAt?.let { "最近消费 ${DateFormatters.formatDate(it)}" } ?: ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (summary.phone.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.terracottaSoft)
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${summary.phone}")))
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "拨打", tint = p.terracotta, modifier = Modifier.size(12.dp))
                        Text("拨打", style = MaterialTheme.typography.labelSmall, color = p.terracotta)
                    }
                }
            }
        }
    }
}

@Composable
fun VendorDetailScreen(
    vendorName: String,
    uiState: MainUiState,
    onBack: () -> Unit,
    onEditVendor: (VendorSummary) -> Unit,
    onDissolveVendor: () -> Unit,
    onAddLoosePaymentForVendor: (String) -> Unit,
    onPullPaymentsToVendor: (List<Long>) -> Unit,
    onEditPayment: (PaymentEntity) -> Unit,
    onClearVendorFromPayment: (Long) -> Unit,
    onOpenProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current
    val summary = uiState.vendorByName(vendorName)

    if (summary == null) {
        Box(modifier.fillMaxSize().background(p.canvas), contentAlignment = Alignment.Center) {
            TextButton(onClick = onBack) { Text("未找到该商家分组，点此返回") }
        }
        return
    }

    var showPullDialog by remember { mutableStateOf(false) }
    var showDissolveDialog by remember { mutableStateOf(false) }

    val projNameMap = remember(uiState.projectSummaries) {
        uiState.projectSummaries.associate { it.project.id to it.project.name }
    }
    val candidatePayments = remember(uiState.payments, vendorName) {
        // Put loose payments with empty vendor first for effortless grouping
        uiState.payments
            .filter { it.vendorName.trim() != vendorName }
            .sortedWith(
                compareBy<PaymentEntity>(
                    { it.projectId != null },
                    { it.vendorName.isNotBlank() }
                ).thenByDescending { it.paidAt }
            )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
    ) {
        // Top AppBar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
                }
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onEditVendor(summary) }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "编辑店铺", tint = p.textSecondary)
                }
                IconButton(onClick = { showDissolveDialog = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "解散分组", tint = p.overrunRed)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Dark Card for this Merchant
            item(key = "vendor_hero") {
                HeroDarkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text("在本店累计实付", style = MaterialTheme.typography.bodySmall, color = p.heroMuted)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = MoneyFormat.formatYuan(summary.totalPaidNetFen),
                                style = MaterialTheme.typography.headlineLarge,
                                color = p.heroText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("消费汇总", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                            Text(
                                text = "${summary.payments.size} 笔",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = p.paidGreen
                            )
                            if (summary.remainingDueFen > 0L) {
                                Text(
                                    text = "待付 ${MoneyFormat.formatYuan(summary.remainingDueFen)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.dueOrange
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = "零星单笔 ${summary.loosePaymentsCount} 笔",
                            bg = Color.White.copy(alpha = 0.12f),
                            fg = p.heroText
                        )
                        if (summary.projects.isNotEmpty()) {
                            StatusPill(
                                text = "关联项目 ${summary.projects.size} 个",
                                bg = p.terracotta.copy(alpha = 0.30f),
                                fg = p.heroText
                            )
                        }
                    }
                }
            }

            // Store info & Contact bar
            if (summary.contact.isNotBlank() || summary.phone.isNotBlank() || summary.address.isNotBlank() || summary.note.isNotBlank()) {
                item(key = "vendor_info") {
                    SurfaceCard(contentPadding = 13) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                val contactLine = listOf(summary.contact, summary.phone)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (contactLine.isNotBlank()) {
                                    Text(contactLine, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                                }
                                if (summary.address.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(14.dp))
                                        Text(summary.address, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                                    }
                                }
                                if (summary.note.isNotBlank()) {
                                    Text(summary.note, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                                }
                            }
                            if (summary.phone.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(p.terracottaSoft)
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${summary.phone}")))
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "拨打", tint = p.terracotta, modifier = Modifier.size(15.dp))
                                    Text("拨打", style = MaterialTheme.typography.labelMedium, color = p.terracotta)
                                }
                            }
                        }
                    }
                }
            }

            // Quick actions row: + Add payment here & Pull existing loose payments
            item(key = "vendor_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onAddLoosePaymentForVendor(summary.name) },
                        colors = ButtonDefaults.buttonColors(containerColor = p.terracotta, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("在本店记一笔", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        enabled = candidatePayments.isNotEmpty(),
                        onClick = { showPullDialog = true },
                        border = BorderStroke(1.dp, p.border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("归并零星支出", color = p.textPrimary)
                    }
                }
            }

            // Linked Projects (if any)
            if (summary.projects.isNotEmpty()) {
                item(key = "sec_vendor_projects") {
                    SectionHeader(title = "本店关联项目（${summary.projects.size}）")
                }
                items(summary.projects, key = { "vp_${it.project.id}" }) { projSummary ->
                    ProjectProgressCard(
                        summary = projSummary,
                        onClick = { onOpenProject(projSummary.project.id) }
                    )
                }
            }

            // All payments at this store
            item(key = "sec_vendor_payments") {
                SectionHeader(title = "本店全部消费记录（${summary.payments.size} 笔）")
            }

            if (summary.payments.isEmpty()) {
                item(key = "empty_vp") {
                    SurfaceCard(contentPadding = 16) {
                        Text(
                            text = "这家店还没有消费记录。点上方「在本店记一笔」或「归并零星支出」把同店消费归集起来。",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted
                        )
                    }
                }
            } else {
                items(summary.payments, key = { "vpay_${it.id}" }) { pay ->
                    val payType = pay.paymentTypeEnum()
                    val cat = uiState.categoryById(pay.categoryId)
                    val projName = pay.projectId?.let { projNameMap[it] }
                    val attCount = uiState.paymentAttachmentsMap[pay.id].orEmpty().size
                    val canUnlinkDirect = pay.vendorName.trim() == summary.name

                    SurfaceCard(onClick = { onEditPayment(pay) }, contentPadding = 13) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (projName != null) "$projName · ${pay.stageLabel}" else pay.stageLabel.ifBlank { "零星支出" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (payType == PaymentType.LOOSE) {
                                        StatusPill("零星", p.chipBg, p.chipFg)
                                    } else if (payType == PaymentType.REFUND) {
                                        StatusPill("退款", p.paidGreenSoft, p.paidGreen)
                                    } else if (payType == PaymentType.ADDON) {
                                        StatusPill("增项", p.dueOrangeSoft, p.dueOrange)
                                    }
                                    if (attCount > 0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(12.dp))
                                            Text("$attCount", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = listOf(
                                        DateFormatters.formatDate(pay.paidAt),
                                        cat?.name.orEmpty(),
                                        pay.paymentMethod,
                                        pay.payer
                                    ).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted
                                )
                                if (pay.note.isNotBlank()) {
                                    Text(pay.note, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, maxLines = 2)
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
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
                                if (canUnlinkDirect) {
                                    IconButton(
                                        onClick = { onClearVendorFromPayment(pay.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.LinkOff,
                                            contentDescription = "移出本店",
                                            tint = p.textMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPullDialog) {
        val selectedIds = remember { mutableStateListOf<Long>() }
        AlertDialog(
            onDismissRequest = { showPullDialog = false },
            title = { Text("归并支出到「${summary.name}」") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("勾选同一家店买的零星单笔（优先列出未填商家的记录）：", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                    candidatePayments.forEach { pay ->
                        val checked = selectedIds.contains(pay.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(pay.id) else selectedIds.add(pay.id)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedIds.add(pay.id) else selectedIds.remove(pay.id)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pay.stageLabel.ifBlank { "零星支出" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = buildString {
                                    append(DateFormatters.formatDate(pay.paidAt))
                                    if (pay.vendorName.isNotBlank()) append(" · 原:${pay.vendorName}")
                                }
                                Text(sub, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                            Text(MoneyFormat.formatYuan(pay.amountFen), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedIds.isNotEmpty(),
                    onClick = {
                        onPullPaymentsToVendor(selectedIds.toList())
                        showPullDialog = false
                    }
                ) {
                    Text("归入本店 (${selectedIds.size})", color = p.terracotta, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPullDialog = false }) { Text("取消") }
            }
        )
    }

    if (showDissolveDialog) {
        AlertDialog(
            onDismissRequest = { showDissolveDialog = false },
            title = { Text("解散商家分组「${summary.name}」？") },
            text = { Text("仅移除店铺档案并清除对应账单的商家标记，所有支付记录与项目本身都会完整保留，不会删除金额。") },
            confirmButton = {
                TextButton(onClick = {
                    showDissolveDialog = false
                    onDissolveVendor()
                }) {
                    Text("确认解散", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDissolveDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
fun VendorEditorScreen(
    editingSummary: VendorSummary? = null,
    enableBackHandler: Boolean,
    onBack: (savedVendorName: String?) -> Unit,
    onSave: (oldName: String?, vendor: VendorEntity, onFinished: (String?) -> Unit) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var currentOriginalName by remember { mutableStateOf(editingSummary?.name) }
    var name by remember { mutableStateOf(editingSummary?.name ?: "") }
    var contact by remember { mutableStateOf(editingSummary?.contact ?: "") }
    var phone by remember { mutableStateOf(editingSummary?.phone ?: "") }
    var address by remember { mutableStateOf(editingSummary?.address ?: "") }
    var note by remember { mutableStateOf(editingSummary?.note ?: "") }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun currentSnapshot() = listOf(name.trim(), contact.trim(), phone.trim(), address.trim(), note.trim()).joinToString("|")
    var savedBaseline by remember { mutableStateOf(currentSnapshot()) }
    val hasUnsavedChanges = currentSnapshot() != savedBaseline

    fun attemptBack() {
        if (hasUnsavedChanges) showDiscardConfirm = true else onBack(currentOriginalName)
    }

    BackHandler(enabled = enableBackHandler) {
        attemptBack()
    }

    fun submit(andReturn: Boolean) {
        if (isSaving) return
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            errorMsg = "请填写商家/店铺名称"
            return
        }
        isSaving = true
        onSave(
            currentOriginalName,
            VendorEntity(
                name = cleaned,
                contact = contact.trim(),
                phone = phone.trim(),
                address = address.trim(),
                note = note.trim()
            )
        ) { savedName ->
            isSaving = false
            if (savedName != null) {
                currentOriginalName = savedName
                name = savedName
                savedBaseline = currentSnapshot()
                if (andReturn) onBack(savedName)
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { attemptBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
                }
                Text(
                    text = if (currentOriginalName == null) "新建商家 / 店铺分组" else "编辑商家信息",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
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
                            value = name,
                            onValueChange = { name = it; errorMsg = null },
                            label = { Text("商家 / 店铺名称（如 红星五金店 / 京东自营）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (currentOriginalName != null) {
                            Text(
                                text = "提示：修改名称会同步更新本店所有记录；若改为另一家已有店铺的名字，两家店的记录将自动合并。",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.textMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = contact,
                                onValueChange = { contact = it },
                                label = { Text("联系人（选填）") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("电话（选填）") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1.1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("摊位号 / 门店地址 / 平台店名（选填）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("备注（如 退换货政策 / 质保 / 老板微信名）") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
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
            text = { Text("当前店铺信息有未保存的改动，确定不保存直接返回吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onBack(currentOriginalName)
                }) {
                    Text("不保存返回", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("继续填写") }
            }
        )
    }
}

@Composable
fun BatchAssignVendorDialog(
    selectedCount: Int,
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onAssign: (vendorName: String, contact: String, phone: String, address: String) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var createNew by remember { mutableStateOf(uiState.vendorSummaries.isEmpty()) }
    var chosenExisting by remember { mutableStateOf(uiState.vendorSummaries.firstOrNull()?.name) }
    var newVendorName by remember { mutableStateOf("") }
    var newContact by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("同店组合 · 归属同一商家（$selectedCount 笔）") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "将选中的零星单笔标记为同一家店铺，保持零星属性不变，方便以后按店铺查找对账。",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.chipBg)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to "选已有商家", true to "新建店铺").forEach { (isNew, label) ->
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

                if (!createNew) {
                    if (uiState.vendorSummaries.isEmpty()) {
                        Text("还没有记录过商家，请点右侧「新建店铺」输入店名。", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            uiState.vendorSummaries.forEach { v ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { chosenExisting = v.name }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = chosenExisting == v.name,
                                        onClick = { chosenExisting = v.name }
                                    )
                                    Column {
                                        Text(v.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${v.payments.size} 笔 · ${MoneyFormat.formatYuan(v.totalPaidNetFen)}",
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
                        value = newVendorName,
                        onValueChange = { newVendorName = it; errorMsg = null },
                        label = { Text("店铺名称（如 红星五金建材店）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newContact,
                        onValueChange = { newContact = it },
                        label = { Text("联系人（选填）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("联系电话（选填）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newAddress,
                        onValueChange = { newAddress = it },
                        label = { Text("摊位/地址（选填）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (createNew) {
                    val cleaned = newVendorName.trim()
                    if (cleaned.isEmpty()) {
                        errorMsg = "请填写店铺名称"
                        return@TextButton
                    }
                    onAssign(cleaned, newContact.trim(), newPhone.trim(), newAddress.trim())
                } else {
                    val target = chosenExisting
                    if (target.isNullOrBlank()) {
                        errorMsg = "请选择一家已有店铺"
                        return@TextButton
                    }
                    onAssign(target, "", "", "")
                }
                onDismiss()
            }) {
                Text("确认归组", color = p.terracotta, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
