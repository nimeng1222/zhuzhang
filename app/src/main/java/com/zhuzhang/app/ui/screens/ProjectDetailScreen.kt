package com.zhuzhang.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.AttachmentOwnerType
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.AttachmentPickerStrip
import com.zhuzhang.app.ui.components.HeroDarkCard
import com.zhuzhang.app.ui.components.PaymentPlanDialog
import com.zhuzhang.app.ui.components.SectionHeader
import com.zhuzhang.app.ui.components.StackedProgressBar
import com.zhuzhang.app.ui.components.StatusPill
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailScreen(
    projectId: Long,
    uiState: MainUiState,
    attachmentManager: AttachmentManager,
    onBack: () -> Unit,
    onEditProject: () -> Unit,
    onToggleSettled: (Boolean) -> Unit,
    onDeleteProject: (deleteChildPayments: Boolean) -> Unit,
    onAddPayment: (PaymentType) -> Unit,
    onEditPayment: (PaymentEntity) -> Unit,
    onDetachPayment: (Long) -> Unit,
    onSavePlan: (PaymentPlanEntity) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onConfirmPlan: (PaymentPlanEntity) -> Unit,
    onPullLoosePayments: (paymentIds: List<Long>, asAddon: Boolean) -> Unit,
    onAddProjectAttachments: (List<Uri>) -> Unit,
    onDeleteAttachment: (AttachmentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current
    val summary = uiState.projectById(projectId)

    if (summary == null) {
        Box(modifier.fillMaxSize().background(p.canvas), contentAlignment = Alignment.Center) {
            TextButton(onClick = onBack) { Text("项目不存在，点此返回") }
        }
        return
    }

    val proj = summary.project
    val isSettled = proj.isSettled()

    var showPlanDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<PaymentPlanEntity?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPullLooseDialog by remember { mutableStateOf(false) }

    val pendingPlans = summary.plans.filter { it.status == PlanStatus.PENDING.name }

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
                    text = proj.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isSettled) p.paidGreenSoft else p.chipBg)
                        .clickable { onToggleSettled(!isSettled) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isSettled) "已结清 ✓" else "标记结清",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isSettled) p.paidGreen else p.textPrimary
                    )
                }
                IconButton(onClick = onEditProject) {
                    Icon(Icons.Rounded.Edit, contentDescription = "编辑项目", tint = p.textSecondary)
                }
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "删除项目", tint = p.overrunRed)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Project Hero Dark Card
            item(key = "proj_hero") {
                HeroDarkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = if (isSettled) "项目已结清 · 实付总额" else "待付尾款",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.heroMuted
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (isSettled) {
                                    MoneyFormat.formatYuan(summary.totalPaidNetFen)
                                } else {
                                    MoneyFormat.formatYuan(summary.remainingDueFen)
                                },
                                style = MaterialTheme.typography.headlineLarge,
                                color = if (isSettled) p.paidGreen else p.heroText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("累计已实付", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                            Text(
                                text = MoneyFormat.formatYuan(summary.totalPaidNetFen),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = p.paidGreen
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    StackedProgressBar(
                        paidFraction = summary.progressFraction,
                        dueFraction = if (isSettled) 0f else (1f - summary.progressFraction).coerceAtLeast(0f),
                        planFraction = 0f,
                        trackColor = p.heroTrack,
                        heightDp = 8
                    )

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = p.heroDivider)
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("原合同总价", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                            Text(
                                text = proj.contractTotalFen?.let { MoneyFormat.formatYuan(it) } ?: "未设定",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = p.heroText
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("合同内已付", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                            Text(
                                text = MoneyFormat.formatYuan(summary.contractPaidNetFen),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = p.heroText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("合同外增项", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                            Text(
                                text = MoneyFormat.formatYuan(summary.addonNetFen),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (summary.addonNetFen > 0L) p.dueOrange else p.heroText
                            )
                        }
                    }

                    if (summary.tags.isNotEmpty() || summary.category != null) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            summary.category?.let { cat ->
                                StatusPill(text = cat.name, bg = Color.White.copy(alpha = 0.12f), fg = p.heroText)
                            }
                            summary.tags.forEach { tag ->
                                StatusPill(text = "#${tag.name}", bg = p.terracotta.copy(alpha = 0.28f), fg = p.heroText)
                            }
                        }
                    }
                }
            }

            // Vendor Contact Card
            if (proj.vendorName.isNotBlank() || proj.vendorContact.isNotBlank() || proj.vendorPhone.isNotBlank() || proj.note.isNotBlank()) {
                item(key = "vendor_card") {
                    SurfaceCard(contentPadding = 13) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val titleLine = listOf(proj.vendorName, proj.vendorContact)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                    .ifBlank { "项目备注" }
                                Text(titleLine, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                                if (proj.vendorPhone.isNotBlank()) {
                                    Text(proj.vendorPhone, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                                }
                                if (proj.note.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(proj.note, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                                }
                            }
                            if (proj.vendorPhone.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(p.terracottaSoft)
                                        .clickable {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${proj.vendorPhone}"))
                                            runCatching { context.startActivity(dialIntent) }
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

            // Contract / Project Photos
            item(key = "proj_photos") {
                SurfaceCard(contentPadding = 13) {
                    Text(
                        text = "合同 / 报价单 / 验收照片（${summary.attachments.size}）",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    AttachmentPickerStrip(
                        attachmentManager = attachmentManager,
                        savedAttachments = summary.attachments,
                        onAddUris = onAddProjectAttachments,
                        onDeleteSaved = onDeleteAttachment
                    )
                }
            }

            // Pending Payment Plans
            item(key = "sec_plans") {
                SectionHeader(
                    title = "待付计划节点（${pendingPlans.size} 笔）",
                    actionText = "+ 添加计划",
                    onActionClick = {
                        editingPlan = null
                        showPlanDialog = true
                    }
                )
            }

            if (pendingPlans.isEmpty()) {
                item(key = "no_plans") {
                    SurfaceCard(
                        onClick = { editingPlan = null; showPlanDialog = true },
                        contentPadding = 13
                    ) {
                        Text(
                            text = if (isSettled) "项目已结清，无待付计划" else "可预先排好“中期款 / 尾款”节点与触发条件，付钱时一键确认入账。",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted
                        )
                    }
                }
            } else {
                items(pendingPlans, key = { "pp_${it.id}" }) { plan ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = p.dueCardBg,
                        border = BorderStroke(1.dp, p.dueOrange.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingPlan = plan
                                showPlanDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plan.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = p.textPrimary
                                )
                                val detail = listOfNotNull(
                                    plan.dueDate?.let { "预计 ${DateFormatters.formatDate(it)}" },
                                    plan.triggerCondition.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(detail, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = MoneyFormat.formatYuan(plan.amountFen),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = p.dueOrange
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(p.terracotta)
                                        .clickable { onConfirmPlan(plan) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text("确认已付", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Paid Timeline Header + Quick Actions
            item(key = "sec_paid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "已付记录（${summary.payments.size} 笔）",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.loosePayments.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(p.chipBg)
                                    .clickable { showPullLooseDialog = true }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(14.dp))
                                Text("归并零星", style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.terracottaSoft)
                                .clickable { onAddPayment(PaymentType.CONTRACT) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(14.dp))
                            Text("记一笔", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.terracotta)
                        }
                    }
                }
            }

            if (summary.payments.isEmpty()) {
                item(key = "no_payments") {
                    SurfaceCard(contentPadding = 16) {
                        Text("该项目还没有已付记录，点上方「记一笔」记录定金/首期款吧。", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                    }
                }
            } else {
                items(summary.payments, key = { "pay_${it.id}" }) { pay ->
                    val attCount = uiState.paymentAttachmentsMap[pay.id].orEmpty().size
                    val payType = pay.paymentTypeEnum()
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
                                        text = pay.stageLabel.ifBlank { "付款" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = p.textPrimary
                                    )
                                    if (payType == PaymentType.ADDON) {
                                        StatusPill(text = "增项", bg = p.dueOrangeSoft, fg = p.dueOrange)
                                    } else if (payType == PaymentType.REFUND) {
                                        StatusPill(text = "退款", bg = p.paidGreenSoft, fg = p.paidGreen)
                                    }
                                    if (attCount > 0) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(p.chipBg)
                                                .padding(horizontal = 5.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(11.dp))
                                            Text("$attCount", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = listOf(
                                        DateFormatters.formatDate(pay.paidAt),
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
                                IconButton(
                                    onClick = { onDetachPayment(pay.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.LinkOff,
                                        contentDescription = "移出项目",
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

    if (showPlanDialog) {
        PaymentPlanDialog(
            projectId = projectId,
            editingPlan = editingPlan,
            onDismiss = { showPlanDialog = false },
            onSave = onSavePlan,
            onDelete = onDeletePlan
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除项目「${proj.name}」") },
            text = { Text("该项目下共有 ${summary.payments.size} 笔支付记录。你希望怎么处理这些支付记录？") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        onDeleteProject(false)
                    }) {
                        Text("仅删项目（付款保留为零星）", color = p.terracotta, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        showDeleteDialog = false
                        onDeleteProject(true)
                    }) {
                        Text("连同全部付款一起删除", color = p.overrunRed)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }

    if (showPullLooseDialog) {
        val selectedIds = remember { mutableStateListOf<Long>() }
        var asAddon by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPullLooseDialog = false },
            title = { Text("归并零星支出到「${proj.name}」") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.loosePayments.forEach { loose ->
                        val checked = selectedIds.contains(loose.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(loose.id) else selectedIds.add(loose.id)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedIds.add(loose.id) else selectedIds.remove(loose.id)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(loose.stageLabel.ifBlank { "零星支出" }, style = MaterialTheme.typography.bodyMedium)
                                Text(DateFormatters.formatDate(loose.paidAt), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                            Text(MoneyFormat.formatYuan(loose.amountFen), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { asAddon = !asAddon },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = asAddon, onCheckedChange = { asAddon = it })
                        Text("归入为「合同外增项」（不扣原合同尾款）", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedIds.isNotEmpty(),
                    onClick = {
                        onPullLoosePayments(selectedIds.toList(), asAddon)
                        showPullLooseDialog = false
                    }
                ) {
                    Text("确认归入 (${selectedIds.size})", color = p.terracotta, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPullLooseDialog = false }) { Text("取消") }
            }
        )
    }
}
