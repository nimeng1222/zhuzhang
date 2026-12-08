package com.zhuzhang.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@Composable
fun DepositRefundDialog(
    deposit: PaymentEntity,
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onConfirmRefund: (
        actualRefundFen: Long,
        refundedAt: Long,
        paymentMethod: String,
        payer: String,
        note: String
    ) -> Unit
) {
    val p = ZhuZhangTheme.palette
    var amountText by remember { mutableStateOf(MoneyFormat.fenToEditString(deposit.amountFen)) }
    var refundedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val methods = uiState.config.paymentMethodList().ifEmpty { listOf("微信支付", "银行卡") }
    var selectedMethod by remember { mutableStateOf(deposit.paymentMethod.ifBlank { methods.first() }) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认退回押金 · ${deposit.stageLabel.ifBlank { "押金" }}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "原缴押金 ${MoneyFormat.formatYuan(deposit.amountFen)}。确认后将自动生成一笔退款冲减流水，并清除待退提醒（如有扣费可修改实退金额）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("实际退回金额（元）") },
                    prefix = { Text("¥ ", fontWeight = FontWeight.Bold, color = p.paidGreen) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = "退回日期",
                    epochMillis = refundedAt,
                    onDateSelected = { refundedAt = it }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(methods) { m ->
                        FilterChip(
                            selected = selectedMethod == m,
                            onClick = { selectedMethod = m },
                            label = { Text(m) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（如 验收通过全额退回 / 扣清运费200）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val fen = MoneyFormat.parseYuanToFen(amountText)
                if (fen == null || fen <= 0L) {
                    errorMsg = "请输入大于 0 的退回金额"
                    return@TextButton
                }
                onConfirmRefund(fen, refundedAt, selectedMethod, deposit.payer, note.trim())
                onDismiss()
            }) {
                Text("确认已退并冲减", color = p.paidGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
