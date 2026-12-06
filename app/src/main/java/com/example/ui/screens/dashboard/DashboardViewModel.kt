package com.example.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CategoryEntity
import com.example.data.repository.AssetRepository
import com.example.data.repository.CategoryRepository
import com.example.domain.asset.AssetValuationEngine
import com.example.domain.model.DashboardSummary
import com.example.domain.usecase.GetDashboardDataUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class DashboardAssetsSnapshot(
    val totalAssetsValue: Long = 0L,
    val totalUnrealizedPnl: Long = 0L,
    val totalUnrealizedPnlPercent: Double? = null,
    val assetsCount: Int = 0
)

class DashboardViewModel(
    getDashboardDataUseCase: GetDashboardDataUseCase,
    categoryRepository: CategoryRepository? = null,
    assetRepository: AssetRepository? = null
) : ViewModel() {

    val categories: StateFlow<List<CategoryEntity>> = (categoryRepository?.allCategories
        ?: flowOf(emptyList()))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val uiState: StateFlow<DashboardSummary> = getDashboardDataUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardSummary(
                totalBalance = 0L,
                todayIncome = 0L,
                todayExpense = 0L,
                recentTransactions = emptyList(),
                accounts = emptyList()
            )
        )

    val assetsSnapshot: StateFlow<DashboardAssetsSnapshot> = if (assetRepository != null) {
        combine(
            assetRepository.allAssets,
            assetRepository.allAssetTransactions
        ) { assets, assetTxs ->
            if (assets.isEmpty()) {
                DashboardAssetsSnapshot()
            } else {
                val portfolio = AssetValuationEngine.calculatePortfolioSummary(
                    assets = assets,
                    allTransactions = assetTxs,
                    bankLiquidityTotal = 0L
                )
                DashboardAssetsSnapshot(
                    totalAssetsValue = portfolio.totalAssetsValue,
                    totalUnrealizedPnl = portfolio.totalUnrealizedPnl,
                    totalUnrealizedPnlPercent = portfolio.totalUnrealizedPnlPercent,
                    assetsCount = assets.size
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardAssetsSnapshot()
        )
    } else {
        flowOf(DashboardAssetsSnapshot()).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardAssetsSnapshot()
        )
    }

    class Factory(
        private val getDashboardDataUseCase: GetDashboardDataUseCase,
        private val categoryRepository: CategoryRepository? = null,
        private val assetRepository: AssetRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(getDashboardDataUseCase, categoryRepository, assetRepository) as T
        }
    }
}
