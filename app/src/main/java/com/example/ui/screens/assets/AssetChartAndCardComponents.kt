package com.example.ui.screens.assets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.sp
import com.example.domain.asset.AssetValuation
import com.example.domain.asset.PortfolioAllocationSlice
import com.example.domain.asset.PortfolioSummary
import com.example.ui.components.AppSurfaceCard
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.components.rememberAnimatedAmount
import com.example.ui.components.subtleCardBorder
import com.example.ui.theme.BrandGoldLight
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenGradientEnd
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.expenseColor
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
    onToggleUsd: () -> Unit,
    onRefreshPrices: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Matches BalanceCard.kt brand Emerald & Forest gradient + delicate gold trim
    val gradientBrush = Brush.linearGradient(
        colors = listOf(DarkGreenDeep, DarkGreenPrimary, DarkGreenGradientEnd),
        start = Offset(0f, 0f),
        end = Offset(900f, 450f)
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BrandGoldLight.copy(alpha = 0.24f)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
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
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrandGoldLight.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.12f, h * 0.15f),
                        radius = h * 1.15f
                    ),
                    radius = h * 1.15f,
                    center = Offset(w * 0.12f, h * 0.15f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = h * 0.82f,
                    center = Offset(w * 0.06f, h * 1.05f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = BrandGoldLight.copy(alpha = 0.09f),
                    radius = h * 1.12f,
                    center = Offset(w * 0.06f, h * 1.05f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(BrandGoldLight.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Diamond,
                                contentDescription = null,
                                tint = BrandGoldLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "ارزش کل دارایی‌ها",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    if (summary.totalAssetsValueUsd != null) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.13f),
                            border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onToggleUsd)
                                .testTag("assets_toggle_usd_button")
                        ) {
                            Text(
                                text = if (showUsdEquivalent) "نمایش به ریال" else "معادل دلار",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isBalanceHidden) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "••••••••",
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (showUsdEquivalent) "دلار" else "ریال",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = BrandGoldLight.copy(alpha = 0.92f),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                } else if (showUsdEquivalent && summary.totalAssetsValueUsd != null) {
                    Text(
                        text = AssetFormatters.formatUsd(summary.totalAssetsValueUsd),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    val animatedValue = rememberAnimatedAmount(
                        targetAmount = summary.totalAssetsValue,
                        durationMillis = 480,
                        animateOnFirstAppear = true
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = AmountFormatter.format(animatedValue, includeCurrency = false),
                            style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ریال",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = BrandGoldLight.copy(alpha = 0.92f),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val syncLabel = if (lastSyncTimestamp > 0L) {
                        "بروزرسانی: ${DateFormatter.formatDateTime(lastSyncTimestamp)}"
                    } else {
                        "دریافت آنلاین قیمت بازار"
                    }
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(0.7.dp, BrandGoldLight.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isRefreshing, onClick = onRefreshPrices)
                            .testTag("assets_refresh_prices_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandGoldLight
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "بروزرسانی قیمت بازار",
                                    tint = BrandGoldLight,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isRefreshing) "در حال دریافت..." else "قیمت روز",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean 2-column summary strip aligned with DashboardScreen's TodaySummaryCard.
 */
@Composable
fun PortfolioStatsRow(
    summary: PortfolioSummary,
    isBalanceHidden: Boolean,
    showUsdEquivalent: Boolean,
    modifier: Modifier = Modifier
) {
    val pnlColor = when {
        summary.totalUnrealizedPnl > 0L -> MaterialTheme.incomeColor
        summary.totalUnrealizedPnl < 0L -> MaterialTheme.expenseColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppSurfaceCard(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 76.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pnlColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (summary.totalUnrealizedPnl >= 0L) {
                            Icons.AutoMirrored.Filled.TrendingUp
                        } else {
                            Icons.AutoMirrored.Filled.TrendingDown
                        },
                        contentDescription = null,
                        tint = pnlColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "سود / زیان",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        if (!isBalanceHidden && summary.totalUnrealizedPnlPercent != null) {
                            Text(
                                text = "(${AssetFormatters.formatSignedPercent(summary.totalUnrealizedPnlPercent)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pnlColor,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isBalanceHidden) {
                            "••••••"
                        } else {
                            AssetFormatters.formatSignedRial(summary.totalUnrealizedPnl)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = pnlColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AppSurfaceCard(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 76.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ثروت خالص",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val netWorthText = when {
                        isBalanceHidden -> "••••••"
                        showUsdEquivalent && summary.netWorthUsd != null ->
                            AssetFormatters.formatUsd(summary.netWorthUsd)
                        else -> AmountFormatter.format(summary.netWorth, includeCurrency = true)
                    }
                    Text(
                        text = netWorthText,
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Compact allocation bar that expands smoothly on tap to reveal the full Donut chart.
 */
@Composable
fun PortfolioAllocationCard(
    slices: List<PortfolioAllocationSlice>,
    isBalanceHidden: Boolean,
    modifier: Modifier = Modifier
) {
    if (slices.isEmpty()) return

    var expanded by remember { mutableStateOf(false) }
    val sliceColors = slices.map { assetCategoryColor(it.category) }

    AppSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ترکیب دارایی و نقدینگی",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (expanded) "بستن نمودار" else "جزئیات نمودار",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "بستن" else "باز کردن",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact proportional stacked bar always visible
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                slices.forEachIndexed { index, slice ->
                    Box(
                        modifier = Modifier
                            .weight(slice.percentage.coerceAtLeast(2f))
                            .height(8.dp)
                            .background(sliceColors[index])
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(104.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(98.dp)) {
                            val strokeWidth = 15.dp.toPx()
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
                        Text(
                            text = "${slices.size.toString().toPersianDigits()} بخش",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        slices.forEachIndexed { index, slice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(sliceColors[index])
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = slice.label,
                                    style = MaterialTheme.typography.bodySmall,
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
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
}

/**
 * Clean, single-row Asset card harmonized directly with AccountListItem in AccountsScreen.kt.
 */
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
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("asset_card_${asset.id}"),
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
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(catColor.copy(alpha = 0.13f)),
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
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(catColor.copy(alpha = 0.12f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "عیار ${asset.purity.toString().toPersianDigits()}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = catColor
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                val qtyStr = AssetFormatters.formatQuantity(valuation.holdingQuantity, asset.unit)
                val unitPriceHint = if (asset.currentUnitPrice > 0L) {
                    " • ${AmountFormatter.format(asset.currentUnitPrice, includeCurrency = false)}"
                } else {
                    ""
                }
                Text(
                    text = "$qtyStr$unitPriceHint",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                val valueText = when {
                    isBalanceHidden -> "••••••"
                    showUsdEquivalent && valuation.currentValueUsd != null ->
                        AssetFormatters.formatUsd(valuation.currentValueUsd)
                    else -> AmountFormatter.format(valuation.currentMarketValue, includeCurrency = true)
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isBalanceHidden) "•••" else AssetFormatters.formatSignedPercent(valuation.unrealizedPnlPercent),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = pnlColor
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("asset_quick_price_${asset.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "عملیات",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("مشاهده جزئیات و خرید/فروش") },
                        leadingIcon = { Icon(Icons.Default.OpenInNew, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("تغییر نرخ دستی") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onQuickEditPrice()
                        }
                    )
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
                    shape = RoundedCornerShape(12.dp),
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
