package com.example.ui.screens.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetUnit
import com.example.data.remote.MarketCatalog
import com.example.data.remote.MarketPreset
import com.example.data.repository.AccountRepository
import com.example.data.repository.AssetRepository
import com.example.util.AmountFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddEditAssetUiState(
    val isEditMode: Boolean = false,
    val editingAssetId: Long? = null,
    val name: String = "",
    val category: AssetCategory = AssetCategory.GOLD,
    val symbol: String = MarketCatalog.SYMBOL_GOLD_18K,
    val unit: AssetUnit = AssetUnit.GRAM,
    val purityInput: String = "750",
    val currentUnitPriceDigits: String = "",
    val storageLocation: String = "",
    val referenceCode: String = "",
    val note: String = "",
    // Optional initial purchase lot (only when adding a new asset)
    val includeInitialLot: Boolean = true,
    val initialPriceMode: AssetPriceInputMode = AssetPriceInputMode.UNIT_PRICE,
    val initialQuantityInput: String = "",
    val initialBuyPriceDigits: String = "",
    val initialTotalPaidDigits: String = "",
    val initialFeeDigits: String = "",
    val initialDate: Long = System.currentTimeMillis(),
    val linkToBankAccount: Boolean = false,
    val selectedAccountId: Long? = null,
    val accounts: List<AccountEntity> = emptyList(),
    val isSaving: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null
) {
    val computedInitialUnitPrice: Long
        get() {
            val qty = AssetFormatters.parseDecimalInput(initialQuantityInput)
            val fee = AmountFormatter.parseAmount(initialFeeDigits)
            return when (initialPriceMode) {
                AssetPriceInputMode.UNIT_PRICE -> AmountFormatter.parseAmount(initialBuyPriceDigits)
                AssetPriceInputMode.TOTAL_AMOUNT -> {
                    val total = AmountFormatter.parseAmount(initialTotalPaidDigits)
                    if (qty != null && qty > 0.0) {
                        AssetFormatters.computeUnitPriceFromTotal(qty, total, fee, isBuy = true) ?: 0L
                    } else {
                        0L
                    }
                }
            }
        }

    val computedInitialTotalPaid: Long
        get() {
            val qty = AssetFormatters.parseDecimalInput(initialQuantityInput)
            val fee = AmountFormatter.parseAmount(initialFeeDigits)
            return when (initialPriceMode) {
                AssetPriceInputMode.UNIT_PRICE -> {
                    val unitP = AmountFormatter.parseAmount(initialBuyPriceDigits)
                    if (qty != null && qty > 0.0 && unitP > 0L) {
                        AssetFormatters.computeTotalFromUnitPrice(qty, unitP, fee, isBuy = true)
                    } else {
                        0L
                    }
                }
                AssetPriceInputMode.TOTAL_AMOUNT -> AmountFormatter.parseAmount(initialTotalPaidDigits)
            }
        }
}

