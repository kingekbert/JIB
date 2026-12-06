package com.example.ui.screens.scan_sms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.ui.theme.expenseColor
import com.example.ui.theme.incomeColor
import com.example.util.BankLogoBadge
import com.example.util.toPersianDigits

private val QUICK_SCAN_DAY_PRESETS = listOf(7, 15, 30, 90)

@Composable
fun ScanDaysQuickPresetsRow(
    selectedDays: Int,
    onSelectDays: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(QUICK_SCAN_DAY_PRESETS, key = { "day_preset_$it" }) { days ->
            val isSelected = selectedDays == days
            FilterChip(
                selected = isSelected,
                onClick = { onSelectDays(days) },
                label = {
                    Text(
                        text = "$days روز".toPersianDigits(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("scan_sms_day_preset_$days")
            )
        }
    }
}

@Composable
fun ScanAccountFilterStrip(
    accounts: List<AccountEntity>,
    senderCountByAccountId: Map<Long, Int>,
    selectedAccountId: Long?,
    onSelectAccount: (Long?) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (accounts.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        if (!compact) {
            Text(
                text = "فیلتر بر اساس حساب",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item(key = "account_filter_all") {
                val isSelected = selectedAccountId == null
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectAccount(null) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "همه حساب‌ها",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("scan_sms_account_filter_all")
                )
            }

            items(accounts, key = { "account_filter_${it.id}" }) { account ->
                val isSelected = selectedAccountId == account.id
                val senderCount = senderCountByAccountId[account.id] ?: 0
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectAccount(account.id) },
                    leadingIcon = {
                        BankLogoBadge(
                            bankId = account.logoResName,
                            accountName = account.name,
                            cardNumber = account.cardNumber,
                            size = 18.dp,
                            shapeRadius = 4.dp
                        )
                    },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (senderCount > 0) {
                                Text(
                                    text = "(${senderCount.toPersianDigits()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("scan_sms_account_filter_${account.id}")
                )
            }
        }
    }
}

@Composable
fun OnlyConfiguredSendersCheckboxRow(
    checked: Boolean,
    activeSenderCount: Int,
    selectedAccountName: String?,
    onCheckedChange: (Boolean) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hasWarning = checked && activeSenderCount == 0
    val containerColor = when {
        hasWarning -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        checked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val borderColor = when {
        hasWarning -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        checked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    val subtitleText = when {
        checked && activeSenderCount > 0 -> {
            if (selectedAccountName != null) {
                "اسکن سریع فقط از ${activeSenderCount.toPersianDigits()} سرشماره حساب «$selectedAccountName»"
            } else {
                "اسکن سریع فقط از ${activeSenderCount.toPersianDigits()} سرشماره تعریف‌شده حساب‌ها"
            }
        }
        checked && activeSenderCount == 0 -> {
            if (selectedAccountName != null) {
                "برای حساب «$selectedAccountName» سرشماره‌ای ثبت نشده است"
            } else {
                "هنوز هیچ سرشماره‌ای برای حساب‌ها ثبت نشده است"
            }
        }
        else -> "تمام پیامک‌های صندوق ورودی در بازه زمانی اسکن می‌شوند"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                role = Role.Checkbox,
                onClick = { onCheckedChange(!checked) }
            )
            .testTag("scan_sms_only_configured_senders_row"),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(
                    horizontal = if (compact) 8.dp else 10.dp,
                    vertical = if (compact) 6.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag("scan_sms_only_configured_senders_checkbox")
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "فقط سرشماره‌های تعریف‌شده حساب‌ها",
                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasWarning) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
fun ScanResultFiltersBar(
    typeFilter: ScanTransactionTypeFilter,
    registrationFilter: ScanRegistrationFilter,
    unregisteredCount: Int,
    registeredCount: Int,
    hasActiveFilters: Boolean,
    onTypeFilterChange: (ScanTransactionTypeFilter) -> Unit,
    onRegistrationFilterChange: (ScanRegistrationFilter) -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expenseTint = MaterialTheme.expenseColor
    val incomeTint = MaterialTheme.incomeColor

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scan_sms_result_filters_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasActiveFilters) {
            item(key = "filter_reset") {
                FilterChip(
                    selected = false,
                    onClick = onResetFilters,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FilterAltOff,
                            contentDescription = "پاک کردن فیلترها",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "پاک کردن",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("scan_sms_reset_filters_chip")
                )
            }
        }

        // Registration status filters
        item(key = "reg_filter_unreg") {
            val selected = registrationFilter == ScanRegistrationFilter.UNREGISTERED
            FilterChip(
                selected = selected,
                onClick = {
                    onRegistrationFilterChange(
                        if (selected) ScanRegistrationFilter.ALL else ScanRegistrationFilter.UNREGISTERED
                    )
                },
                label = {
                    Text(
                        text = "ثبت‌نشده (${unregisteredCount.toPersianDigits()})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("scan_sms_filter_unregistered")
            )
        }

        item(key = "reg_filter_reg") {
            val selected = registrationFilter == ScanRegistrationFilter.REGISTERED
            FilterChip(
                selected = selected,
                onClick = {
                    onRegistrationFilterChange(
                        if (selected) ScanRegistrationFilter.ALL else ScanRegistrationFilter.REGISTERED
                    )
                },
                label = {
                    Text(
                        text = "ثبت‌شده (${registeredCount.toPersianDigits()})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("scan_sms_filter_registered")
            )
        }

        item(key = "filter_divider") {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }

        // Transaction type filters
        item(key = "type_filter_expense") {
            val selected = typeFilter == ScanTransactionTypeFilter.EXPENSE
            FilterChip(
                selected = selected,
                onClick = {
                    onTypeFilterChange(
                        if (selected) ScanTransactionTypeFilter.ALL else ScanTransactionTypeFilter.EXPENSE
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = if (selected) expenseTint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = "برداشت",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = expenseTint.copy(alpha = 0.14f),
                    selectedLabelColor = expenseTint
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("scan_sms_filter_expense")
            )
        }

        item(key = "type_filter_income") {
            val selected = typeFilter == ScanTransactionTypeFilter.INCOME
            FilterChip(
                selected = selected,
                onClick = {
                    onTypeFilterChange(
                        if (selected) ScanTransactionTypeFilter.ALL else ScanTransactionTypeFilter.INCOME
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = if (selected) incomeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = "واریز",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = incomeTint.copy(alpha = 0.14f),
                    selectedLabelColor = incomeTint
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("scan_sms_filter_income")
            )
        }

        item(key = "type_filter_transfer") {
            val selected = typeFilter == ScanTransactionTypeFilter.TRANSFER
            FilterChip(
                selected = selected,
                onClick = {
                    onTypeFilterChange(
                        if (selected) ScanTransactionTypeFilter.ALL else ScanTransactionTypeFilter.TRANSFER
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = "انتقال بین‌حسابی",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("scan_sms_filter_transfer")
            )
        }
    }
}

@Composable
fun ScanSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("scan_sms_search_input"),
        placeholder = {
            Text(
                text = "جستجو در نام بانک، مبلغ یا متن پیامک...",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = {
            IconButton(
                onClick = {
                    if (query.isNotEmpty()) {
                        onQueryChange("")
                    } else {
                        onClose()
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "بستن جستجو",
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        textStyle = MaterialTheme.typography.bodyMedium
    )
}
