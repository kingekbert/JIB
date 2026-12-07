package com.example.ui.screens.assets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.asset.AssetValuation
import com.example.domain.asset.PortfolioAllocationSlice
import com.example.domain.asset.PortfolioSummary
import com.example.ui.components.AppSurfaceCard
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.expenseColor
import com.example.ui.theme.goldAccent
import com.example.ui.theme.incomeColor
import com.example.util.AmountFormatter
import com.example.util.DateFormatter
import com.example.util.NumberToWords
import com.example.util.toPersianDigits

@Composable
fun PortfolioHeroCard(
    summary: PortfolioSummary,
    isBalanceHidden: Boolean,
    showUsdEquivalent: Boolean,
    lastSyncTimestamp: Long,
    isRefreshing: Boolean,
    onTogglePrivacy: () -> Unit,
    onToggleUsd: () -> Unit,
    onRefreshPrices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val gradientColors = if (isDark) {
        listOf(Color(0xFF0A3D32), Color(0xFF06251F))
    } else {
        listOf(Color(0xFF0A4F40), Color(0xFF07382E))
    }

    val pnlColor = when {
        summary.totalUnrealizedPnl > 0L -> Color(0xFF6EE7B7)
        summary.totalUnrealizedPnl < 0L -> Color(0xFFFCA5A5)
        else -> Color.White.copy(alpha = 0.85f)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ارزش کل سبد دارایی‌ها",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val primaryValueText = when {
                            isBalanceHidden -> "••••••••"
                            showUsdEquivalent && summary.totalAssetsValueUsd != null ->
                                AssetFormatters.formatUsd(summary.totalAssetsValueUsd)
                            else -> AmountFormatter.format(summary.totalAssetsValue, includeCurrency = true)
                        }
                        Text(
                            text = primaryValueText,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (summary.totalAssetsValueUsd != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (showUsdEquivalent) MaterialTheme.goldAccent else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onToggleUsd)
                                    .testTag("assets_toggle_usd_button")
                            ) {
                                Text(
                                    text = if (showUsdEquivalent) "ریال" else "دلار",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showUsdEquivalent) Color(0xFF1A1404) else Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        IconButton(
                            onClick = onTogglePrivacy,
                            modifier = Modifier.testTag("assets_privacy_toggle")
                        ) {
                            Icon(
                                imageVector = if (isBalanceHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (isBalanceHidden) "نمایش مبالغ" else "مخفی کردن مبالغ",
                                tint = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Unrealized P&L + Net Worth Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.10f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "سود/زیان کل دارایی‌ها",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (summary.totalUnrealizedPnl >= 0L) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = pnlColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isBalanceHidden) {
                                        "••••"
                                    } else {
                                        val pct = AssetFormatters.formatSignedPercent(summary.totalUnrealizedPnlPercent)
                                        "${AssetFormatters.formatSignedRial(summary.totalUnrealizedPnl)} ($pct)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = pnlColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.10f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "ثروت خالص (بانک + دارایی)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val netWorthText = when {
                                isBalanceHidden -> "••••••"
                                showUsdEquivalent && summary.netWorthUsd != null ->
                                    AssetFormatters.formatUsd(summary.netWorthUsd)
                                else -> AmountFormatter.format(summary.netWorth, includeCurrency = true)
                            }
                            Text(
                                text = netWorthText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val syncLabel = if (lastSyncTimestamp > 0L) {
                        "آخرین بروزرسانی: ${DateFormatter.formatDateTime(lastSyncTimestamp)}"
                    } else {
                        "بروزرسانی آنلاین قیمت‌های بازار"
                    }
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.goldAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isRefreshing, onClick = onRefreshPrices)
                            .testTag("assets_refresh_prices_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF1A1404)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "بروزرسانی قیمت بازار",
                                    tint = Color(0xFF1A1404),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRefreshing) "در حال دریافت..." else "قیمت روز",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A1404)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortfolioAllocationCard(
    slices: List<PortfolioAllocationSlice>,
    isBalanceHidden: Boolean,
    modifier: Modifier = Modifier
) {
    if (slices.isEmpty()) return

    val sliceColors = slices.map { assetCategoryColor(it.category) }

    AppSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "ترکیب کل دارایی‌ها و نقدینگی",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(118.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(112.dp)) {
                        val strokeWidth = 18.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        val arcSize = Size(diameter, diameter)
                        var startAngle = -90f
                        slices.forEachIndexed { index, slice ->
                            val sweep = (slice.percentage / 100f) * 360f
                            val gap = if (slices.size > 1) 2.5f else 0f
                            drawArc(
                                color = sliceColors[index],
                                startAngle = startAngle + gap / 2f,
                                sweepAngle = (sweep - gap).coerceAtLeast(1.5f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${slices.size.toString().toPersianDigits()} بخش",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "توزیع",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slices.forEachIndexed { index, slice ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(sliceColors[index])
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBalanceHidden) {
                                    "${String.format(java.util.Locale.US, "%.0f", slice.percentage).toPersianDigits()}٪"
                                } else {
                                    "${String.format(java.util.Locale.US, "%.1f", slice.percentage).toPersianDigits()}٪"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssetItemCard(
    valuation: AssetValuation,
    isBalanceHidden: Boolean,
    showUsdEquivalent: Boolean,
    onClick: () -> Unit,
    onQuickEditPrice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val asset = valuation.asset
    val catColor = assetCategoryColor(asset.category)
    val pnlColor = when {
        valuation.unrealizedPnl > 0L -> MaterialTheme.incomeColor
        valuation.unrealizedPnl < 0L -> MaterialTheme.expenseColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    AppSurfaceCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("asset_card_${asset.id}"),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(catColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = asset.category.iconVector(),
                        contentDescription = asset.category.persianLabel,
                        tint = catColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = asset.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (asset.purity != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = catColor.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "عیار ${asset.purity.toString().toPersianDigits()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = catColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = AssetFormatters.formatQuantity(valuation.holdingQuantity, asset.unit),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val valueText = when {
                        isBalanceHidden -> "••••••"
                        showUsdEquivalent && valuation.currentValueUsd != null ->
                            AssetFormatters.formatUsd(valuation.currentValueUsd)
                        else -> AmountFormatter.format(valuation.currentMarketValue, includeCurrency = true)
                    }
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val pnlText = if (isBalanceHidden) {
                        "•••"
                    } else {
                        AssetFormatters.formatSignedPercent(valuation.unrealizedPnlPercent)
                    }
                    Text(
                        text = pnlText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = pnlColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                thickness = 0.7.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val priceLabel = if (asset.currentUnitPrice > 0L) {
                        "نرخ واحد: ${AmountFormatter.format(asset.currentUnitPrice, includeCurrency = true)}"
                    } else {
                        "نرخ واحد ثبت نشده"
                    }
                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!asset.priceSource.isNullOrBlank()) {
                        Text(
                            text = "منبع: ${asset.priceSource}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onQuickEditPrice)
                        .testTag("asset_quick_price_${asset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش قیمت واحد",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تغییر نرخ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickEditAssetPriceDialog(
    assetName: String,
    unitLabel: String,
    currentPriceRial: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var priceDigits by remember(currentPriceRial) {
        mutableStateOf(if (currentPriceRial > 0L) currentPriceRial.toString() else "")
    }
    val parsedPrice = AmountFormatter.parseAmount(priceDigits)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ویرایش نرخ روز $assetName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "قیمت هر $unitLabel را به ریال وارد کنید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = priceDigits,
                    onValueChange = { priceDigits = AmountFormatter.sanitizeAmountDigits(it) },
                    label = { Text("قیمت واحد (ریال)") },
                    singleLine = true,
                    visualTransformation = PersianAmountVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_price_input")
                )
                if (parsedPrice > 0L) {
                    Text(
                        text = NumberToWords.convert(parsedPrice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedPrice) },
                enabled = parsedPrice > 0L,
                modifier = Modifier.testTag("quick_price_save_button")
            ) {
                Text("ذخیره قیمت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
