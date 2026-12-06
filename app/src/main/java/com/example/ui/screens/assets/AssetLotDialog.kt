package com.example.ui.screens.assets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.data.local.entity.AssetUnit
import com.example.domain.asset.AssetValuationEngine
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.theme.expenseColor
import com.example.ui.theme.incomeColor
import com.example.util.AmountFormatter
import com.example.util.DateFormatter
import com.example.util.NumberToWords
import com.example.util.SafeMath

data class AssetLotSubmission(
    val type: AssetTransactionType,
    val quantity: Double,
    val unitPrice: Long,
    val feeAmount: Long,
    val date: Long,
    val note: String?,
    val linkToBankAccountId: Long?,
    val updateCurrentPrice: Boolean
)

@Composable
fun AssetLotDialog(
    type: AssetTransactionType,
    assetName: String,
    unit: AssetUnit,
    currentHoldingQty: Double,
    defaultUnitPrice: Long,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSubmit: (AssetLotSubmission) -> Unit
) {
    val isBuy = type == AssetTransactionType.BUY
    var quantityInput by remember { mutableStateOf("") }
    var unitPriceDigits by remember(defaultUnitPrice) {
        mutableStateOf(if (defaultUnitPrice > 0L) defaultUnitPrice.toString() else "")
    }
    var feeDigits by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var selectedDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var linkToBank by remember { mutableStateOf(false) }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var updateCurrentPrice by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }

    val parsedQty = AssetFormatters.parseDecimalInput(quantityInput)
    val parsedPrice = AmountFormatter.parseAmount(unitPriceDigits)
    val parsedFee = AmountFormatter.parseAmount(feeDigits)

    val estimatedTotalRial = if (parsedQty != null && parsedQty > 0.0 && parsedPrice > 0L) {
        val gross = AssetValuationEngine.safeDoubleToLong(parsedQty * parsedPrice.toDouble())
        if (isBuy) SafeMath.safeAdd(gross, parsedFee) else maxOf(0L, SafeMath.safeSubtract(gross, parsedFee))
    } else {
        0L
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBuy) "ثبت خرید جدید ($assetName)" else "ثبت فروش ($assetName)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isBuy) {
                    Text(
                        text = "موجودی قابل فروش: ${AssetFormatters.formatQuantity(currentHoldingQty, unit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!localError.isNullOrBlank()) {
                    Text(
                        text = localError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = quantityInput,
                    onValueChange = {
                        quantityInput = it
                        localError = null
                    },
                    label = { Text("مقدار (${unit.persianLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lot_quantity_input")
                )

                OutlinedTextField(
                    value = unitPriceDigits,
                    onValueChange = {
                        unitPriceDigits = AmountFormatter.sanitizeAmountDigits(it)
                        localError = null
                    },
                    label = { Text("قیمت هر ${unit.persianLabel} (ریال)") },
                    singleLine = true,
                    visualTransformation = PersianAmountVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lot_price_input")
                )
                if (parsedPrice > 0L) {
                    Text(
                        text = NumberToWords.convert(parsedPrice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = feeDigits,
                    onValueChange = { feeDigits = AmountFormatter.sanitizeAmountDigits(it) },
                    label = { Text("اجرت / کارمزد (ریال - اختیاری)") },
                    singleLine = true,
                    visualTransformation = PersianAmountVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                if (estimatedTotalRial > 0L) {
                    Text(
                        text = "مبلغ کل ${if (isBuy) "پرداختی" else "دریافتی"}: ${AmountFormatter.format(estimatedTotalRial, true)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تاریخ معامله",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = DateFormatter.formatMedium(selectedDate),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "انتخاب تاریخ",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { updateCurrentPrice = !updateCurrentPrice },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = updateCurrentPrice,
                        onCheckedChange = { updateCurrentPrice = it }
                    )
                    Text(
                        text = "بروزرسانی نرخ فعلی دارایی با این قیمت",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (accounts.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { linkToBank = !linkToBank },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = linkToBank,
                            onCheckedChange = { linkToBank = it },
                            modifier = Modifier.testTag("lot_link_bank_checkbox")
                        )
                        Text(
                            text = if (isBuy) "کسر مبلغ کل از حساب بانکی" else "واریز مبلغ فروش به حساب بانکی",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (linkToBank) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(accounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.name) }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("یادداشت (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = parsedQty
                    if (qty == null || qty <= 0.0) {
                        localError = "لطفاً مقدار معتبر وارد کنید."
                        return@Button
                    }
                    if (!isBuy && qty > currentHoldingQty + 1e-6) {
                        localError = "مقدار فروش نمی‌تواند بیشتر از موجودی فعلی باشد."
                        return@Button
                    }
                    if (parsedPrice <= 0L) {
                        localError = "لطفاً قیمت واحد معتبر وارد کنید."
                        return@Button
                    }
                    onSubmit(
                        AssetLotSubmission(
                            type = type,
                            quantity = qty,
                            unitPrice = parsedPrice,
                            feeAmount = parsedFee,
                            date = selectedDate,
                            note = noteInput.trim().takeIf { it.isNotEmpty() },
                            linkToBankAccountId = if (linkToBank) selectedAccountId else null,
                            updateCurrentPrice = updateCurrentPrice
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBuy) MaterialTheme.incomeColor else MaterialTheme.expenseColor
                ),
                modifier = Modifier.testTag("lot_confirm_button")
            ) {
                Text(if (isBuy) "ثبت خرید" else "ثبت فروش")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialTimestamp = selectedDate,
            onDateSelected = {
                selectedDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
