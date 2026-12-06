package com.example.ui.screens.assets

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppSurfaceCard
import com.example.ui.screens.dashboard.DashboardAssetsSnapshot
import com.example.ui.theme.expenseColor
import com.example.ui.theme.goldAccent
import com.example.ui.theme.incomeColor
import com.example.util.AmountFormatter
import com.example.util.SafeMath
import com.example.util.toPersianDigits

@Composable
fun DashboardAssetsSummaryCard(
    bankBalance: Long,
    assetsSnapshot: DashboardAssetsSnapshot,
    isBalanceHidden: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = MaterialTheme.goldAccent
    val netWorth = SafeMath.safeAdd(bankBalance, assetsSnapshot.totalAssetsValue)
    val pnlColor = when {
        assetsSnapshot.totalUnrealizedPnl > 0L -> MaterialTheme.incomeColor
        assetsSnapshot.totalUnrealizedPnl < 0L -> MaterialTheme.expenseColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    AppSurfaceCard(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_assets_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(gold.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Diamond,
                    contentDescription = "دارایی‌ها و سرمایه‌گذاری",
                    tint = gold,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (assetsSnapshot.assetsCount > 0) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "دارایی‌ها (${assetsSnapshot.assetsCount.toString().toPersianDigits()})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!isBalanceHidden && assetsSnapshot.totalUnrealizedPnlPercent != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = pnlColor.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = AssetFormatters.formatSignedPercent(assetsSnapshot.totalUnrealizedPnlPercent),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = pnlColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isBalanceHidden) {
                            "ارزش سبد: ••••••"
                        } else {
                            "ارزش سبد: ${AmountFormatter.format(assetsSnapshot.totalAssetsValue, true)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBalanceHidden) {
                            "ثروت خالص: ••••••"
                        } else {
                            "ثروت خالص: ${AmountFormatter.format(netWorth, true)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "دارایی‌ها و سرمایه‌گذاری",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "ثبت طلا، سکه، ارز، رمزارز و سهام با محاسبه قیمت روز",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = "مشاهده دارایی‌ها",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
