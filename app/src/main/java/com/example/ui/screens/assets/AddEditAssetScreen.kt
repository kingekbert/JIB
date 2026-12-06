package com.example.ui.screens.assets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetUnit
import com.example.data.remote.MarketCatalog
import com.example.ui.components.AppSurfaceCard
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.util.AmountFormatter
import com.example.util.DateFormatter
import com.example.util.NumberToWords

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditAssetScreen(
    viewModel: AddEditAssetViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            onNavigateBack()
        }
    }

    val categoryPresets = remember(uiState.category) {
        MarketCatalog.presetsForCategory(uiState.category)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditMode) "ویرایش دارایی" else "افزودن دارایی جدید",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("add_asset_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Error banner
            if (!uiState.errorMessage.isNullOrBlank()) {
                item(key = "error_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Category selector
            item(key = "category_section") {
                AppSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "نوع دارایی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AssetCategory.entries, key = { it.name }) { cat ->
                                FilterChip(
                                    selected = uiState.category == cat,
                                    onClick = { viewModel.selectCategory(cat) },
                                    label = { Text(cat.persianLabel) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = cat.iconVector(),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("add_asset_cat_${cat.name}")
                                )
                            }
                        }

                        if (categoryPresets.isNotEmpty() && !uiState.isEditMode) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "انتخاب سریع (با پشتیبانی قیمت روز):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(categoryPresets, key = { it.id }) { preset ->
                                    SuggestionChip(
                                        onClick = { viewModel.applyPreset(preset) },
                                        label = { Text(preset.name) },
                                        modifier = Modifier.testTag("preset_${preset.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Core Asset Details
            item(key = "details_section") {
                AppSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "مشخصات دارایی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = uiState.name,
                            onValueChange = viewModel::updateName,
                            label = { Text("نام دارایی (مثلاً طلای آب‌شده یا سهام فملی)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_asset_name_input")
                        )

                        if (uiState.category != AssetCategory.CUSTOM) {
                            val symbolLabel = if (uiState.category == AssetCategory.STOCK) {
                                "نماد بورسی (مثلاً فملی، عیار، فولاد)"
                            } else {
                                "کد نماد جهت قیمت‌گذاری آنلاین (اختیاری)"
                            }
                            OutlinedTextField(
                                value = uiState.symbol,
                                onValueChange = viewModel::updateSymbol,
                                label = { Text(symbolLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_asset_symbol_input")
                            )
                        }

                        Text(
                            text = "واحد اندازه‌گیری",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AssetUnit.entries, key = { it.name }) { unit ->
                                FilterChip(
                                    selected = uiState.unit == unit,
                                    onClick = { viewModel.updateUnit(unit) },
                                    label = { Text(unit.persianLabel) },
                                    modifier = Modifier.testTag("add_asset_unit_${unit.name}")
                                )
                            }
                        }

                        if (uiState.category == AssetCategory.GOLD || uiState.category == AssetCategory.SILVER) {
                            OutlinedTextField(
                                value = uiState.purityInput,
                                onValueChange = viewModel::updatePurity,
                                label = { Text("عیار (مثلاً ۷۵۰ برای طلای ۱۸ عیار یا ۹۹۹ برای نقره)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_asset_purity_input")
                            )
                        }

                        OutlinedTextField(
                            value = uiState.currentUnitPriceDigits,
                            onValueChange = viewModel::updateCurrentPrice,
                            label = { Text("قیمت فعلی هر ${uiState.unit.persianLabel} (ریال)") },
                            singleLine = true,
                            visualTransformation = PersianAmountVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_asset_current_price_input")
                        )
                        val parsedCur = AmountFormatter.parseAmount(uiState.currentUnitPriceDigits)
                        if (parsedCur > 0L) {
                            Text(
                                text = NumberToWords.convert(parsedCur),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Optional Initial Purchase Lot (only in Create mode)
            if (!uiState.isEditMode) {
                item(key = "initial_lot_section") {
                    AppSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ثبت خرید اولیه (موجودی فعلی)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "می‌توانید بعداً خریدهای پله‌ای بیشتر اضافه کنید",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.includeInitialLot,
                                    onCheckedChange = viewModel::toggleIncludeInitialLot,
                                    modifier = Modifier.testTag("add_asset_initial_lot_switch")
                                )
                            }

                            if (uiState.includeInitialLot) {
                                OutlinedTextField(
                                    value = uiState.initialQuantityInput,
                                    onValueChange = viewModel::updateInitialQuantity,
                                    label = { Text("مقدار (${uiState.unit.persianLabel}) — مثلاً 4.5") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_asset_qty_input")
                                )

                                OutlinedTextField(
                                    value = uiState.initialBuyPriceDigits,
                                    onValueChange = viewModel::updateInitialBuyPrice,
                                    label = { Text("قیمت واحد خرید (ریال)") },
                                    singleLine = true,
                                    visualTransformation = PersianAmountVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_asset_buy_price_input")
                                )
                                val parsedBuy = AmountFormatter.parseAmount(uiState.initialBuyPriceDigits)
                                if (parsedBuy > 0L) {
                                    Text(
                                        text = NumberToWords.convert(parsedBuy),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                OutlinedTextField(
                                    value = uiState.initialFeeDigits,
                                    onValueChange = viewModel::updateInitialFee,
                                    label = { Text("اجرت / کارمزد خرید (ریال - اختیاری)") },
                                    singleLine = true,
                                    visualTransformation = PersianAmountVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_asset_fee_input")
                                )

                                OutlinedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showDatePicker = true }
                                        .testTag("add_asset_date_picker")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "تاریخ خرید",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = DateFormatter.formatMedium(uiState.initialDate),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = "انتخاب تاریخ",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                if (uiState.accounts.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleLinkToBankAccount(!uiState.linkToBankAccount) },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = uiState.linkToBankAccount,
                                            onCheckedChange = viewModel::toggleLinkToBankAccount,
                                            modifier = Modifier.testTag("add_asset_link_bank_checkbox")
                                        )
                                        Column {
                                            Text(
                                                text = "کسر مبلغ کل خرید از حساب بانکی",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "یک تراکنش هزینه متناظر در حساب انتخاب‌شده ثبت می‌شود",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (uiState.linkToBankAccount) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(uiState.accounts, key = { it.id }) { acc ->
                                                FilterChip(
                                                    selected = uiState.selectedAccountId == acc.id,
                                                    onClick = { viewModel.selectAccount(acc.id) },
                                                    label = { Text(acc.name) }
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

            // Extra Metadata (storage, reference code, note)
            item(key = "metadata_section") {
                AppSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "جزئیات تکمیلی (اختیاری)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = uiState.storageLocation,
                            onValueChange = viewModel::updateStorageLocation,
                            label = { Text("محل نگهداری (صندوق امانات، کارگزاری، کیف‌پول...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = uiState.referenceCode,
                            onValueChange = viewModel::updateReferenceCode,
                            label = { Text("شماره انگ / کد پیگیری / شماره فاکتور") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = uiState.note,
                            onValueChange = viewModel::updateNote,
                            label = { Text("یادداشت") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Save Button
            item(key = "save_button") {
                Button(
                    onClick = { viewModel.save() },
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("add_asset_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isEditMode) "ذخیره تغییرات" else "ثبت دارایی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialTimestamp = uiState.initialDate,
            onDateSelected = { selected ->
                viewModel.updateInitialDate(selected)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
