package com.example.ui.screens.scan_sms

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.TransactionType
import com.example.data.repository.AccountRepository
import com.example.data.repository.SmsPatternRepository
import com.example.data.repository.TransactionRepository
import com.example.util.DetectedTransfer
import com.example.util.ParsedSms
import com.example.util.SmsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ScanTransactionTypeFilter {
    ALL,
    EXPENSE,
    INCOME,
    TRANSFER
}

enum class ScanRegistrationFilter {
    ALL,
    UNREGISTERED,
    REGISTERED
}

sealed interface ScanFeedEntry {
    val stableKey: String
    val sortTimestamp: Long
    val isRegistered: Boolean

    data class SingleSms(
        val item: ScannedSmsItem,
        val matchingTransfer: DetectedTransfer? = null
    ) : ScanFeedEntry {
        override val stableKey: String get() = "sms_${item.id}"
        override val sortTimestamp: Long get() = item.date
        override val isRegistered: Boolean get() = item.isRegistered
    }

    data class Transfer(
        val transfer: DetectedTransfer
    ) : ScanFeedEntry {
        override val stableKey: String get() = "transfer_${transfer.id}"
        override val sortTimestamp: Long
            get() = maxOf(transfer.withdrawalItem.date, transfer.depositItem.date)
        override val isRegistered: Boolean get() = transfer.isRegistered
    }
}

data class ScannedSmsItem(
    val id: String,
    val parsedSms: ParsedSms,
    val rawText: String,
    val smsHash: String,
    val date: Long,
    val isRecognized: Boolean = true,
    val isRegistered: Boolean = false,
    val sender: String = "",
    val balanceDiff: Long? = null,
    val matchedAccountId: Long? = null,
    val receivedAt: Long = 0L,
    val ambiguousAccountIds: List<Long> = emptyList(),
    val isAccountAmbiguous: Boolean = false
)

data class AccountReconciliationAlert(
    val accountId: Long,
    val accountName: String,
    val appBalance: Long,
    val bankBalance: Long,
    val diff: Long,
    val latestSmsDate: Long
)

data class ScanSmsUiState(
    val selectedDays: Int = com.example.util.Constants.DEFAULT_SMS_SCAN_DAYS,
    val daysInputText: String = com.example.util.Constants.DEFAULT_SMS_SCAN_DAYS.toString(),
    val availableAccounts: List<AccountEntity> = emptyList(),
    val senderCountByAccountId: Map<Long, Int> = emptyMap(),
    val totalConfiguredSenders: Int = 0,
    val selectedAccountId: Long? = null,
    val onlyConfiguredSenders: Boolean = false,
    val typeFilter: ScanTransactionTypeFilter = ScanTransactionTypeFilter.ALL,
    val registrationFilter: ScanRegistrationFilter = ScanRegistrationFilter.ALL,
    val searchQuery: String = "",
    val dismissedTransferIds: Set<String> = emptySet(),
    val emptyReasonMessage: String? = null,
    val isLoading: Boolean = false,
    val scannedList: List<ScannedSmsItem> = emptyList(),
    val detectedTransfers: List<DetectedTransfer> = emptyList(),
    val reconciliationAlerts: List<AccountReconciliationAlert> = emptyList(),
    val hasPermission: Boolean = false,
    val isScanCompleted: Boolean = false,
    val errorMessage: String? = null,
    val ignoredCount: Int = 0
) {
    val activeScopeSenderCount: Int
        get() = if (selectedAccountId == null) {
            totalConfiguredSenders
        } else {
            senderCountByAccountId[selectedAccountId] ?: 0
        }

    val hasActiveResultFilters: Boolean
        get() = typeFilter != ScanTransactionTypeFilter.ALL ||
            registrationFilter != ScanRegistrationFilter.ALL ||
            searchQuery.isNotBlank()
}

