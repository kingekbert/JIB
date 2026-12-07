package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.FinTrackDatabase
import com.example.data.local.dao.AssetDao
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionType
import com.example.domain.asset.AssetValuationEngine
import com.example.domain.validation.FinancialValidationException
import com.example.domain.validation.FinancialWriteLock
import com.example.util.SafeMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AssetRepository(
    private val assetDao: AssetDao,
    private val database: FinTrackDatabase? = null,
    private val onDataChanged: () -> Unit = {}
) {
    val allAssets: Flow<List<AssetEntity>> = assetDao.getAllAssets()
    val allAssetTransactions: Flow<List<AssetTransactionEntity>> = assetDao.getAllAssetTransactions()

    fun getAssetById(id: Long): Flow<AssetEntity?> = assetDao.getAssetById(id)

    fun getTransactionsForAsset(assetId: Long): Flow<List<AssetTransactionEntity>> =
        assetDao.getTransactionsForAsset(assetId)

    suspend fun getAllAssetsList(): List<AssetEntity> = withContext(Dispatchers.IO) {
        assetDao.getAllAssetsList()
    }

    suspend fun createAssetWithOptionalInitialLot(
        asset: AssetEntity,
        initialQuantity: Double? = null,
        initialUnitPrice: Long? = null,
        initialFeeAmount: Long = 0L,
        initialDate: Long = System.currentTimeMillis(),
        initialNote: String? = null,
        linkToBankAccountId: Long? = null
    ): Long = withContext(Dispatchers.IO) {
        validateAsset(asset)
        val hasInitialLot = initialQuantity != null && initialQuantity > 0.0
        if (hasInitialLot) {
            val qty = initialQuantity!!
            val price = initialUnitPrice ?: asset.currentUnitPrice
            validateLotInput(
                type = AssetTransactionType.BUY,
                quantity = qty,
                unitPrice = price,
                feeAmount = initialFeeAmount
            )
        }

        val createdAssetId = FinancialWriteLock.withWriteLock {
            runAtomically {
                val effectiveAsset = asset.copy(
                    name = asset.name.trim(),
                    symbol = asset.symbol?.trim()?.takeIf { it.isNotEmpty() },
                    storageLocation = asset.storageLocation?.trim()?.takeIf { it.isNotEmpty() },
                    referenceCode = asset.referenceCode?.trim()?.takeIf { it.isNotEmpty() },
                    note = asset.note?.trim()?.takeIf { it.isNotEmpty() },
                    currentUnitPrice = if (asset.currentUnitPrice > 0L) {
                        asset.currentUnitPrice
                    } else {
                        initialUnitPrice ?: 0L
                    }
                )
                val newAssetId = assetDao.insertAsset(effectiveAsset)
                if (hasInitialLot) {
                    val qty = initialQuantity!!
                    val price = initialUnitPrice ?: effectiveAsset.currentUnitPrice
                    val linkedBankTxId = if (linkToBankAccountId != null) {
                        createLinkedBankTransaction(
                            accountId = linkToBankAccountId,
                            assetName = effectiveAsset.name,
                            type = AssetTransactionType.BUY,
                            quantity = qty,
                            unitPrice = price,
                            feeAmount = initialFeeAmount,
                            date = initialDate,
                            note = initialNote
                        )
                    } else {
                        null
                    }
                    assetDao.insertAssetTransaction(
                        AssetTransactionEntity(
                            assetId = newAssetId,
                            type = AssetTransactionType.BUY,
                            quantity = qty,
                            unitPrice = price,
                            feeAmount = initialFeeAmount,
                            date = initialDate,
                            note = initialNote?.trim()?.takeIf { it.isNotEmpty() },
                            linkedBankTransactionId = linkedBankTxId
                        )
                    )
                }
                newAssetId
            }
        }
        onDataChanged()
        createdAssetId
    }

    suspend fun updateAsset(asset: AssetEntity) = withContext(Dispatchers.IO) {
        validateAsset(asset)
        FinancialWriteLock.withWriteLock {
            runAtomically {
                assetDao.updateAsset(
                    asset.copy(
                        name = asset.name.trim(),
                        symbol = asset.symbol?.trim()?.takeIf { it.isNotEmpty() },
                        storageLocation = asset.storageLocation?.trim()?.takeIf { it.isNotEmpty() },
                        referenceCode = asset.referenceCode?.trim()?.takeIf { it.isNotEmpty() },
                        note = asset.note?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
            }
        }
        onDataChanged()
    }

    suspend fun updateAssetPrice(
        assetId: Long,
        unitPrice: Long,
        source: String?,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        if (unitPrice < 0L) {
            throw FinancialValidationException("قیمت واحد دارایی نمی‌تواند منفی باشد")
        }
        FinancialWriteLock.withWriteLock {
            runAtomically {
                assetDao.updateAssetPrice(
                    assetId = assetId,
                    unitPrice = unitPrice,
                    updatedAt = updatedAt,
                    source = source?.trim()?.takeIf { it.isNotEmpty() }
                )
            }
        }
        onDataChanged()
    }

    suspend fun updateAssetPricesBatch(
        updates: Map<Long, Pair<Long, String>>,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        if (updates.isEmpty()) return@withContext
        FinancialWriteLock.withWriteLock {
            runAtomically {
                updates.forEach { (assetId, priceAndSource) ->
                    val (price, source) = priceAndSource
                    if (price >= 0L) {
                        assetDao.updateAssetPrice(
                            assetId = assetId,
                            unitPrice = price,
                            updatedAt = updatedAt,
                            source = source
                        )
                    }
                }
            }
        }
        onDataChanged()
    }

    suspend fun recordAssetTransaction(
        assetId: Long,
        type: AssetTransactionType,
        quantity: Double,
        unitPrice: Long,
        feeAmount: Long = 0L,
        date: Long = System.currentTimeMillis(),
        note: String? = null,
        linkToBankAccountId: Long? = null,
        updateCurrentPrice: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        validateLotInput(type, quantity, unitPrice, feeAmount)

        val insertedId = FinancialWriteLock.withWriteLock {
            runAtomically {
                val asset = assetDao.getAssetByIdOnce(assetId)
                    ?: throw FinancialValidationException("دارایی مورد نظر یافت نشد")

                if (type == AssetTransactionType.SELL) {
                    val existing = assetDao.getTransactionsForAssetAsc(assetId)
                    val valuation = AssetValuationEngine.calculateAssetValuation(asset, existing)
                    if (quantity > valuation.holdingQuantity + 1e-6) {
                        throw FinancialValidationException("مقدار فروش نمی‌تواند بیشتر از موجودی فعلی دارایی باشد")
                    }
                }

                val linkedBankTxId = if (linkToBankAccountId != null) {
                    createLinkedBankTransaction(
                        accountId = linkToBankAccountId,
                        assetName = asset.name,
                        type = type,
                        quantity = quantity,
                        unitPrice = unitPrice,
                        feeAmount = feeAmount,
                        date = date,
                        note = note
                    )
                } else {
                    null
                }

                val txId = assetDao.insertAssetTransaction(
                    AssetTransactionEntity(
                        assetId = assetId,
                        type = type,
                        quantity = quantity,
                        unitPrice = unitPrice,
                        feeAmount = feeAmount,
                        date = date,
                        note = note?.trim()?.takeIf { it.isNotEmpty() },
                        linkedBankTransactionId = linkedBankTxId
                    )
                )

                if (updateCurrentPrice || asset.currentUnitPrice <= 0L) {
                    assetDao.updateAssetPrice(
                        assetId = assetId,
                        unitPrice = unitPrice,
                        updatedAt = System.currentTimeMillis(),
                        source = "ثبت معامله"
                    )
                }
                txId
            }
        }
        onDataChanged()
        insertedId
    }

    suspend fun updateAssetTransaction(
        existingTx: AssetTransactionEntity,
        type: AssetTransactionType,
        quantity: Double,
        unitPrice: Long,
        feeAmount: Long = 0L,
        date: Long = existingTx.date,
        note: String? = null,
        syncLinkedBankTransaction: Boolean = true,
        updateCurrentPrice: Boolean = false
    ) = withContext(Dispatchers.IO) {
        validateLotInput(type, quantity, unitPrice, feeAmount)

        FinancialWriteLock.withWriteLock {
            runAtomically {
                val asset = assetDao.getAssetByIdOnce(existingTx.assetId)
                    ?: throw FinancialValidationException("دارایی مورد نظر یافت نشد")

                val updatedTx = existingTx.copy(
                    type = type,
                    quantity = quantity,
                    unitPrice = unitPrice,
                    feeAmount = feeAmount,
                    date = date,
                    note = note?.trim()?.takeIf { it.isNotEmpty() }
                )

                // Verify chronological holding never becomes negative after this edit
                val simulatedList = assetDao.getTransactionsForAssetAsc(existingTx.assetId)
                    .map { if (it.id == existingTx.id) updatedTx else it }
                    .sortedWith(compareBy<AssetTransactionEntity> { it.date }.thenBy { it.id })

                var runningQty = 0.0
                for (tx in simulatedList) {
                    when (tx.type) {
                        AssetTransactionType.BUY -> runningQty += tx.quantity
                        AssetTransactionType.SELL -> {
                            if (tx.quantity > runningQty + 1e-6) {
                                throw FinancialValidationException(
                                    "با این تغییر، مقدار فروش در تاریخ معامله از موجودی قابل فروش بیشتر می‌شود"
                                )
                            }
                            runningQty = maxOf(0.0, runningQty - tx.quantity)
                        }
                    }
                }

                assetDao.updateAssetTransaction(updatedTx)

                if (syncLinkedBankTransaction && existingTx.linkedBankTransactionId != null && database != null) {
                    val linked = database.transactionDao().getByIdSync(existingTx.linkedBankTransactionId)
                    if (linked != null) {
                        val grossAmount = AssetValuationEngine.safeDoubleToLong(quantity * unitPrice.toDouble())
                        val bankTxAmount = when (type) {
                            AssetTransactionType.BUY -> SafeMath.safeAdd(grossAmount, feeAmount)
                            AssetTransactionType.SELL -> maxOf(1L, SafeMath.safeSubtract(grossAmount, feeAmount))
                        }
                        val bankTxType = if (type == AssetTransactionType.BUY) {
                            TransactionType.EXPENSE
                        } else {
                            TransactionType.INCOME
                        }
                        val prefix = if (type == AssetTransactionType.BUY) {
                            "خرید دارایی: ${asset.name}"
                        } else {
                            "فروش دارایی: ${asset.name}"
                        }
                        val combinedNote = if (updatedTx.note.isNullOrBlank()) prefix else "$prefix - ${updatedTx.note}"
                        database.transactionDao().update(
                            linked.copy(
                                type = bankTxType,
                                amount = bankTxAmount,
                                date = date,
                                note = combinedNote
                            )
                        )
                    }
                }

                if (updateCurrentPrice) {
                    assetDao.updateAssetPrice(
                        assetId = existingTx.assetId,
                        unitPrice = unitPrice,
                        updatedAt = System.currentTimeMillis(),
                        source = "ویرایش معامله"
                    )
                }
            }
        }
        onDataChanged()
    }

    suspend fun deleteAssetTransaction(
        tx: AssetTransactionEntity,
        alsoDeleteLinkedBankTransaction: Boolean = false
    ) = withContext(Dispatchers.IO) {
        FinancialWriteLock.withWriteLock {
            runAtomically {
                assetDao.deleteAssetTransaction(tx)
                if (alsoDeleteLinkedBankTransaction && tx.linkedBankTransactionId != null && database != null) {
                    val linked = database.transactionDao().getByIdSync(tx.linkedBankTransactionId)
                    if (linked != null) {
                        database.transactionDao().delete(linked)
                    }
                }
            }
        }
        onDataChanged()
    }

    suspend fun deleteAsset(asset: AssetEntity) = withContext(Dispatchers.IO) {
        FinancialWriteLock.withWriteLock {
            runAtomically {
                assetDao.deleteAsset(asset)
            }
        }
        onDataChanged()
    }

    private suspend fun createLinkedBankTransaction(
        accountId: Long,
        assetName: String,
        type: AssetTransactionType,
        quantity: Double,
        unitPrice: Long,
        feeAmount: Long,
        date: Long,
        note: String?
    ): Long {
        val db = database
            ?: throw FinancialValidationException("اتصال به حساب بانکی در دسترس نیست")
        val account = db.accountDao().getAccountById(accountId)
            ?: throw FinancialValidationException("حساب بانکی انتخاب‌شده یافت نشد")

        val grossAmount = AssetValuationEngine.safeDoubleToLong(quantity * unitPrice.toDouble())
        val bankTxAmount = when (type) {
            AssetTransactionType.BUY -> SafeMath.safeAdd(grossAmount, feeAmount)
            AssetTransactionType.SELL -> maxOf(1L, SafeMath.safeSubtract(grossAmount, feeAmount))
        }
        if (bankTxAmount <= 0L) {
            throw FinancialValidationException("مبلغ کل تراکنش بانکی باید بزرگ‌تر از صفر باشد")
        }

        val bankTxType = if (type == AssetTransactionType.BUY) {
            TransactionType.EXPENSE
        } else {
            TransactionType.INCOME
        }
        val categoryId = findOrCreateInvestmentCategory(db, bankTxType)
        val prefix = if (type == AssetTransactionType.BUY) "خرید دارایی: $assetName" else "فروش دارایی: $assetName"
        val combinedNote = if (note.isNullOrBlank()) prefix else "$prefix - ${note.trim()}"

        return db.transactionDao().insert(
            TransactionEntity(
                type = bankTxType,
                amount = bankTxAmount,
                accountId = account.id,
                categoryId = categoryId,
                date = date,
                note = combinedNote
            )
        )
    }

    private suspend fun findOrCreateInvestmentCategory(
        db: FinTrackDatabase,
        txType: TransactionType
    ): Long? {
        val categories = db.categoryDao().getAll().first()
        val desiredType = if (txType == TransactionType.EXPENSE) CategoryType.EXPENSE else CategoryType.INCOME
        val match = categories.firstOrNull { cat ->
            (cat.type == desiredType || cat.type == CategoryType.BOTH) &&
                (cat.name.contains("سرمایه‌گذاری") || cat.name.contains("دارایی"))
        }
        if (match != null) return match.id

        return db.categoryDao().insert(
            CategoryEntity(
                name = "سرمایه‌گذاری و دارایی",
                type = CategoryType.BOTH,
                color = 0xFF0D9488.toInt(),
                icon = "TrendingUp",
                isDefault = false
            )
        )
    }

    private fun validateAsset(asset: AssetEntity) {
        if (asset.name.isBlank()) {
            throw FinancialValidationException("نام دارایی نمی‌تواند خالی باشد")
        }
        if (asset.currentUnitPrice < 0L) {
            throw FinancialValidationException("قیمت فعلی دارایی نمی‌تواند منفی باشد")
        }
        if (asset.purity != null && (asset.purity < 1 || asset.purity > 1000)) {
            throw FinancialValidationException("عیار باید عددی بین ۱ تا ۱۰۰۰ باشد")
        }
    }

    private fun validateLotInput(
        type: AssetTransactionType,
        quantity: Double,
        unitPrice: Long,
        feeAmount: Long
    ) {
        if (!quantity.isFinite() || quantity <= 0.0) {
            throw FinancialValidationException("مقدار معامله باید بزرگ‌تر از صفر باشد")
        }
        if (unitPrice <= 0L) {
            throw FinancialValidationException("قیمت واحد معامله باید بزرگ‌تر از صفر باشد")
        }
        if (feeAmount < 0L) {
            throw FinancialValidationException("کارمزد/اجرت نمی‌تواند منفی باشد")
        }
        val gross = quantity * unitPrice.toDouble()
        if (!gross.isFinite() || gross > Long.MAX_VALUE.toDouble() / 2.0) {
            throw FinancialValidationException("مبلغ کل معامله بیش از حد مجاز است")
        }
    }

    private suspend fun <T> runAtomically(block: suspend () -> T): T {
        val db = database
        return if (db != null) {
            db.withTransaction { block() }
        } else {
            block()
        }
    }
}
