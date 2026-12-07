package com.example.ui.screens.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.remote.LiveMarketPriceService
import com.example.data.repository.AccountRepository
import com.example.data.repository.AssetRepository
import com.example.domain.asset.AssetValuation
import com.example.domain.asset.AssetValuationEngine
import com.example.util.Preferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AssetDetailUiState(
    val isLoading: Boolean = true,
    val valuation: AssetValuation? = null,
    val transactions: List<AssetTransactionEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val isRefreshingPrice: Boolean = false,
    val isDeleted: Boolean = false,
    val statusMessage: String? = null
)

class AssetDetailViewModel(
    private val assetId: Long,
    private val assetRepository: AssetRepository,
    private val accountRepository: AccountRepository,
    private val marketPriceService: LiveMarketPriceService,
    private val preferences: Preferences
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val isDeleted = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val usdPriceRial = MutableStateFlow(preferences.lastUsdPriceRial)

    private val dataFlow = combine(
        assetRepository.getAssetById(assetId),
        assetRepository.getTransactionsForAsset(assetId),
        accountRepository.allAccounts,
        usdPriceRial
    ) { asset, txs, accounts, usd ->
        val valuation = asset?.let {
            AssetValuationEngine.calculateAssetValuation(
                asset = it,
                transactions = txs,
                usdPriceRial = usd
            )
        }
        Triple(valuation, txs, accounts)
    }

    val uiState: StateFlow<AssetDetailUiState> = combine(
        dataFlow,
        isRefreshing,
        isDeleted,
        statusMessage
    ) { (valuation, txs, accounts), refreshing, deleted, msg ->
        AssetDetailUiState(
            isLoading = false,
            valuation = valuation,
            transactions = txs,
            accounts = accounts,
            isRefreshingPrice = refreshing,
            isDeleted = deleted,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AssetDetailUiState()
    )

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun refreshSingleAssetPrice() {
        val asset = uiState.value.valuation?.asset ?: return
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                val result = marketPriceService.refreshPrices(listOf(asset))
                val now = System.currentTimeMillis()
                val quote = result.updatedPricesByAssetId[asset.id]
                if (quote != null) {
                    assetRepository.updateAssetPrice(
                        assetId = asset.id,
                        unitPrice = quote.unitPriceRial,
                        source = quote.sourceLabel,
                        updatedAt = now
                    )
                    preferences.lastMarketPriceSyncAt = now
                }
                result.usdPriceRial?.takeIf { it > 0L }?.let { freshUsd ->
                    preferences.lastUsdPriceRial = freshUsd
                    usdPriceRial.value = freshUsd
                }
                statusMessage.value = result.summaryMessage
            } catch (e: Exception) {
                statusMessage.value = "دریافت قیمت با خطا مواجه شد: ${e.message ?: "خطای شبکه"}"
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun updateManualPrice(newPriceRial: Long) {
        if (newPriceRial < 0L) return
        viewModelScope.launch {
            try {
                assetRepository.updateAssetPrice(
                    assetId = assetId,
                    unitPrice = newPriceRial,
                    source = "دستی"
                )
                statusMessage.value = "نرخ روز با موفقیت ویرایش شد."
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "خطا در ویرایش نرخ"
            }
        }
    }

    fun submitLot(submission: AssetLotSubmission) {
        viewModelScope.launch {
            try {
                assetRepository.recordAssetTransaction(
                    assetId = assetId,
                    type = submission.type,
                    quantity = submission.quantity,
                    unitPrice = submission.unitPrice,
                    feeAmount = submission.feeAmount,
                    date = submission.date,
                    note = submission.note,
                    linkToBankAccountId = submission.linkToBankAccountId,
                    updateCurrentPrice = submission.updateCurrentPrice
                )
                statusMessage.value = if (submission.type == com.example.data.local.entity.AssetTransactionType.BUY) {
                    "خرید با موفقیت ثبت شد."
                } else {
                    "فروش با موفقیت ثبت شد."
                }
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "خطا در ثبت معامله"
            }
        }
    }

    fun updateLot(existingTx: AssetTransactionEntity, submission: AssetLotSubmission) {
        viewModelScope.launch {
            try {
                assetRepository.updateAssetTransaction(
                    existingTx = existingTx,
                    type = submission.type,
                    quantity = submission.quantity,
                    unitPrice = submission.unitPrice,
                    feeAmount = submission.feeAmount,
                    date = submission.date,
                    note = submission.note,
                    syncLinkedBankTransaction = submission.syncLinkedBankTransaction,
                    updateCurrentPrice = submission.updateCurrentPrice
                )
                statusMessage.value = "معامله با موفقیت ویرایش شد."
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "خطا در ویرایش معامله"
            }
        }
    }

    fun deleteLot(tx: AssetTransactionEntity, alsoDeleteLinkedBankTx: Boolean) {
        viewModelScope.launch {
            try {
                assetRepository.deleteAssetTransaction(tx, alsoDeleteLinkedBankTx)
                statusMessage.value = "معامله حذف شد."
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "خطا در حذف معامله"
            }
        }
    }

    fun deleteAsset() {
        val asset = uiState.value.valuation?.asset ?: return
        viewModelScope.launch {
            try {
                assetRepository.deleteAsset(asset)
                isDeleted.value = true
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "خطا در حذف دارایی"
            }
        }
    }
}

class AssetDetailViewModelFactory(
    private val assetId: Long,
    private val assetRepository: AssetRepository,
    private val accountRepository: AccountRepository,
    private val marketPriceService: LiveMarketPriceService,
    private val preferences: Preferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AssetDetailViewModel(assetId, assetRepository, accountRepository, marketPriceService, preferences) as T
    }
}