class ScanSmsViewModel(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val smsPatternRepository: SmsPatternRepository,
    private val accountSmsSenderRepository: com.example.data.repository.AccountSmsSenderRepository? = null,
    private val reconciliationRepository: com.example.data.repository.ReconciliationRepository? = null,
    private val preferences: com.example.util.Preferences? = null
) : ViewModel() {

    private val initialDays = (preferences?.smsScanDays ?: com.example.util.Constants.DEFAULT_SMS_SCAN_DAYS)
        .coerceIn(1, 365)

    private var userExplicitlyToggledSenderFilter =
        preferences?.hasExplicitSmsScanOnlyConfiguredSendersPref() == true

    private val initialOnlyConfiguredSenders = if (userExplicitlyToggledSenderFilter) {
        preferences?.smsScanOnlyConfiguredSenders ?: false
    } else {
        false
    }

    private val _uiState = MutableStateFlow(
        ScanSmsUiState(
            selectedDays = initialDays,
            daysInputText = initialDays.toString(),
            onlyConfiguredSenders = initialOnlyConfiguredSenders
        )
    )
    val uiState: StateFlow<ScanSmsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            accountRepository.allAccounts
                .catch { /* Ignore account stream errors */ }
                .collect { accounts ->
                    _uiState.update { state ->
                        val validSelectedId = state.selectedAccountId?.takeIf { selId ->
                            accounts.any { it.id == selId }
                        }
                        state.copy(
                            availableAccounts = accounts,
                            selectedAccountId = validSelectedId
                        )
                    }
                }
        }

        if (accountSmsSenderRepository != null) {
            viewModelScope.launch {
                accountSmsSenderRepository.getAllSenders()
                    .catch { /* Ignore sender stream errors */ }
                    .collect { senders ->
                        val nonBlank = senders.filter { it.address.isNotBlank() }
                        val countsByAccount = nonBlank.groupingBy { it.accountId }.eachCount()
                        val totalDistinct = nonBlank.map { it.address.trim() }.distinct().size
                        _uiState.update { state ->
                            val autoOnlySenders = if (!userExplicitlyToggledSenderFilter) {
                                totalDistinct > 0
                            } else {
                                state.onlyConfiguredSenders
                            }
                            state.copy(
                                senderCountByAccountId = countsByAccount,
                                totalConfiguredSenders = totalDistinct,
                                onlyConfiguredSenders = autoOnlySenders
                            )
                        }
                    }
            }
        }
    }

    fun updatePermissionState(hasPermission: Boolean) {
        _uiState.update { it.copy(hasPermission = hasPermission) }
    }

    fun setSelectedDays(days: Int) {
        val clamped = days.coerceIn(1, 365)
        preferences?.smsScanDays = clamped
        _uiState.update {
            it.copy(
                selectedDays = clamped,
                daysInputText = clamped.toString()
            )
        }
    }

    fun onDaysInputChange(raw: String) {
        val normalized = normalizeDigitsToAscii(raw).filter { it.isDigit() }.take(3)
        if (normalized.isEmpty()) {
            _uiState.update { it.copy(daysInputText = "") }
            return
        }
        val parsed = normalized.toIntOrNull()
        if (parsed != null && parsed > 0) {
            val clamped = parsed.coerceIn(1, 365)
            preferences?.smsScanDays = clamped
            _uiState.update {
                it.copy(
                    selectedDays = clamped,
                    daysInputText = if (parsed > 365) clamped.toString() else normalized
                )
            }
        } else {
            _uiState.update { it.copy(daysInputText = normalized) }
        }
    }

    fun adjustSelectedDays(delta: Int) {
        val base = _uiState.value.daysInputText.toIntOrNull() ?: _uiState.value.selectedDays
        setSelectedDays(base + delta)
    }

    fun selectAccount(accountId: Long?, contextForAutoRescan: Context? = null) {
        val previous = _uiState.value.selectedAccountId
        if (previous == accountId) return
        _uiState.update {
            it.copy(
                selectedAccountId = accountId,
                emptyReasonMessage = null
            )
        }
        if (contextForAutoRescan != null && _uiState.value.isScanCompleted && _uiState.value.hasPermission) {
            scanSms(contextForAutoRescan)
        }
    }

    fun setOnlyConfiguredSenders(enabled: Boolean, contextForAutoRescan: Context? = null) {
        userExplicitlyToggledSenderFilter = true
        preferences?.smsScanOnlyConfiguredSenders = enabled
        val previous = _uiState.value.onlyConfiguredSenders
        _uiState.update {
            it.copy(
                onlyConfiguredSenders = enabled,
                emptyReasonMessage = null
            )
        }
        if (previous != enabled && contextForAutoRescan != null && _uiState.value.isScanCompleted && _uiState.value.hasPermission) {
            scanSms(contextForAutoRescan)
        }
    }

    fun setTypeFilter(filter: ScanTransactionTypeFilter) {
        _uiState.update { it.copy(typeFilter = filter) }
    }

    fun setRegistrationFilter(filter: ScanRegistrationFilter) {
        _uiState.update { it.copy(registrationFilter = filter) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun resetResultFilters() {
        _uiState.update {
            it.copy(
                typeFilter = ScanTransactionTypeFilter.ALL,
                registrationFilter = ScanRegistrationFilter.ALL,
                searchQuery = ""
            )
        }
    }

    fun splitTransfer(transferId: String) {
        _uiState.update { state ->
            state.copy(dismissedTransferIds = state.dismissedTransferIds + transferId)
        }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun scanSms(context: Context) {
        val currentState = _uiState.value
        val parsedDays = (currentState.daysInputText.toIntOrNull() ?: currentState.selectedDays)
            .coerceIn(1, 365)
        preferences?.smsScanDays = parsedDays
        val days = parsedDays
        val selectedAccountId = currentState.selectedAccountId
        val onlyConfiguredSenders = currentState.onlyConfiguredSenders

        _uiState.update {
            it.copy(
                selectedDays = days,
                daysInputText = days.toString(),
                isLoading = true,
                errorMessage = null,
                emptyReasonMessage = null,
                dismissedTransferIds = emptySet()
            )
        }

        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val existingTransactions = transactionRepository.getAllTransactionsWithDetailsList()
                    val allAccounts = accountRepository.getAllAccountsList()
                    val allSenders = try {
                        accountSmsSenderRepository?.getAllSendersList() ?: emptyList()
                    } catch (e: Exception) {
                        emptyList()
                    }
                    val accountMap = allAccounts.associateBy { it.id }

                    // If user strictly checked "only configured senders", verify at least one sender exists in scope
                    if (onlyConfiguredSenders) {
                        val scopeSenders = com.example.util.SmsAccountMatcher.getActiveSendersForScope(
                            allAccounts = allAccounts,
                            allSenders = allSenders,
                            selectedAccountId = selectedAccountId
                        )
                        if (scopeSenders.isEmpty()) {
                            val reason = if (selectedAccountId != null) {
                                val accName = accountMap[selectedAccountId]?.name ?: "انتخاب‌شده"
                                "برای حساب «$accName» سرشماره پیامکی تعریف نشده است. گزینه «فقط سرشماره‌های تعریف‌شده» را خاموش کنید یا برای این حساب سرشماره اضافه کنید."
                            } else {
                                "هیچ سرشماره پیامکی برای حساب‌ها تعریف نشده است. گزینه «فقط سرشماره‌های تعریف‌شده» را خاموش کنید تا همه پیامک‌ها اسکن شوند."
                            }
                            return@withContext ScanResultPayload(
                                items = emptyList(),
                                transfers = emptyList(),
                                alerts = emptyList(),
                                emptyReason = reason
                            )
                        }
                    }

                    val patterns = try {
                        smsPatternRepository.getActivePatternsList()
                    } catch (e: Exception) {
                        emptyList()
                    }

                    val scannedResult = mutableListOf<ScannedSmsItem>()
                    val consumedManualTxIds = mutableSetOf<Long>()
                    val seenHashes = mutableSetOf<String>()
                    val ignoredHashes = com.example.util.IgnoredSmsStore.getIgnoredHashes(context)

                    val uri = Uri.parse("content://sms/inbox")
                    val projection = arrayOf("_id", "address", "body", "date")
                    val startTime = System.currentTimeMillis() - (days.toLong() * 24 * 60 * 60 * 1000)

                    val (selection, selectionArgs) = com.example.util.SmsAccountMatcher.buildSmsQuerySelection(
                        startTime = startTime,
                        allAccounts = allAccounts,
                        allSenders = allSenders,
                        onlyConfiguredSenders = onlyConfiguredSenders,
                        selectedAccountId = selectedAccountId
                    )

                    val cursor = context.contentResolver.query(
                        uri, projection, selection, selectionArgs, "date DESC"
                    )

                    cursor?.use { c ->
                        val addressIndex = c.getColumnIndex("address")
                        val bodyIndex = c.getColumnIndex("body")
                        val dateIndex = c.getColumnIndex("date")

                        while (c.moveToNext()) {
                            val sender = if (addressIndex != -1) c.getString(addressIndex) ?: "" else ""
                            val body = if (bodyIndex != -1) c.getString(bodyIndex) else ""
                            val date = if (dateIndex != -1) c.getLong(dateIndex) else System.currentTimeMillis()

                            if (body.isBlank()) continue

                            // 1. Filter out OTP / Second Passwords / Verification codes
                            if (isOtpSms(body)) continue

                            // 2. Parse SMS with sender priority, exact-balance disambiguation, and ambiguity-safe account resolution
                            val (parsed, resolution) = com.example.util.SmsAccountMatcher.parseSmsWithSenderPriorityAndResolution(
                                body = body,
                                smsSender = sender,
                                allAccounts = allAccounts,
                                allSenders = allSenders,
                                patterns = patterns,
                                balanceProvider = { candidateIds ->
                                    val candidateTs = com.example.util.PatternMatcher.resolveReliableSmsTimestamp(
                                        parsedDate = null,
                                        smsText = body,
                                        receivedAt = date
                                    )
                                    candidateIds.mapNotNull { candidateId ->
                                        accountRepository.calculateAppBalanceAtDate(candidateId, candidateTs)
                                            ?.let { candidateId to it }
                                    }.toMap()
                                }
                            )
                            val matchedAcc = resolution.resolvedAccount

                            // Strict check: only include SMS where amount, date, and transactionType are all non-null and amount > 0
                            val amt = parsed.amount
                            val smsDate = com.example.util.PatternMatcher.resolveReliableSmsTimestamp(
                                parsedDate = parsed.date,
                                smsText = body,
                                receivedAt = date
                            )
                            val txType = parsed.transactionType
                            val isStrictlyMatched = (amt != null && amt > 0L && txType != null)

                            if (isStrictlyMatched) {
                                val accountIdent = parsed.accountIdentifier?.trim() ?: ""
                                val bankName = parsed.bankName?.trim() ?: ""

                                val effectiveAccountIdent = if (accountIdent.isNotBlank()) accountIdent else (matchedAcc?.cardNumber?.takeLast(4) ?: "")
                                val effectiveBankName = if (bankName.isNotBlank()) bankName else (matchedAcc?.name ?: "")
                                val extractedBalance = parsed.balance ?: com.example.util.PatternMatcher.extractBalanceFromText(body)
                                val effectiveParsed = parsed.copy(
                                    bankName = if (parsed.bankName.isNullOrBlank()) matchedAcc?.name else parsed.bankName,
                                    accountIdentifier = if (parsed.accountIdentifier.isNullOrBlank()) (matchedAcc?.cardNumber?.takeLast(4) ?: "") else parsed.accountIdentifier,
                                    date = smsDate,
                                    balance = extractedBalance
                                )

                                // Calculate canonical v2 SHA-256 hash including transactionType & accountIdentifier
                                val hash = com.example.util.SmsHashUtil.calculateHash(
                                    sender = sender,
                                    amount = amt,
                                    date = smsDate,
                                    text = body,
                                    transactionType = txType,
                                    accountIdentifier = effectiveAccountIdent
                                )

                                // Avoid duplicate within current scan list or user-ignored SMS
                                if (hash in ignoredHashes || !seenHashes.add(hash)) continue

                                val legacyHashes = com.example.util.SmsHashUtil.buildLegacyHashes(
                                    sender = sender,
                                    amount = amt,
                                    date = smsDate,
                                    text = body,
                                    accountIdentifier = effectiveAccountIdent
                                )

                                val isRegistered = com.example.util.SmsDeduplicator.isSmsRegistered(
                                    candidate = com.example.util.SmsDeduplicator.SmsCandidate(
                                        transactionType = txType,
                                        amount = amt,
                                        date = smsDate,
                                        primaryHash = hash,
                                        legacyHashes = legacyHashes,
                                        matchedAccountId = matchedAcc?.id,
                                        accountIdent = effectiveAccountIdent,
                                        bankName = effectiveBankName
                                    ),
                                    existingTransactions = existingTransactions,
                                    accountsById = accountMap,
                                    consumedManualTxIds = consumedManualTxIds
                                )

                                scannedResult.add(
                                    ScannedSmsItem(
                                        id = hash,
                                        parsedSms = effectiveParsed,
                                        rawText = body,
                                        smsHash = hash,
                                        date = smsDate,
                                        isRecognized = true,
                                        isRegistered = isRegistered,
                                        sender = sender,
                                        balanceDiff = null,
                                        matchedAccountId = matchedAcc?.id,
                                        receivedAt = date,
                                        ambiguousAccountIds = if (resolution.isAmbiguous) resolution.candidateAccounts.map { it.id } else emptyList(),
                                        isAccountAmbiguous = resolution.isAmbiguous
                                    )
                                )
                            }
                        }
                    }

                    val allTransfers = com.example.util.TransferDetector.findTransfers(scannedResult, allAccounts, existingTransactions)
                    val registeredTransferHashes = allTransfers.filter { it.isRegistered }
                        .flatMap { listOf(it.withdrawalItem.smsHash, it.depositItem.smsHash) }
                        .toSet()

                    val markedItems = if (registeredTransferHashes.isNotEmpty()) {
                        scannedResult.map { item ->
                            if (registeredTransferHashes.contains(item.smsHash)) item.copy(isRegistered = true) else item
                        }
                    } else {
                        scannedResult
                    }

                    // Apply account filter if a specific account is selected
                    val scopedItems = if (selectedAccountId != null) {
                        markedItems.filter { item ->
                            com.example.util.SmsAccountMatcher.matchesSelectedAccount(
                                item = item,
                                selectedAccountId = selectedAccountId,
                                allAccounts = allAccounts,
                                allSenders = allSenders
                            )
                        }
                    } else {
                        markedItems
                    }

                    val scopedTransfers = if (selectedAccountId != null) {
                        allTransfers.filter { tr ->
                            tr.sourceAccount?.id == selectedAccountId ||
                                tr.destAccount?.id == selectedAccountId ||
                                com.example.util.SmsAccountMatcher.matchesSelectedAccount(tr.withdrawalItem, selectedAccountId, allAccounts, allSenders) ||
                                com.example.util.SmsAccountMatcher.matchesSelectedAccount(tr.depositItem, selectedAccountId, allAccounts, allSenders)
                        }
                    } else {
                        allTransfers
                    }

                    val sortedItems = sortScannedItems(scopedItems)
                    val sortedTransfers = sortDetectedTransfers(scopedTransfers)
                    val alerts = computeAccountReconciliationAlerts(sortedItems, allAccounts)

                    ScanResultPayload(
                        items = sortedItems,
                        transfers = sortedTransfers,
                        alerts = alerts,
                        emptyReason = null
                    )
                }

                val ignoredCount = com.example.util.IgnoredSmsStore.count(context)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        scannedList = result.items,
                        detectedTransfers = result.transfers,
                        reconciliationAlerts = result.alerts,
                        emptyReasonMessage = result.emptyReason,
                        isScanCompleted = true,
                        ignoredCount = ignoredCount
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "خطا در اسکن پیامک‌ها: ${e.message}",
                        isScanCompleted = true
                    )
                }
            }
        }
    }

    fun markItemAsRegistered(smsHash: String) {
        if (smsHash.isBlank()) return
        val targetTokens = com.example.util.SmsHashUtil.extractHashTokens(smsHash)
        if (targetTokens.isEmpty()) return
        _uiState.update { state ->
            val updated = state.scannedList.map { item ->
                val itemTokens = com.example.util.SmsHashUtil.extractHashTokens(item.smsHash)
                if (itemTokens.any { it in targetTokens }) {
                    item.copy(isRegistered = true)
                } else item
            }
            val updatedTransfers = state.detectedTransfers.map { tr ->
                val wTokens = com.example.util.SmsHashUtil.extractHashTokens(tr.withdrawalItem.smsHash)
                val dTokens = com.example.util.SmsHashUtil.extractHashTokens(tr.depositItem.smsHash)
                val matchesW = wTokens.any { it in targetTokens }
                val matchesD = dTokens.any { it in targetTokens }
                val updatedW = if (matchesW) tr.withdrawalItem.copy(isRegistered = true) else tr.withdrawalItem
                val updatedD = if (matchesD) tr.depositItem.copy(isRegistered = true) else tr.depositItem

                when {
                    tr.id == smsHash || (updatedW.isRegistered && updatedD.isRegistered) -> {
                        tr.copy(
                            withdrawalItem = updatedW.copy(isRegistered = true),
                            depositItem = updatedD.copy(isRegistered = true),
                            isRegistered = true,
                            isPartiallyRegistered = false
                        )
                    }
                    updatedW.isRegistered != updatedD.isRegistered -> {
                        tr.copy(
                            withdrawalItem = updatedW,
                            depositItem = updatedD,
                            isPartiallyRegistered = true,
                            ambiguityReason = tr.ambiguityReason ?: "یکی از دو پیامک این انتقال قبلاً ثبت شده است"
                        )
                    }
                    else -> tr
                }
            }
            state.copy(
                scannedList = sortScannedItems(updated),
                detectedTransfers = sortDetectedTransfers(updatedTransfers)
            )
        }
    }

    fun ignoreItem(context: Context, item: ScannedSmsItem) {
        if (item.smsHash.isBlank()) return
        com.example.util.IgnoredSmsStore.addIgnoredHash(context, item.smsHash)
        runCatching {
            com.example.widget.WidgetDataStore.removeItem(context, item.smsHash)
            com.example.widget.WidgetStatusHelper.updateAllWidgets(context)
        }
        val newIgnoredCount = com.example.util.IgnoredSmsStore.count(context)
        _uiState.update { state ->
            val updatedList = state.scannedList.filterNot { it.smsHash == item.smsHash || it.id == item.id }
            val updatedTransfers = state.detectedTransfers.filterNot {
                it.withdrawalItem.smsHash == item.smsHash || it.depositItem.smsHash == item.smsHash
            }
            state.copy(
                scannedList = updatedList,
                detectedTransfers = updatedTransfers,
                ignoredCount = newIgnoredCount
            )
        }
    }

    fun restoreIgnoredItem(context: Context, item: ScannedSmsItem) {
        if (item.smsHash.isBlank()) return
        com.example.util.IgnoredSmsStore.removeIgnoredHash(context, item.smsHash)
        val newIgnoredCount = com.example.util.IgnoredSmsStore.count(context)
        _uiState.update { state ->
            val merged = if (state.scannedList.any { it.smsHash == item.smsHash }) {
                state.scannedList
            } else {
                sortScannedItems(state.scannedList + item)
            }
            state.copy(
                scannedList = merged,
                ignoredCount = newIgnoredCount
            )
        }
    }

    fun ignoreTransfer(context: Context, transfer: DetectedTransfer) {
        val hashes = listOf(transfer.withdrawalItem.smsHash, transfer.depositItem.smsHash)
            .filter { it.isNotBlank() }
        if (hashes.isEmpty()) return
        hashes.forEach { hash ->
            com.example.util.IgnoredSmsStore.addIgnoredHash(context, hash)
        }
        runCatching {
            hashes.forEach { hash ->
                com.example.widget.WidgetDataStore.removeItem(context, hash)
            }
            com.example.widget.WidgetStatusHelper.updateAllWidgets(context)
        }
        val newIgnoredCount = com.example.util.IgnoredSmsStore.count(context)
        val hashSet = hashes.toSet()
        _uiState.update { state ->
            val updatedList = state.scannedList.filterNot { it.smsHash in hashSet || it.id in hashSet }
            val updatedTransfers = state.detectedTransfers.filterNot {
                it.id == transfer.id ||
                    it.withdrawalItem.smsHash in hashSet ||
                    it.depositItem.smsHash in hashSet
            }
            state.copy(
                scannedList = updatedList,
                detectedTransfers = updatedTransfers,
                ignoredCount = newIgnoredCount
            )
        }
    }

    fun restoreIgnoredTransfer(context: Context, transfer: DetectedTransfer) {
        val hashes = listOf(transfer.withdrawalItem.smsHash, transfer.depositItem.smsHash)
            .filter { it.isNotBlank() }
        hashes.forEach { hash ->
            com.example.util.IgnoredSmsStore.removeIgnoredHash(context, hash)
        }
        val newIgnoredCount = com.example.util.IgnoredSmsStore.count(context)
        _uiState.update { state ->
            val existingHashes = state.scannedList.map { it.smsHash }.toSet()
            val toAdd = listOf(transfer.withdrawalItem, transfer.depositItem)
                .filter { it.smsHash !in existingHashes }
            val mergedItems = sortScannedItems(state.scannedList + toAdd)
            val mergedTransfers = if (state.detectedTransfers.any { it.id == transfer.id }) {
                state.detectedTransfers
            } else {
                sortDetectedTransfers(state.detectedTransfers + transfer)
            }
            state.copy(
                scannedList = mergedItems,
                detectedTransfers = mergedTransfers,
                ignoredCount = newIgnoredCount
            )
        }
    }

    fun clearIgnoredItems(context: Context) {
        com.example.util.IgnoredSmsStore.clearAll(context)
        _uiState.update { it.copy(ignoredCount = 0) }
        if (_uiState.value.hasPermission) {
            scanSms(context)
        }
    }

    fun refreshRegisteredStatus() {
        val currentScanned = _uiState.value.scannedList
        if (currentScanned.isEmpty()) return
        val selectedAccountId = _uiState.value.selectedAccountId
        viewModelScope.launch {
            try {
                val (sortedItems, sortedTransfers, alerts) = withContext(Dispatchers.IO) {
                    val existingTransactions = transactionRepository.getAllTransactionsWithDetailsList()
                    val allAccounts = accountRepository.getAllAccountsList()
                    val allSenders = try {
                        accountSmsSenderRepository?.getAllSendersList() ?: emptyList()
                    } catch (e: Exception) {
                        emptyList()
                    }
                    val accountMap = allAccounts.associateBy { it.id }
                    val consumedManualTxIds = mutableSetOf<Long>()

                    val updatedList = currentScanned.map { item ->
                        if (item.isRegistered) item
                        else {
                            val amt = item.parsedSms.amount ?: 0L
                            val smsDate = item.parsedSms.date ?: item.date
                            val txType = item.parsedSms.transactionType ?: TransactionType.EXPENSE
                            val accountIdent = item.parsedSms.accountIdentifier?.trim() ?: ""
                            val bankName = item.parsedSms.bankName?.trim() ?: ""
                            val legacyHashes = com.example.util.SmsHashUtil.buildLegacyHashes(
                                sender = item.sender,
                                amount = amt,
                                date = smsDate,
                                text = item.rawText,
                                accountIdentifier = accountIdent
                            )

                            val isRegistered = com.example.util.SmsDeduplicator.isSmsRegistered(
                                candidate = com.example.util.SmsDeduplicator.SmsCandidate(
                                    transactionType = txType,
                                    amount = amt,
                                    date = smsDate,
                                    primaryHash = item.smsHash,
                                    legacyHashes = legacyHashes,
                                    matchedAccountId = item.matchedAccountId,
                                    accountIdent = accountIdent,
                                    bankName = bankName
                                ),
                                existingTransactions = existingTransactions,
                                accountsById = accountMap,
                                consumedManualTxIds = consumedManualTxIds
                            )
                            if (isRegistered) item.copy(isRegistered = true) else item
                        }
                    }

                    val detected = com.example.util.TransferDetector.findTransfers(updatedList, allAccounts, existingTransactions)
                    val scopedTransfers = if (selectedAccountId != null) {
                        detected.filter { tr ->
                            tr.sourceAccount?.id == selectedAccountId ||
                                tr.destAccount?.id == selectedAccountId ||
                                com.example.util.SmsAccountMatcher.matchesSelectedAccount(tr.withdrawalItem, selectedAccountId, allAccounts, allSenders) ||
                                com.example.util.SmsAccountMatcher.matchesSelectedAccount(tr.depositItem, selectedAccountId, allAccounts, allSenders)
                        }
                    } else {
                        detected
                    }

                    val registeredTransferHashes = scopedTransfers.filter { it.isRegistered }
                        .flatMap { listOf(it.withdrawalItem.smsHash, it.depositItem.smsHash) }
                        .toSet()

                    val finalList = if (registeredTransferHashes.isNotEmpty()) {
                        updatedList.map { item ->
                            if (registeredTransferHashes.contains(item.smsHash)) item.copy(isRegistered = true) else item
                        }
                    } else {
                        updatedList
                    }

                    val sorted = sortScannedItems(finalList)
                    val alertsResult = computeAccountReconciliationAlerts(sorted, allAccounts)
                    Triple(sorted, sortDetectedTransfers(scopedTransfers), alertsResult)
                }

                _uiState.update { state ->
                    state.copy(
                        scannedList = sortedItems,
                        detectedTransfers = sortedTransfers,
                        reconciliationAlerts = alerts
                    )
                }
            } catch (e: Exception) {
                // Ignore refresh failure
            }
        }
    }

    /**
     * Checks account balance vs latest bank SMS balance ONLY for accounts where ALL recognized
     * SMS items in the scan are already registered. Also updates the latest bank balance snapshot.
     */
    private suspend fun computeAccountReconciliationAlerts(
        items: List<ScannedSmsItem>,
        allAccounts: List<AccountEntity>
    ): List<AccountReconciliationAlert> {
        val repo = reconciliationRepository ?: return emptyList()
        if (items.isEmpty()) return emptyList()

        val accountMap = allAccounts.associateBy { it.id }
        val alerts = mutableListOf<AccountReconciliationAlert>()

        val grouped = items.filter { it.matchedAccountId != null }.groupBy { it.matchedAccountId!! }
        for ((accountId, accItems) in grouped) {
            // Only apply reconciliation when ALL recognized SMS for this account are registered
            if (accItems.isEmpty() || accItems.any { !it.isRegistered }) continue

            val latestWithBalance = accItems
                .filter { (it.parsedSms.balance ?: com.example.util.PatternMatcher.extractBalanceFromText(it.rawText)) != null }
                .maxWithOrNull(
                    compareBy<ScannedSmsItem> { if (it.receivedAt > 0L) it.receivedAt else it.date }
                        .thenBy { it.date }
                ) ?: continue

            val bankBalance = latestWithBalance.parsedSms.balance
                ?: com.example.util.PatternMatcher.extractBalanceFromText(latestWithBalance.rawText)
                ?: continue

            val reliableSmsDate = com.example.util.PatternMatcher.resolveReliableSmsTimestamp(
                parsedDate = latestWithBalance.parsedSms.date ?: latestWithBalance.date,
                smsText = latestWithBalance.rawText,
                receivedAt = latestWithBalance.receivedAt
            )

            runCatching {
                repo.cleanupInvalidFutureSnapshots(accountId)
                repo.recordSnapshot(
                    accountId = accountId,
                    smsDate = reliableSmsDate,
                    balance = bankBalance,
                    smsHash = latestWithBalance.smsHash
                )
            }

            val appBalance = repo.calculateAppBalanceAtDate(accountId, reliableSmsDate) ?: continue
            val diff = bankBalance - appBalance
            if (diff != 0L) {
                val accountName = accountMap[accountId]?.name ?: "حساب بانکی"
                alerts.add(
                    AccountReconciliationAlert(
                        accountId = accountId,
                        accountName = accountName,
                        appBalance = appBalance,
                        bankBalance = bankBalance,
                        diff = diff,
                        latestSmsDate = reliableSmsDate
                    )
                )
            }
        }

        return alerts
    }

    private fun isOtpSms(text: String): Boolean {
        return SmsParser.isNonTransactionOrOtpSms(text)
    }

    private data class ScanResultPayload(
        val items: List<ScannedSmsItem>,
        val transfers: List<DetectedTransfer>,
        val alerts: List<AccountReconciliationAlert>,
        val emptyReason: String?
    )

    companion object {

        internal fun normalizeDigitsToAscii(input: String): String {
            val sb = StringBuilder(input.length)
            for (ch in input) {
                when (ch) {
                    in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                    in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun sortScannedItems(items: List<ScannedSmsItem>): List<ScannedSmsItem> {
            return items.sortedWith(
                compareBy<ScannedSmsItem> { it.isRegistered }
                    .thenByDescending { it.date }
            )
        }

        fun sortDetectedTransfers(
            transfers: List<DetectedTransfer>
        ): List<DetectedTransfer> {
            return transfers.sortedWith(
                compareBy<DetectedTransfer> { it.isRegistered }
                    .thenByDescending { maxOf(it.withdrawalItem.date, it.depositItem.date) }
            )
        }

        /**
         * Builds a unified chronological feed where:
         * 1. All unregistered entries come first (newest first), with unregistered interbank
         *    transfers placed inline at their natural timestamp instead of pinned to the top.
         * 2. All registered entries come after (newest first), with registered interbank
         *    transfers placed inline at their natural timestamp.
         *
         * Clean (non-partially-registered, non-split) transfers collapse their two constituent
         * SMS items into a single inline [ScanFeedEntry.Transfer] card so they are not duplicated.
         * Partially registered or user-split transfers keep their individual [ScanFeedEntry.SingleSms]
         * items so each side sits in its true registration section.
         */
        fun buildUnifiedFeed(
            items: List<ScannedSmsItem>,
            transfers: List<DetectedTransfer>,
            dismissedTransferIds: Set<String> = emptySet()
        ): List<ScanFeedEntry> {
            val activeTransfers = transfers.filter { it.id !in dismissedTransferIds }
            val collapsedTransfers = activeTransfers.filter { !it.isPartiallyRegistered }

            val collapsedSmsIds = HashSet<String>(collapsedTransfers.size * 2)
            collapsedTransfers.forEach { tr ->
                collapsedSmsIds.add(tr.withdrawalItem.id)
                collapsedSmsIds.add(tr.depositItem.id)
            }

            val transferBySmsId = HashMap<String, DetectedTransfer>(activeTransfers.size * 2)
            activeTransfers.forEach { tr ->
                transferBySmsId[tr.withdrawalItem.id] = tr
                transferBySmsId[tr.depositItem.id] = tr
            }

            val entries = ArrayList<ScanFeedEntry>(items.size + collapsedTransfers.size)
            collapsedTransfers.forEach { tr ->
                entries.add(ScanFeedEntry.Transfer(tr))
            }
            items.forEach { item ->
                if (item.id !in collapsedSmsIds) {
                    entries.add(
                        ScanFeedEntry.SingleSms(
                            item = item,
                            matchingTransfer = transferBySmsId[item.id]
                        )
                    )
                }
            }

            return entries.sortedWith(
                compareBy<ScanFeedEntry> { it.isRegistered }
                    .thenByDescending { it.sortTimestamp }
                    .thenBy { it.stableKey }
            )
        }

        /**
         * Applies instant client-side filters (registration status, transaction type, and
         * text/amount search) to the unified chronological feed while preserving ordering.
         */
        fun filterFeed(
            entries: List<ScanFeedEntry>,
            typeFilter: ScanTransactionTypeFilter = ScanTransactionTypeFilter.ALL,
            registrationFilter: ScanRegistrationFilter = ScanRegistrationFilter.ALL,
            searchQuery: String = ""
        ): List<ScanFeedEntry> {
            val trimmedQuery = searchQuery.trim()
            val normalizedQuery = normalizeDigitsToAscii(trimmedQuery).lowercase()
            val queryDigits = normalizedQuery.filter { it.isDigit() }

            return entries.filter { entry ->
                val matchesStatus = when (registrationFilter) {
                    ScanRegistrationFilter.ALL -> true
                    ScanRegistrationFilter.UNREGISTERED -> !entry.isRegistered
                    ScanRegistrationFilter.REGISTERED -> entry.isRegistered
                }
                if (!matchesStatus) return@filter false

                val matchesType = when (typeFilter) {
                    ScanTransactionTypeFilter.ALL -> true
                    ScanTransactionTypeFilter.TRANSFER -> entry is ScanFeedEntry.Transfer ||
                        (entry is ScanFeedEntry.SingleSms && entry.matchingTransfer != null)
                    ScanTransactionTypeFilter.EXPENSE -> entry is ScanFeedEntry.SingleSms &&
                        entry.item.parsedSms.transactionType != TransactionType.INCOME
                    ScanTransactionTypeFilter.INCOME -> entry is ScanFeedEntry.SingleSms &&
                        entry.item.parsedSms.transactionType == TransactionType.INCOME
                }
                if (!matchesType) return@filter false

                if (normalizedQuery.isEmpty()) return@filter true

                when (entry) {
                    is ScanFeedEntry.SingleSms -> {
                        val item = entry.item
                        val haystack = normalizeDigitsToAscii(
                            listOfNotNull(
                                item.parsedSms.bankName,
                                item.parsedSms.accountIdentifier,
                                item.sender,
                                item.rawText,
                                item.parsedSms.amount?.toString()
                            ).joinToString(" ")
                        ).lowercase()
                        haystack.contains(normalizedQuery) ||
                            (queryDigits.isNotEmpty() && (item.parsedSms.amount?.toString()?.contains(queryDigits) == true))
                    }
                    is ScanFeedEntry.Transfer -> {
                        val tr = entry.transfer
                        val haystack = normalizeDigitsToAscii(
                            listOfNotNull(
                                tr.sourceAccount?.name,
                                tr.destAccount?.name,
                                tr.withdrawalItem.parsedSms.bankName,
                                tr.depositItem.parsedSms.bankName,
                                tr.withdrawalItem.rawText,
                                tr.depositItem.rawText,
                                tr.transferAmount.toString()
                            ).joinToString(" ")
                        ).lowercase()
                        haystack.contains(normalizedQuery) ||
                            (queryDigits.isNotEmpty() && tr.transferAmount.toString().contains(queryDigits))
                    }
                }
            }
        }
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val accountRepository: AccountRepository,
        private val smsPatternRepository: SmsPatternRepository,
        private val accountSmsSenderRepository: com.example.data.repository.AccountSmsSenderRepository? = null,
        private val reconciliationRepository: com.example.data.repository.ReconciliationRepository? = null,
        private val preferences: com.example.util.Preferences? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScanSmsViewModel(
                transactionRepository,
                accountRepository,
                smsPatternRepository,
                accountSmsSenderRepository,
                reconciliationRepository,
                preferences
            ) as T
        }
    }
}
