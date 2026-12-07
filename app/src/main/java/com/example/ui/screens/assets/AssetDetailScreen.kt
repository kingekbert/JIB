package com.example.ui.screens.assets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.domain.asset.AssetValuation
import com.example.domain.asset.AssetValuationEngine
import com.example.ui.components.AppSurfaceCard
import com.example.ui.components.subtleCardBorder
import com.example.ui.theme.BrandGoldLight
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenGradientEnd
import com.example.ui.theme.DarkGreenPrimary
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
    var lotToEdit by remember { mutableStateOf<AssetTransactionEntity?>(null) }
    var showEditPriceDialog by remember { mutableStateOf(false) }
    var showDeleteAssetDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDetailsExpanded by remember { mutableStateOf(false) }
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

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("asset_detail_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "عملیات بیشتر"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("ویرایش مشخصات دارایی") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onNavigateToEditAsset(valuation.asset.id)
                                    },
                                    modifier = Modifier.testTag("asset_detail_edit_button")
                                )
                                DropdownMenuItem(
                                    text = { Text("ویرایش دستی نرخ روز") },
                                    leadingIcon = { Icon(Icons.Default.PriceChange, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showEditPriceDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("حذف دارایی", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteAssetDialog = true
                                    },
                                    modifier = Modifier.testTag("asset_detail_delete_button")
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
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
                // Hero Card aligned with AccountDetailScreen & BalanceCard
                item(key = "valuation_hero") {
                    AssetDetailHeroCard(
                        valuation = valuation,
                        isBalanceHidden = isBalanceHidden
                    )
                }

                // Clean 2-column key stats: Avg Buy Price & Current Live Unit Price
                item(key = "key_metrics_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppSurfaceCard(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 78.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "میانگین خرید",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isBalanceHidden) "••••••" else AmountFormatter.format(valuation.averageBuyPrice, true),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!isBalanceHidden && valuation.breakEvenSellPrice > 0L &&
                                    valuation.breakEvenSellPrice != valuation.averageBuyPrice
                                ) {
                                    Text(
                                        text = "سربه‌سر: ${AmountFormatter.format(valuation.breakEvenSellPrice, false)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        AppSurfaceCard(
                            onClick = { showEditPriceDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 78.dp)
                                .testTag("asset_detail_manual_price_btn"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "نرخ روز هر ${asset.unit.persianLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "ویرایش دستی نرخ",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = if (asset.currentUnitPrice > 0L) {
                                        AmountFormatter.format(asset.currentUnitPrice, true)
                                    } else {
                                        "ثبت نشده"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sourceLine = buildString {
                                    if (!asset.priceSource.isNullOrBlank()) append(asset.priceSource)
                                    if (asset.lastPriceUpdatedAt != null) {
                                        if (isNotEmpty()) append(" • ")
                                        append(DateFormatter.formatShort(asset.lastPriceUpdatedAt))
                                    }
                                }
                                if (sourceLine.isNotEmpty()) {
                                    Text(
                                        text = sourceLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Buy & Sell primary actions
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
                                .height(48.dp)
                                .testTag("asset_detail_buy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ثبت خرید", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { activeLotDialogType = AssetTransactionType.SELL },
                            enabled = valuation.holdingQuantity > AssetValuationEngine.QUANTITY_EPSILON,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (valuation.holdingQuantity > AssetValuationEngine.QUANTITY_EPSILON) {
                                    MaterialTheme.expenseColor.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("asset_detail_sell_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sell,
                                contentDescription = null,
                                tint = if (valuation.holdingQuantity > AssetValuationEngine.QUANTITY_EPSILON) {
                                    MaterialTheme.expenseColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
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

                // Collapsible extra details & financial breakdown (keeps screen calm)
                item(key = "collapsible_details") {
                    AppSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDetailsExpanded = !showDetailsExpanded }
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "اطلاعات مالی و مشخصات تکمیلی",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = if (showDetailsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showDetailsExpanded) "بستن" else "باز کردن",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            AnimatedVisibility(visible = showDetailsExpanded) {
                                Column(
                                    modifier = Modifier.padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetricRow(
                                        label = "بهای تمام‌شده موجودی فعلی",
                                        value = if (isBalanceHidden) "••••" else AmountFormatter.format(valuation.totalInvestedCost, true)
                                    )
                                    if (valuation.realizedPnl != 0L) {
                                        val realizedColor = if (valuation.realizedPnl > 0L) {
                                            MaterialTheme.incomeColor
                                        } else {
                                            MaterialTheme.expenseColor
                                        }
                                        MetricRow(
                                            label = "سود / زیان تحقق‌یافته (فروش‌ها)",
                                            value = if (isBalanceHidden) "••••" else AssetFormatters.formatSignedRial(valuation.realizedPnl),
                                            valueColor = realizedColor
                                        )
                                    }
                                    asset.symbol?.let { MetricRow("نماد قیمت‌گذاری", it) }
                                    asset.purity?.let { MetricRow("عیار", it.toString().toPersianDigits()) }
                                    asset.storageLocation?.let { MetricRow("محل نگهداری", it) }
                                    asset.referenceCode?.let { MetricRow("شماره انگ / کد پیگیری", it) }
                                    asset.note?.let { MetricRow("یادداشت", it) }
                                }
                            }
                        }
                    }
                }

                // Transaction History Section
                item(key = "history_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تاریخچه خرید و فروش (${uiState.transactions.size.toString().toPersianDigits()})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (uiState.transactions.isNotEmpty()) {
                            Text(
                                text = "برای ویرایش لمس کنید",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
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
                            onEditClick = { lotToEdit = tx },
                            onDeleteClick = { lotToDelete = tx }
                        )
                    }
                }
            }
        }
    }

    // Create new buy/sell lot dialog
    if (activeLotDialogType != null && valuation != null) {
        AssetLotDialog(
            type = activeLotDialogType!!,
            assetName = valuation.asset.name,
            unit = valuation.asset.unit,
            currentHoldingQty = valuation.holdingQuantity,
            defaultUnitPrice = valuation.asset.currentUnitPrice,
            accounts = uiState.accounts,
            editingTx = null,
            onDismiss = { activeLotDialogType = null },
            onSubmit = { submission ->
                viewModel.submitLot(submission)
                activeLotDialogType = null
            }
        )
    }

    // Edit existing buy/sell lot dialog
    if (lotToEdit != null && valuation != null) {
        val targetTx = lotToEdit!!
        AssetLotDialog(
            type = targetTx.type,
            assetName = valuation.asset.name,
            unit = valuation.asset.unit,
            currentHoldingQty = valuation.holdingQuantity,
            defaultUnitPrice = targetTx.unitPrice,
            accounts = uiState.accounts,
            editingTx = targetTx,
            onDismiss = { lotToEdit = null },
            onSubmit = { submission ->
                viewModel.updateLot(targetTx, submission)
                lotToEdit = null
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
private fun AssetDetailHeroCard(
    valuation: AssetValuation,
    isBalanceHidden: Boolean
) {
    val asset = valuation.asset
    val gradientBrush = Brush.linearGradient(
        colors = listOf(DarkGreenDeep, DarkGreenPrimary, DarkGreenGradientEnd),
        start = Offset(0f, 0f),
        end = Offset(900f, 450f)
    )
    val pnlTint = when {
        valuation.unrealizedPnl > 0L -> Color(0xFF86EFAC)
        valuation.unrealizedPnl < 0L -> Color(0xFFFCA5A5)
        else -> Color.White.copy(alpha = 0.85f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, BrandGoldLight.copy(alpha = 0.24f)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradientBrush)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = h * 0.82f,
                    center = Offset(w * 0.08f, h * 1.05f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = BrandGoldLight.copy(alpha = 0.10f),
                    radius = h * 1.1f,
                    center = Offset(w * 0.08f, h * 1.05f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.13f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = asset.category.iconVector(),
                            contentDescription = null,
                            tint = BrandGoldLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${AssetFormatters.formatQuantity(valuation.holdingQuantity, asset.unit)} • ${asset.category.persianLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "ارزش روز موجودی",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (isBalanceHidden) {
                            "••••••••"
                        } else {
                            AmountFormatter.format(valuation.currentMarketValue, includeCurrency = false)
                        },
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ریال",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = BrandGoldLight,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                if (!isBalanceHidden && valuation.currentValueUsd != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "≈ ${AssetFormatters.formatUsd(valuation.currentValueUsd)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.18f)
                ) {
                    val pnlSummary = if (isBalanceHidden) {
                        "سود/زیان: ••••••"
                    } else {
                        val pct = AssetFormatters.formatSignedPercent(valuation.unrealizedPnlPercent)
                        "سود/زیان شناور: ${AssetFormatters.formatSignedRial(valuation.unrealizedPnl)} ($pct)"
                    }
                    Text(
                        text = pnlSummary,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = pnlTint,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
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
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isBuy = tx.type == AssetTransactionType.BUY
    val badgeColor = if (isBuy) MaterialTheme.incomeColor else MaterialTheme.expenseColor
    val gross = AssetValuationEngine.safeDoubleToLong(tx.quantity * tx.unitPrice.toDouble())
    val netTotal = if (isBuy) SafeMath.safeAdd(gross, tx.feeAmount) else maxOf(0L, SafeMath.safeSubtract(gross, tx.feeAmount))
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEditClick)
            .testTag("asset_lot_${tx.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = subtleCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = badgeColor.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = tx.type.persianLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${AssetFormatters.formatDecimal(tx.quantity)} $unitLabel",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold
                    )
                    if (tx.linkedBankTransactionId != null) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = "متصل به تراکنش بانکی",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = "نرخ: ${AmountFormatter.format(tx.unitPrice, true)} • ${DateFormatter.formatMedium(tx.date)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.feeAmount > 0L) {
                    Text(
                        text = "کارمزد: ${AmountFormatter.format(tx.feeAmount, true)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!tx.note.isNullOrBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = if (isBalanceHidden) "••••" else AmountFormatter.format(netTotal, true),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = badgeColor,
                maxLines = 1
            )

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("lot_menu_${tx.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "عملیات معامله",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("ویرایش معامله") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onEditClick()
                        },
                        modifier = Modifier.testTag("edit_lot_${tx.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("حذف معامله", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDeleteClick()
                        },
                        modifier = Modifier.testTag("delete_lot_${tx.id}")
                    )
                }
            }
        }
    }
}
