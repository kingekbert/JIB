package com.example.ui.screens.pattern_learner

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.SmsPatternEntity
import com.example.ui.components.EmptyState
import com.example.ui.components.subtleCardBorder
import com.example.util.toPersianDigits

@Composable
internal fun SavedPatternsTabContent(
    state: SmsPatternLearnerUiState,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onToggleOnlySelectedAccount: (Boolean) -> Unit,
    onSelectBankFilter: (String?) -> Unit,
    onEditPattern: (SmsPatternEntity) -> Unit,
    onRequestDeletePattern: (SmsPatternEntity) -> Unit,
    onCreateNewPattern: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.existingPatterns.isEmpty()) {
            item(key = "patterns_empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = subtleCardBorder(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    EmptyState(
                        icon = Icons.Default.AutoAwesome,
                        title = "هنوز الگوی پیامکی ذخیره نشده است",
                        subtitle = "با چند مرحله ساده، اولین الگوی پیامک بانکی خود را آموزش دهید تا تراکنش‌ها خودکار ثبت شوند.",
                        buttonText = "ساخت اولین الگو",
                        buttonIcon = Icons.Default.Add,
                        onButtonClick = onCreateNewPattern,
                        compact = false,
                        testTag = "patterns_empty_state"
                    )
                }
            }
        } else {
            item(key = "patterns_search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الگوهای فعال ذخیره‌شده",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            val totalCount = state.existingPatterns.size
                            val filteredCount = state.filteredPatterns.size
                            Text(
                                text = if (state.hasActivePatternFilters) {
                                    "${filteredCount.toPersianDigits()} از ${totalCount.toPersianDigits()} الگو"
                                } else {
                                    "${totalCount.toPersianDigits()} الگو"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.patternSearchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pattern_search_input"),
                        placeholder = { Text("جستجو بر اساس بانک، شماره حساب یا متن پیامک...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "جستجو در الگوها",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (state.patternSearchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "پاک کردن جستجو"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    val hasFilterOptions = state.selectedAccount != null || state.availableBankFilters.isNotEmpty()
                    if (hasFilterOptions) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pattern_filter_chips"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "filter_all") {
                                FilterChip(
                                    selected = !state.filterOnlySelectedAccount && state.selectedBankFilter == null,
                                    onClick = {
                                        onToggleOnlySelectedAccount(false)
                                        onSelectBankFilter(null)
                                    },
                                    label = { Text("همه (${state.existingPatterns.size.toPersianDigits()})") },
                                    modifier = Modifier.testTag("pattern_filter_all")
                                )
                            }

                            state.selectedAccount?.let { selectedAcc ->
                                item(key = "filter_selected_account") {
                                    FilterChip(
                                        selected = state.filterOnlySelectedAccount,
                                        onClick = { onToggleOnlySelectedAccount(!state.filterOnlySelectedAccount) },
                                        label = { Text("حساب: ${selectedAcc.name}") },
                                        modifier = Modifier.testTag("pattern_filter_selected_account")
                                    )
                                }
                            }

                            items(state.availableBankFilters, key = { "bank_$it" }) { bank ->
                                val activeBankFilter = state.selectedBankFilter
                                val isBankSelected = activeBankFilter != null &&
                                    SmsPatternLearnerViewModel.normalizeSearchText(activeBankFilter) ==
                                    SmsPatternLearnerViewModel.normalizeSearchText(bank)
                                FilterChip(
                                    selected = isBankSelected,
                                    onClick = { onSelectBankFilter(bank) },
                                    label = { Text(bank) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.filteredPatterns.isEmpty()) {
                item(key = "patterns_filtered_empty") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
                    ) {
                        EmptyState(
                            icon = Icons.Default.SearchOff,
                            title = "الگویی با این جستجو یا فیلتر پیدا نشد",
                            subtitle = "عبارت جستجو را تغییر دهید یا فیلترهای فعال را پاک کنید تا همه الگوهای ذخیره‌شده نمایش داده شوند.",
                            buttonText = "پاک کردن جستجو و فیلتر",
                            buttonIcon = Icons.Default.FilterAltOff,
                            onButtonClick = onClearFilters,
                            compact = true,
                            testTag = "patterns_filtered_empty_state"
                        )
                    }
                }
            } else {
                items(state.filteredPatterns, key = { it.id }) { pattern ->
                    SavedPatternCard(
                        pattern = pattern,
                        isCurrentlyEditing = state.editingPatternId == pattern.id,
                        onEdit = { onEditPattern(pattern) },
                        onDelete = { onRequestDeletePattern(pattern) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPatternCard(
    pattern: SmsPatternEntity,
    isCurrentlyEditing: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("saved_pattern_card_${pattern.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentlyEditing) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isCurrentlyEditing) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            subtleCardBorder()
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = pattern.bankName?.takeIf { it.isNotBlank() } ?: "بانک نامشخص",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isCurrentlyEditing) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "در حال ویرایش",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (pattern.accountIdentifier.isNotBlank()) {
                    Text(
                        text = "شناسه حساب: ${pattern.accountIdentifier}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = pattern.sampleSms.replace("\n", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "ویرایش الگو",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف الگو",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