class AddEditAssetViewModel(
    private val assetId: Long?,
    private val assetRepository: AssetRepository,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddEditAssetUiState(isEditMode = assetId != null && assetId > 0L))
    val uiState: StateFlow<AddEditAssetUiState> = _uiState.asStateFlow()

    private var existingAsset: AssetEntity? = null

    init {
        viewModelScope.launch {
            val accounts = accountRepository.allAccounts.first()
            _uiState.update { state ->
                state.copy(
                    accounts = accounts,
                    selectedAccountId = state.selectedAccountId ?: accounts.firstOrNull()?.id
                )
            }
        }
        if (assetId != null && assetId > 0L) {
            viewModelScope.launch {
                val loaded = assetRepository.getAssetById(assetId).first()
                if (loaded != null) {
                    existingAsset = loaded
                    _uiState.update {
                        it.copy(
                            isEditMode = true,
                            editingAssetId = loaded.id,
                            name = loaded.name,
                            category = loaded.category,
                            symbol = loaded.symbol.orEmpty(),
                            unit = loaded.unit,
                            purityInput = loaded.purity?.toString().orEmpty(),
                            currentUnitPriceDigits = if (loaded.currentUnitPrice > 0L) loaded.currentUnitPrice.toString() else "",
                            storageLocation = loaded.storageLocation.orEmpty(),
                            referenceCode = loaded.referenceCode.orEmpty(),
                            note = loaded.note.orEmpty(),
                            includeInitialLot = false
                        )
                    }
                }
            }
        }
    }

    fun selectCategory(category: AssetCategory) {
        val firstPreset = MarketCatalog.presetsForCategory(category).firstOrNull()
        _uiState.update { state ->
            state.copy(
                category = category,
                unit = firstPreset?.unit ?: MarketCatalog.defaultUnitForCategory(category),
                symbol = if (state.isEditMode) state.symbol else (firstPreset?.symbol.orEmpty()),
                purityInput = if (state.isEditMode) state.purityInput else (firstPreset?.defaultPurity?.toString().orEmpty()),
                errorMessage = null
            )
        }
    }

    fun applyPreset(preset: MarketPreset) {
        _uiState.update { state ->
            state.copy(
                name = preset.name,
                category = preset.category,
                symbol = preset.symbol.orEmpty(),
                unit = preset.unit,
                purityInput = preset.defaultPurity?.toString().orEmpty(),
                errorMessage = null
            )
        }
    }

    fun updateName(value: String) = _uiState.update { it.copy(name = value, errorMessage = null) }
    fun updateSymbol(value: String) = _uiState.update { it.copy(symbol = value, errorMessage = null) }
    fun updateUnit(unit: AssetUnit) = _uiState.update { it.copy(unit = unit, errorMessage = null) }
    fun updatePurity(value: String) {
        val digits = value.filter { it.isDigit() || it in '۰'..'۹' }.take(4)
        _uiState.update { it.copy(purityInput = digits, errorMessage = null) }
    }
    fun updateCurrentPrice(value: String) {
        _uiState.update { it.copy(currentUnitPriceDigits = AmountFormatter.sanitizeAmountDigits(value), errorMessage = null) }
    }
    fun updateStorageLocation(value: String) = _uiState.update { it.copy(storageLocation = value) }
    fun updateReferenceCode(value: String) = _uiState.update { it.copy(referenceCode = value) }
    fun updateNote(value: String) = _uiState.update { it.copy(note = value) }

    fun toggleIncludeInitialLot(enabled: Boolean) = _uiState.update { it.copy(includeInitialLot = enabled, errorMessage = null) }

    fun setInitialPriceMode(mode: AssetPriceInputMode) {
        _uiState.update { state ->
            if (state.initialPriceMode == mode) return@update state
            val nextTotal = if (mode == AssetPriceInputMode.TOTAL_AMOUNT && state.computedInitialTotalPaid > 0L) {
                state.computedInitialTotalPaid.toString()
            } else {
                state.initialTotalPaidDigits
            }
            val nextUnit = if (mode == AssetPriceInputMode.UNIT_PRICE && state.computedInitialUnitPrice > 0L) {
                state.computedInitialUnitPrice.toString()
            } else {
                state.initialBuyPriceDigits
            }
            state.copy(
                initialPriceMode = mode,
                initialTotalPaidDigits = nextTotal,
                initialBuyPriceDigits = nextUnit,
                errorMessage = null
            )
        }
    }

    fun updateInitialQuantity(value: String) = _uiState.update { it.copy(initialQuantityInput = value, errorMessage = null) }

    fun updateInitialBuyPrice(value: String) {
        val clean = AmountFormatter.sanitizeAmountDigits(value)
        _uiState.update { state ->
            state.copy(
                initialBuyPriceDigits = clean,
                errorMessage = null
            )
        }
    }

    fun updateInitialTotalPaid(value: String) {
        val clean = AmountFormatter.sanitizeAmountDigits(value)
        _uiState.update { state ->
            state.copy(
                initialTotalPaidDigits = clean,
                errorMessage = null
            )
        }
    }

    fun updateInitialFee(value: String) {
        _uiState.update { it.copy(initialFeeDigits = AmountFormatter.sanitizeAmountDigits(value), errorMessage = null) }
    }
    fun updateInitialDate(timestamp: Long) = _uiState.update { it.copy(initialDate = timestamp) }
    fun toggleLinkToBankAccount(enabled: Boolean) = _uiState.update { it.copy(linkToBankAccount = enabled) }
    fun selectAccount(accountId: Long) = _uiState.update { it.copy(selectedAccountId = accountId) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isSuccess) return

        val trimmedName = state.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "لطفاً نام دارایی را وارد کنید.") }
            return
        }

        val parsedPurity = state.purityInput.trim().takeIf { it.isNotEmpty() }?.let { raw ->
            val p = AmountFormatter.parseAmount(raw).toInt()
            if (p !in 1..1000) {
                _uiState.update { it.copy(errorMessage = "عیار باید عددی بین ۱ تا ۱۰۰۰ باشد.") }
                return
            }
            p
        }

        val currentPrice = AmountFormatter.parseAmount(state.currentUnitPriceDigits)
        var initialQty: Double? = null
        var initialBuyPrice: Long? = null
        var initialFee = 0L

        if (!state.isEditMode && state.includeInitialLot) {
            val qty = AssetFormatters.parseDecimalInput(state.initialQuantityInput)
            if (qty == null || qty <= 0.0) {
                _uiState.update { it.copy(errorMessage = "لطفاً مقدار خرید اولیه را به درستی وارد کنید (عدد بزرگ‌تر از صفر).") }
                return
            }
            initialFee = AmountFormatter.parseAmount(state.initialFeeDigits)
            if (state.initialPriceMode == AssetPriceInputMode.TOTAL_AMOUNT) {
                val totalPaid = AmountFormatter.parseAmount(state.initialTotalPaidDigits)
                if (totalPaid <= 0L) {
                    _uiState.update { it.copy(errorMessage = "لطفاً مبلغ کل پرداختی را وارد کنید.") }
                    return
                }
                if (initialFee >= totalPaid) {
                    _uiState.update { it.copy(errorMessage = "کارمزد نمی‌تواند بیشتر یا مساوی مبلغ کل پرداختی باشد.") }
                    return
                }
            }
            val buyPrice = state.computedInitialUnitPrice
            if (buyPrice <= 0L) {
                _uiState.update { it.copy(errorMessage = "لطفاً قیمت خرید اولیه را وارد کنید.") }
                return
            }
            initialQty = qty
            initialBuyPrice = buyPrice
            if (state.linkToBankAccount && state.selectedAccountId == null) {
                _uiState.update { it.copy(errorMessage = "برای کسر از حساب بانکی، یک حساب انتخاب کنید.") }
                return
            }
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                if (state.isEditMode && existingAsset != null) {
                    val prev = existingAsset!!
                    val priceChanged = currentPrice != prev.currentUnitPrice
                    assetRepository.updateAsset(
                        prev.copy(
                            name = trimmedName,
                            category = state.category,
                            symbol = state.symbol.trim().takeIf { it.isNotEmpty() },
                            unit = state.unit,
                            purity = parsedPurity,
                            currentUnitPrice = currentPrice,
                            lastPriceUpdatedAt = if (priceChanged) System.currentTimeMillis() else prev.lastPriceUpdatedAt,
                            priceSource = if (priceChanged) "دستی" else prev.priceSource,
                            storageLocation = state.storageLocation.trim().takeIf { it.isNotEmpty() },
                            referenceCode = state.referenceCode.trim().takeIf { it.isNotEmpty() },
                            note = state.note.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                } else {
                    val effectiveCurrentPrice = if (currentPrice > 0L) currentPrice else (initialBuyPrice ?: 0L)
                    assetRepository.createAssetWithOptionalInitialLot(
                        asset = AssetEntity(
                            name = trimmedName,
                            category = state.category,
                            symbol = state.symbol.trim().takeIf { it.isNotEmpty() },
                            unit = state.unit,
                            purity = parsedPurity,
                            currentUnitPrice = effectiveCurrentPrice,
                            lastPriceUpdatedAt = if (effectiveCurrentPrice > 0L) System.currentTimeMillis() else null,
                            priceSource = if (effectiveCurrentPrice > 0L) "ثبت اولیه" else null,
                            storageLocation = state.storageLocation.trim().takeIf { it.isNotEmpty() },
                            referenceCode = state.referenceCode.trim().takeIf { it.isNotEmpty() },
                            note = state.note.trim().takeIf { it.isNotEmpty() }
                        ),
                        initialQuantity = initialQty,
                        initialUnitPrice = initialBuyPrice,
                        initialFeeAmount = initialFee,
                        initialDate = state.initialDate,
                        initialNote = state.note.trim().takeIf { it.isNotEmpty() },
                        linkToBankAccountId = if (state.includeInitialLot && state.linkToBankAccount) state.selectedAccountId else null
                    )
                }
                _uiState.update { it.copy(isSaving = false, isSuccess = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "خطا در ذخیره دارایی"
                    )
                }
            }
        }
    }
}

class AddEditAssetViewModelFactory(
    private val assetId: Long?,
    private val assetRepository: AssetRepository,
    private val accountRepository: AccountRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AddEditAssetViewModel(assetId, assetRepository, accountRepository) as T
    }
}
