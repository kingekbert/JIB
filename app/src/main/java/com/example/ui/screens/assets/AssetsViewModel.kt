package com.example.ui.screens.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AssetCategory
import com.example.data.remote.LiveMarketPriceService
import com.example.data.repository.AccountRepository
import com.example.data.repository.AssetRepository
import com.example.domain.asset.AssetValuation
import com.example.domain.asset.AssetValuationEngine
import com.example.domain.asset.PortfolioSummary
import com.example.util.Preferences
import com.example.util.SafeMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AssetsUiState(
    val isLoading: Boolean = true,
    val summary: PortfolioSummary = PortfolioSummary(
        valuations = emptyList(),
        totalAssetsValue = 0L,
        totalInvestedCost = 0L,
        totalUnrealizedPnl = 0L,
        totalRealizedPnl = 0L,
        totalPnl = 0L,
        totalUnrealizedPnlPercent = null,
        bankLiquidityTotal = 0L,
        netWorth = 0L,
        totalAssetsValueUsd = null,
        netWorthUsd = null,
        allocationSlices = emptyList(),
        activeAssetsCount = 0
    ),
    val filteredValuations: List<AssetValuation> = emptyList(),
    val selectedCategory: AssetCategory? = null,
    val showUsdEquivalent: Boolean = false,
    val lastUsdPriceRial: Long = 0L,
    val lastSyncTimestamp: Long = 0L,
    val isRefreshingPrices: Boolean = false,
    val statusMessage: String? = null
)

class AssetsViewModel(
    private val assetRepository: AssetRepository,
    private val accountRepository: AccountRepository,
    private val marketPriceService: LiveMarketPriceService,
    private val preferences: Preferences
) : ViewModel() {

    private val selectedCategory = MutableStateFlow<AssetCategory?>(null)
    private val showUsdEquivalent = MutableStateFlow(false)
    private val isRefreshingPrices = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val usdPriceRial = MutableStateFlow(preferences.lastUsdPriceRial)
    private val lastSyncAt = MutableStateFlow(preferences.lastMarketPriceSyncAt)

    private val baseDataFlow = combine(
        assetRepository.allAssets,
        assetRepository.allAssetTransactions,
        accountRepository.allAccountsWithBalance,
        usdPriceRial
    ) { assets, assetTxs, accounts, cachedUsd ->
        val bankTotal = accounts.fold(0L) { acc, item -> SafeMath.safeAdd(acc, item.currentBalance) }
        val explicitUsd = assets.firstOrNull {
            it.symbol.equals("USD", ignoreCase = true) && it.currentUnitPrice > 0L
        }?.currentUnitPrice ?: assets.firstOrNull {
            it.symbol.equals("USDT", ignoreCase = true) && it.currentUnitPrice > 0L
        }?.currentUnitPrice ?: cachedUsd

        AssetValuationEngine.calculatePortfolioSummary(
            assets = assets,
            allTransactions = assetTxs,
            bankLiquidityTotal = bankTotal,
            usdPriceRial = explicitUsd
        ) to explicitUsd
    }

    private val uiControlsFlow = combine(
        selectedCategory,
        showUsdEquivalent,
        isRefreshingPrices,
        statusMessage,
        lastSyncAt
    ) { category, showUsd, refreshing, msg, syncAt ->
        UiControls(category, showUsd, refreshing, msg, syncAt)
    }

    val uiState: StateFlow<AssetsUiState> = combine(baseDataFlow, uiControlsFlow) { (summary, effectiveUsd), controls ->
        val filtered = if (controls.selectedCategory == null) {
            summary.valuations
        } else {
            summary.valuations.filter { it.asset.category == controls.selectedCategory }
        }
        AssetsUiState(
            isLoading = false,
            summary = summary,
            filteredValuations = filtered,
            selectedCategory = controls.selectedCategory,
            showUsdEquivalent = controls.showUsd,
            lastUsdPriceRial = effectiveUsd,
            lastSyncTimestamp = controls.lastSyncAt,
            isRefreshingPrices = controls.isRefreshing,
            statusMessage = controls.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AssetsUiState()
    )

    fun selectCategory(category: AssetCategory?) {
        selectedCategory.value = category
    }

    fun toggleUsdDisplay() {
        showUsdEquivalent.value = !showUsdEquivalent.value
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun refreshLiveMarketPrices() {
        if (isRefreshingPrices.value) return
        viewModelScope.launch {
            isRefreshingPrices.value = true
            try {
                val currentAssets = assetRepository.getAllAssetsList()
                val result = marketPriceService.refreshPrices(currentAssets)
                val now = System.currentTimeMillis()
                if (result.updatedPricesByAssetId.isNotEmpty()) {
                    val batch = result.updatedPricesByAssetId.mapValues { (_, quote) ->
                        quote.unitPriceRial to quote.sourceLabel
                    }
                    assetRepository.updateAssetPricesBatch(batch, updatedAt = now)
                }
                result.usdPriceRial?.takeIf { it > 0L }?.let { freshUsd ->
                    preferences.lastUsdPriceRial = freshUsd
                    usdPriceRial.value = freshUsd
                }
                if (result.updatedCount > 0 || result.usdPriceRial != null) {
                    preferences.lastMarketPriceSyncAt = now
                    lastSyncAt.value = now
                }
                statusMessage.value = result.summaryMessage
            } catch (e: Exception) {
                statusMessage.value = "بروزرسانی قیمت‌ها با خطا مواجه شد: ${e.message ?: "خطای شبکه"}"
            } finally {
                isRefreshingPrices.value = false
            }
        }
    }

    fun updateManualPrice(assetId: Long, newPriceRial: Long) {
        if (newPriceRial < 0L) return
        viewModelScope.launch {
            try {
                assetRepository.updateAssetPrice(
                    assetId = assetId,
                    unitPrice = newPriceRial,
                    source = "دستی"
                )
                statusMessage.value = "قیمت واحد با موفقیت ویرایش شد."
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "خطا در ویرایش قیمت"
            }
        }
    }

    private data class UiControls(
        val selectedCategory: AssetCategory?,
        val showUsd: Boolean,
        val isRefreshing: Boolean,
        val statusMessage: String?,
        val lastSyncAt: Long
    )
}

class AssetsViewModelFactory(
    private val assetRepository: AssetRepository,
    private val accountRepository: AccountRepository,
    private val marketPriceService: LiveMarketPriceService,
    private val preferences: Preferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AssetsViewModel(assetRepository, accountRepository, marketPriceService, preferences) as T
    }
}
