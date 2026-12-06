package com.example.ui.screens.assets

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.domain.asset.AssetValuation
import com.example.domain.asset.AssetValuationEngine
import com.example.ui.components.AppSurfaceCard
import com.example.ui.theme.expenseColor
import com.example.ui.theme.incomeColor
import com.example.util.AmountFormatter
import com.example.util.BalancePrivacyState
import com.example.util.DateFormatter
import com.example.util.SafeMath
import com.example.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetDetailScreen(
    viewModel: AssetDetailViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToEditAsset: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val isBalanceHidden by BalancePrivacyState.isBalanceHidden.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeLotDialogType by remember { mutableStateOf<AssetTransactionType?>(null) }
    var showEditPriceDialog by remember { mutableStateOf(false) }
    var showDeleteAssetDialog by remember { mutableStateOf(false) }
    var lotToDelete by remember { mutableStateOf<AssetTransactionEntity?>(null) }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val valuation = uiState.valuation

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = valuation?.asset?.name ?: "جزئیات دارایی",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("asset_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                actions = {
                    if (valuation != null) {
                        IconButton(
                            onClick = { viewModel.refreshSingleAssetPrice() },
                            enabled = !uiState.isRefreshingPrice,
                            modifier = Modifier.testTag("asset_detail_refresh_button")
                        ) {
                            if (uiState.isRefreshingPrice) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "بروزرسانی نرخ"
                                )
                            }
                        }
                        IconButton(
                            onClick = { onNavigateToEditAsset(valuation.asset.id) },
                            modifier = Modifier.testTag("asset_detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "ویرایش دارایی"
                            )
                        }
                        IconButton(
                            onClick = { showDeleteAssetDialog = true },
                            modifier = Modifier.testTag("asset_detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "حذف دارایی",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (valuation == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "دارایی مورد نظر یافت نشد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val asset = valuation.asset
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "valuation_summary") {
                    AssetValuationSummaryCard(
                        valuation = valuation,
                        isBalanceHidden = isBalanceHidden,
                        onEditPriceClick = { showEditPriceDialog = true }
                    )
                }

                item(key = "buy_sell_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { activeLotDialogType = AssetTransactionType.BUY },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.incomeColor),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("asset_detail_buy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ثبت خرید جدید", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { activeLotDialogType = AssetTransactionType.SELL },
                            enabled = valuation.holdingQuantity > AssetValuationEngine.QUANTITY_EPSILON,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("asset_detail_sell_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sell,
                                contentDescription = null,
                                tint = MaterialTheme.expenseColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ثبت فروش",
                                fontWeight = FontWeight.Bold,
                                color = if (valuation.holdingQuantity > AssetValuationEngine.QUANTITY_EPSILON) {
                                    MaterialTheme.expenseColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                if (asset.purity != null || !asset.symbol.isNullOrBlank() ||
                    !asset.storageLocation.isNullOrBlank() || !asset.referenceCode.isNullOrBlank() ||
                    !asset.note.isNullOrBlank()
                ) {
                    item(key = "metadata_card") {
                        AppSurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "مشخصات و یادداشت",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                asset.symbol?.let { MetricRow("نماد / کد قیمت‌گذاری", it) }
                                asset.purity?.let { MetricRow("عیار", it.toString().toPersianDigits()) }
                                asset.storageLocation?.let { MetricRow("محل نگهداری", it) }
                                asset.referenceCode?.let { MetricRow("شماره انگ / کد پیگیری", it) }
                                asset.note?.let { MetricRow("یادداشت", it) }
                            }
                        }
                    }
                }

                item(key = "history_header") {
                    Text(
                        text = "تاریخچه خرید و فروش (${uiState.transactions.size.toString().toPersianDigits()})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (uiState.transactions.isEmpty()) {
                    item(key = "empty_lots") {
                        AppSurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = "هنوز هیچ خرید یا فروشی برای این دارایی ثبت نشده است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.transactions, key = { it.id }) { tx ->
                        AssetLotRowCard(
                            tx = tx,
                            unitLabel = asset.unit.persianLabel,
                            isBalanceHidden = isBalanceHidden,
                            onDeleteClick = { lotToDelete = tx }
                        )
                    }
                }
            }
        }
    }

    if (activeLotDialogType != null && valuation != null) {
        AssetLotDialog(
            type = activeLotDialogType!!,
            assetName = valuation.asset.name,
            unit = valuation.asset.unit,
            currentHoldingQty = valuation.holdingQuantity,
            defaultUnitPrice = valuation.asset.currentUnitPrice,
            accounts = uiState.accounts,
            onDismiss = { activeLotDialogType = null },
            onSubmit = { submission ->
                viewModel.submitLot(submission)
                activeLotDialogType = null
            }
        )
    }

    if (showEditPriceDialog && valuation != null) {
        QuickEditAssetPriceDialog(
            assetName = valuation.asset.name,
            unitLabel = valuation.asset.unit.persianLabel,
            currentPriceRial = valuation.asset.currentUnitPrice,
            onDismiss = { showEditPriceDialog = false },
            onConfirm = { newPrice ->
                viewModel.updateManualPrice(newPrice)
                showEditPriceDialog = false
            }
        )
    }

    if (showDeleteAssetDialog && valuation != null) {
        AlertDialog(
            onDismissRequest = { showDeleteAssetDialog = false },
            title = { Text("حذف دارایی", fontWeight = FontWeight.Bold) },
            text = {
                Text("آیا از حذف «${valuation.asset.name}» و کل تاریخچه خرید و فروش آن مطمئن هستید؟ تراکنش‌های بانکی مرتبط حذف نمی‌شوند.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAssetDialog = false
                        viewModel.deleteAsset()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAssetDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    lotToDelete?.let { tx ->
        var alsoDeleteBankTx by remember(tx.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { lotToDelete = null },
            title = { Text("حذف معامله", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("آیا این رکورد ${tx.type.persianLabel} حذف شود؟ میانگین خرید و سود/زیان مجدداً محاسبه می‌شود.")
                    if (tx.linkedBankTransactionId != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoDeleteBankTx = !alsoDeleteBankTx },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = alsoDeleteBankTx,
                                onCheckedChange = { alsoDeleteBankTx = it }
                            )
                            Text(
                                text = "تراکنش بانکی مرتبط نیز حذف شود",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteLot(tx, alsoDeleteBankTx)
                        lotToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { lotToDelete = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun AssetValuationSummaryCard(
    valuation: AssetValuation,
    isBalanceHidden: Boolean,
    onEditPriceClick: () -> Unit
) {
    val asset = valuation.asset
    val catColor = assetCategoryColor(asset.category)
    val unrealizedColor = when {
        valuation.unrealizedPnl > 0L -> MaterialTheme.incomeColor
        valuation.unrealizedPnl < 0L -> MaterialTheme.expenseColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    val realizedColor = when {
        valuation.realizedPnl > 0L -> MaterialTheme.incomeColor
        valuation.realizedPnl < 0L -> MaterialTheme.expenseColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    AppSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(catColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = asset.category.iconVector(),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = asset.category.persianLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = catColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = AssetFormatters.formatQuantity(valuation.holdingQuantity, asset.unit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "ارزش روز",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isBalanceHidden) "••••••" else AmountFormatter.format(valuation.currentMarketValue, true),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!isBalanceHidden && valuation.currentValueUsd != null) {
                        Text(
                            text = "≈ ${AssetFormatters.formatUsd(valuation.currentValueUsd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نرخ فعلی هر ${asset.unit.persianLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (asset.currentUnitPrice > 0L) {
                            AmountFormatter.format(asset.currentUnitPrice, true)
                        } else {
                            "ثبت نشده"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (asset.lastPriceUpdatedAt != null) {
                        val sourcePart = asset.priceSource?.let { " ($it)" }.orEmpty()
                        Text(
                            text = "${DateFormatter.formatDateTime(asset.lastPriceUpdatedAt)}$sourcePart",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onEditPriceClick,
                    modifier = Modifier.testTag("asset_detail_manual_price_btn")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ویرایش دستی")
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            MetricRow(
                label = "میانگین موزون قیمت خرید",
                value = if (isBalanceHidden) "••••" else AmountFormatter.format(valuation.averageBuyPrice, true)
            )
            if (valuation.breakEvenSellPrice > 0L && valuation.breakEvenSellPrice != valuation.averageBuyPrice) {
                MetricRow(
                    label = "نقطه سر‌به‌سر فروش (با احتساب کارمزد)",
                    value = if (isBalanceHidden) "••••" else AmountFormatter.format(valuation.breakEvenSellPrice, true)
                )
            }
            MetricRow(
                label = "بهای تمام‌شده موجودی فعلی",
                value = if (isBalanceHidden) "••••" else AmountFormatter.format(valuation.totalInvestedCost, true)
            )
            MetricRow(
                label = "سود / زیان شناور (تحقق‌نیافته)",
                value = if (isBalanceHidden) {
                    "••••"
                } else {
                    "${AssetFormatters.formatSignedRial(valuation.unrealizedPnl)} (${AssetFormatters.formatSignedPercent(valuation.unrealizedPnlPercent)})"
                },
                valueColor = unrealizedColor
            )
            if (valuation.realizedPnl != 0L) {
                MetricRow(
                    label = "سود / زیان تحقق‌یافته (فروش‌ها)",
                    value = if (isBalanceHidden) "••••" else AssetFormatters.formatSignedRial(valuation.realizedPnl),
                    valueColor = realizedColor
                )
            }
        }
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun AssetLotRowCard(
    tx: AssetTransactionEntity,
    unitLabel: String,
    isBalanceHidden: Boolean,
    onDeleteClick: () -> Unit
) {
    val isBuy = tx.type == AssetTransactionType.BUY
    val badgeColor = if (isBuy) MaterialTheme.incomeColor else MaterialTheme.expenseColor
    val gross = AssetValuationEngine.safeDoubleToLong(tx.quantity * tx.unitPrice.toDouble())
    val netTotal = if (isBuy) SafeMath.safeAdd(gross, tx.feeAmount) else maxOf(0L, SafeMath.safeSubtract(gross, tx.feeAmount))

    AppSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("asset_lot_${tx.id}"),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = tx.type.persianLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "${AssetFormatters.formatDecimal(tx.quantity)} $unitLabel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (tx.linkedBankTransactionId != null) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = "متصل به تراکنش بانکی",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = "نرخ واحد: ${AmountFormatter.format(tx.unitPrice, true)} • ${DateFormatter.formatMedium(tx.date)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (tx.feeAmount > 0L) {
                    Text(
                        text = "کارمزد/اجرت: ${AmountFormatter.format(tx.feeAmount, true)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!tx.note.isNullOrBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isBalanceHidden) "••••" else AmountFormatter.format(netTotal, true),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_lot_${tx.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف معامله",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
