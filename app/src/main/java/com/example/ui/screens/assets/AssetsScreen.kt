package com.example.ui.screens.assets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AssetCategory
import com.example.domain.asset.AssetValuation
import com.example.ui.components.AppSurfaceCard
import com.example.util.BalancePrivacyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetsScreen(
    viewModel: AssetsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAddAsset: () -> Unit,
    onNavigateToAssetDetail: (Long) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val isBalanceHidden by BalancePrivacyState.isBalanceHidden.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var quickEditValuation by remember { mutableStateOf<AssetValuation?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "دارایی‌ها و سرمایه‌گذاری",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("assets_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshLiveMarketPrices() },
                        enabled = !uiState.isRefreshingPrices,
                        modifier = Modifier.testTag("assets_topbar_refresh")
                    ) {
                        if (uiState.isRefreshingPrices) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "بروزرسانی قیمت بازار"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAddAsset,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("assets_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "افزودن دارایی جدید"
                )
            }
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
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "portfolio_hero") {
                    PortfolioHeroCard(
                        summary = uiState.summary,
                        isBalanceHidden = isBalanceHidden,
                        showUsdEquivalent = uiState.showUsdEquivalent,
                        lastSyncTimestamp = uiState.lastSyncTimestamp,
                        isRefreshing = uiState.isRefreshingPrices,
                        onTogglePrivacy = { BalancePrivacyState.toggle(context) },
                        onToggleUsd = { viewModel.toggleUsdDisplay() },
                        onRefreshPrices = { viewModel.refreshLiveMarketPrices() }
                    )
                }

                if (uiState.summary.allocationSlices.isNotEmpty()) {
                    item(key = "portfolio_allocation") {
                        PortfolioAllocationCard(
                            slices = uiState.summary.allocationSlices,
                            isBalanceHidden = isBalanceHidden
                        )
                    }
                }

                if (uiState.summary.valuations.isNotEmpty()) {
                    item(key = "category_filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "filter_all") {
                                FilterChip(
                                    selected = uiState.selectedCategory == null,
                                    onClick = { viewModel.selectCategory(null) },
                                    label = { Text("همه") },
                                    modifier = Modifier.testTag("asset_filter_all"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                            items(AssetCategory.entries, key = { it.name }) { category ->
                                FilterChip(
                                    selected = uiState.selectedCategory == category,
                                    onClick = { viewModel.selectCategory(category) },
                                    label = { Text(category.persianLabel) },
                                    modifier = Modifier.testTag("asset_filter_${category.name}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }

                if (uiState.filteredValuations.isEmpty()) {
                    item(key = "empty_state") {
                        AssetsEmptyStateCard(
                            hasAnyAssets = uiState.summary.valuations.isNotEmpty(),
                            onAddAsset = onNavigateToAddAsset,
                            onClearFilter = { viewModel.selectCategory(null) }
                        )
                    }
                } else {
                    items(uiState.filteredValuations, key = { it.asset.id }) { valuation ->
                        AssetItemCard(
                            valuation = valuation,
                            isBalanceHidden = isBalanceHidden,
                            showUsdEquivalent = uiState.showUsdEquivalent,
                            onClick = { onNavigateToAssetDetail(valuation.asset.id) },
                            onQuickEditPrice = { quickEditValuation = valuation }
                        )
                    }
                }
            }
        }
    }

    quickEditValuation?.let { target ->
        QuickEditAssetPriceDialog(
            assetName = target.asset.name,
            unitLabel = target.asset.unit.persianLabel,
            currentPriceRial = target.asset.currentUnitPrice,
            onDismiss = { quickEditValuation = null },
            onConfirm = { newPrice ->
                viewModel.updateManualPrice(target.asset.id, newPrice)
                quickEditValuation = null
            }
        )
    }
}

@Composable
private fun AssetsEmptyStateCard(
    hasAnyAssets: Boolean,
    onAddAsset: () -> Unit,
    onClearFilter: () -> Unit
) {
    AppSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Diamond,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (hasAnyAssets) "دارایی در این دسته‌بندی یافت نشد" else "هنوز دارایی ثبت نکرده‌اید",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasAnyAssets) {
                    "فیلتر دسته‌بندی را تغییر دهید یا دارایی جدیدی اضافه کنید."
                } else {
                    "طلا، سکه، نقره، ارز، رمزارز یا سهام خود را ثبت کنید تا ارزش روز و سود و زیان واقعی سبد شما محاسبه شود."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = if (hasAnyAssets) onClearFilter else onAddAsset,
                modifier = Modifier.testTag("assets_empty_action_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasAnyAssets) "نمایش همه دارایی‌ها" else "افزودن اولین دارایی")
            }
        }
    }
}
