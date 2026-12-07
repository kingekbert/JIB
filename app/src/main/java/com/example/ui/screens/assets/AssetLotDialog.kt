package com.example.ui.screens.assets

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.data.local.entity.AssetUnit
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.theme.expenseColor
import com.example.ui.theme.incomeColor
import com.example.util.AmountFormatter
import com.example.util.DateFormatter
import com.example.util.NumberToWords

data class AssetLotSubmission(
    val type: AssetTransactionType,
    val quantity: Double,
    val unitPrice: Long,
    val feeAmount: Long,
    val date: Long,
    val note: String?,
    val linkToBankAccountId: Long?,
    val updateCurrentPrice: Boolean,
    val syncLinkedBankTransaction: Boolean = true
)

@Composable
fun AssetLotDialog(
    type: AssetTransactionType,
    assetName: String,
    unit: AssetUnit,
    currentHoldingQty: Double,
    defaultUnitPrice: Long,
    accounts: List<AccountEntity>,
    editingTx: AssetTransactionEntity? = null,
    onDismiss: () -> Unit,
    onSubmit: (AssetLotSubmission) -> Unit
) {
    val isEditMode = editingTx != null
    var selectedType by remember(editingTx?.id, type) {
        mutableStateOf(editingTx?.type ?: type)
    }
    val isBuy = selectedType == AssetTransactionType.BUY

    var priceMode by remember(editingTx?.id) { mutableStateOf(AssetPriceInputMode.UNIT_PRICE) }
    var quantityInput by remember(editingTx?.id) {
        mutableStateOf(editingTx?.let { AssetFormatters.formatEditableDecimal(it.quantity) } ?: "")
    }
    var unitPriceDigits by remember(editingTx?.id, defaultUnitPrice) {
        val initial = editingTx?.unitPrice ?: defaultUnitPrice
        mutableStateOf(if (initial > 0L) initial.toString() else "")
    }
    var totalAmountDigits by remember(editingTx?.id) {
        val initialTotal = editingTx?.let {
            AssetFormatters.computeTotalFromUnitPrice(
                quantity = it.quantity,
                unitPriceRial = it.unitPrice,
                feeAmountRial = it.feeAmount,
                isBuy = it.type == AssetTransactionType.BUY
            )
        } ?: 0L
        mutableStateOf(if (initialTotal > 0L) initialTotal.toString() else "")
    }
    var feeDigits by remember(editingTx?.id) {
        mutableStateOf(editingTx?.feeAmount?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var noteInput by remember(editingTx?.id) { mutableStateOf(editingTx?.note.orEmpty()) }
    var selectedDate by remember(editingTx?.id) {
        mutableLongStateOf(editingTx?.date ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var linkToBank by remember(editingTx?.id) { mutableStateOf(false) }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var syncLinkedBankTx by remember(editingTx?.id) { mutableStateOf(true) }
    var updateCurrentPrice by remember(editingTx?.id) { mutableStateOf(!isEditMode) }
    var localError by remember { mutableStateOf<String?>(null) }

    val parsedQty = AssetFormatters.parseDecimalInput(quantityInput)
    val parsedFee = AmountFormatter.parseAmount(feeDigits)
    val parsedUnitPriceInput = AmountFormatter.parseAmount(unitPriceDigits)
    val parsedTotalInput = AmountFormatter.parseAmount(totalAmountDigits)

    val effectiveUnitPrice: Long = when (priceMode) {
        AssetPriceInputMode.UNIT_PRICE -> parsedUnitPriceInput
        AssetPriceInputMode.TOTAL_AMOUNT -> {
            if (parsedQty != null && parsedQty > 0.0) {
                AssetFormatters.computeUnitPriceFromTotal(
                    quantity = parsedQty,
                    totalAmountRial = parsedTotalInput,
                    feeAmountRial = parsedFee,
                    isBuy = isBuy
                ) ?: 0L
            } else {
                0L
            }
        }
    }

    val effectiveTotalRial: Long = when (priceMode) {
        AssetPriceInputMode.UNIT_PRICE -> {
            if (parsedQty != null && parsedQty > 0.0 && parsedUnitPriceInput > 0L) {
                AssetFormatters.computeTotalFromUnitPrice(parsedQty, parsedUnitPriceInput, parsedFee, isBuy)
            } else {
                0L
            }
        }
        AssetPriceInputMode.TOTAL_AMOUNT -> parsedTotalInput
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    isEditMode -> "ویرایش معامله ($assetName)"
                    isBuy -> "ثبت خرید ($assetName)"
                    else -> "ثبت فروش ($assetName)"
                },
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
                if (isEditMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LotTypePill(
                            label = "خرید",
                            selected = isBuy,
                            activeColor = MaterialTheme.incomeColor,
                            onClick = {
                                selectedType = AssetTransactionType.BUY
                                localError = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lot_type_buy")
                        )
                        LotTypePill(
                            label = "فروش",
                            selected = !isBuy,
                            activeColor = MaterialTheme.expenseColor,
                            onClick = {
                                selectedType = AssetTransactionType.SELL
                                localError = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lot_type_sell")
                        )
                    }
                } else if (!isBuy) {
                    Text(
                        text = "موجودی قابل فروش: ${AssetFormatters.formatQuantity(currentHoldingQty, unit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!localError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = localError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Pricing mode toggle (Unit Price vs Total Paid/Received)
                PriceInputModeSwitcher(
                    mode = priceMode,
                    isBuy = isBuy,
                    onModeSelected = { targetMode ->
                        if (targetMode != priceMode) {
                            if (targetMode == AssetPriceInputMode.TOTAL_AMOUNT) {
                                if (effectiveTotalRial > 0L) {
                                    totalAmountDigits = effectiveTotalRial.toString()
                                }
                            } else {
                                if (effectiveUnitPrice > 0L) {
                                    unitPriceDigits = effectiveUnitPrice.toString()
                                }
                            }
                            priceMode = targetMode
                            localError = null
                        }
                    }
                )

                OutlinedTextField(
                    value = quantityInput,
                    onValueChange = {
                        quantityInput = it
                        localError = null
                    },
                    label = { Text("مقدار (${unit.persianLabel})") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lot_quantity_input")
                )

                if (priceMode == AssetPriceInputMode.UNIT_PRICE) {
                    OutlinedTextField(
                        value = unitPriceDigits,
                        onValueChange = {
                            unitPriceDigits = AmountFormatter.sanitizeAmountDigits(it)
                            localError = null
                        },
                        label = { Text("قیمت هر ${unit.persianLabel} (ریال)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = PersianAmountVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lot_price_input")
                    )
                    if (parsedUnitPriceInput > 0L) {
                        Text(
                            text = NumberToWords.convert(parsedUnitPriceInput),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = totalAmountDigits,
                        onValueChange = {
                            totalAmountDigits = AmountFormatter.sanitizeAmountDigits(it)
                            localError = null
                        },
                        label = {
                            Text(if (isBuy) "مبلغ کل پرداختی (ریال)" else "مبلغ کل دریافتی (ریال)")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = PersianAmountVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lot_total_amount_input")
                    )
                    if (parsedTotalInput > 0L) {
                        Text(
                            text = NumberToWords.convert(parsedTotalInput),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Live auto-calculated feedback banner
                if (priceMode == AssetPriceInputMode.TOTAL_AMOUNT && effectiveUnitPrice > 0L) {
                    CalculatedPriceSummaryPill(
                        label = "قیمت محاسبه‌شده هر ${unit.persianLabel}",
                        value = AmountFormatter.format(effectiveUnitPrice, true)
                    )
                } else if (priceMode == AssetPriceInputMode.UNIT_PRICE && effectiveTotalRial > 0L) {
                    CalculatedPriceSummaryPill(
                        label = if (isBuy) "مبلغ کل پرداختی" else "مبلغ کل دریافتی",
                        value = AmountFormatter.format(effectiveTotalRial, true)
                    )
                }

                OutlinedTextField(
                    value = feeDigits,
                    onValueChange = {
                        feeDigits = AmountFormatter.sanitizeAmountDigits(it)
                        localError = null
                    },
                    label = { Text("اجرت / کارمزد (ریال - اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = PersianAmountVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedCard(
                    shape = RoundedCornerShape(12.dp),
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

                if (isEditMode && editingTx?.linkedBankTransactionId != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { syncLinkedBankTx = !syncLinkedBankTx },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = syncLinkedBankTx,
                            onCheckedChange = { syncLinkedBankTx = it }
                        )
                        Text(
                            text = "بروزرسانی خودکار تراکنش بانکی مرتبط",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else if (!isEditMode && accounts.isNotEmpty()) {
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
                    shape = RoundedCornerShape(12.dp),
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
                    if (!isEditMode && !isBuy && qty > currentHoldingQty + 1e-6) {
                        localError = "مقدار فروش نمی‌تواند بیشتر از موجودی فعلی باشد."
                        return@Button
                    }
                    if (priceMode == AssetPriceInputMode.TOTAL_AMOUNT) {
                        if (parsedTotalInput <= 0L) {
                            localError = "لطفاً مبلغ کل معامله را وارد کنید."
                            return@Button
                        }
                        if (isBuy && parsedFee >= parsedTotalInput) {
                            localError = "کارمزد نمی‌تواند بیشتر یا مساوی مبلغ کل پرداختی باشد."
                            return@Button
                        }
                    }
                    if (effectiveUnitPrice <= 0L) {
                        localError = "لطفاً قیمت معتبر وارد کنید."
                        return@Button
                    }
                    onSubmit(
                        AssetLotSubmission(
                            type = selectedType,
                            quantity = qty,
                            unitPrice = effectiveUnitPrice,
                            feeAmount = parsedFee,
                            date = selectedDate,
                            note = noteInput.trim().takeIf { it.isNotEmpty() },
                            linkToBankAccountId = if (!isEditMode && linkToBank) selectedAccountId else null,
                            updateCurrentPrice = updateCurrentPrice,
                            syncLinkedBankTransaction = syncLinkedBankTx
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBuy) MaterialTheme.incomeColor else MaterialTheme.expenseColor
                ),
                modifier = Modifier.testTag("lot_confirm_button")
            ) {
                Text(
                    when {
                        isEditMode -> "ذخیره تغییرات"
                        isBuy -> "ثبت خرید"
                        else -> "ثبت فروش"
                    }
                )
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

@Composable
fun PriceInputModeSwitcher(
    mode: AssetPriceInputMode,
    isBuy: Boolean,
    onModeSelected: (AssetPriceInputMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val unitSelected = mode == AssetPriceInputMode.UNIT_PRICE
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onModeSelected(AssetPriceInputMode.UNIT_PRICE) }
                    .testTag("price_mode_unit"),
                shape = RoundedCornerShape(10.dp),
                color = if (unitSelected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                shadowElevation = if (unitSelected) 1.dp else 0.dp
            ) {
                Text(
                    text = "قیمت واحد",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (unitSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (unitSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                )
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onModeSelected(AssetPriceInputMode.TOTAL_AMOUNT) }
                    .testTag("price_mode_total"),
                shape = RoundedCornerShape(10.dp),
                color = if (!unitSelected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                shadowElevation = if (!unitSelected) 1.dp else 0.dp
            ) {
                Text(
                    text = if (isBuy) "مبلغ کل پرداختی" else "مبلغ کل دریافتی",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (!unitSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (!unitSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                )
            }
        }
    }
}

@Composable
fun CalculatedPriceSummaryPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LotTypePill(
    label: String,
    selected: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.7.dp,
            color = if (selected) activeColor else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
}
