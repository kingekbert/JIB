package com.example.domain.asset

import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.util.SafeMath
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

data class AssetValuation(
    val asset: AssetEntity,
    val holdingQuantity: Double,
    val averageBuyPrice: Long,
    val breakEvenSellPrice: Long,
    val totalInvestedCost: Long,
    val currentMarketValue: Long,
    val unrealizedPnl: Long,
    val unrealizedPnlPercent: Double?,
    val realizedPnl: Long,
    val totalPnl: Long,
    val currentValueUsd: Double?,
    val transactionCount: Int
)

data class PortfolioAllocationSlice(
    val key: String,
    val label: String,
    val amountRial: Long,
    val percentage: Float,
    val category: AssetCategory? // null represents Bank Liquidity
)

data class PortfolioSummary(
    val valuations: List<AssetValuation>,
    val totalAssetsValue: Long,
    val totalInvestedCost: Long,
    val totalUnrealizedPnl: Long,
    val totalRealizedPnl: Long,
    val totalPnl: Long,
    val totalUnrealizedPnlPercent: Double?,
    val bankLiquidityTotal: Long,
    val netWorth: Long,
    val totalAssetsValueUsd: Double?,
    val netWorthUsd: Double?,
    val allocationSlices: List<PortfolioAllocationSlice>,
    val activeAssetsCount: Int
)

object AssetValuationEngine {
    const val QUANTITY_EPSILON = 1e-9

    fun estimatedSellFeeRate(category: AssetCategory): Double = when (category) {
        AssetCategory.STOCK -> 0.0088 // Approximate Iran TSE stock sell commission + tax (~0.88%)
        AssetCategory.CRYPTO -> 0.0025 // Approximate crypto maker/taker fee (~0.25%)
        else -> 0.0
    }

    fun safeDoubleToLong(value: Double): Long {
        if (!value.isFinite()) return 0L
        val maxVal = Long.MAX_VALUE.toDouble()
        val minVal = Long.MIN_VALUE.toDouble()
        return when {
            value >= maxVal -> Long.MAX_VALUE
            value <= minVal -> Long.MIN_VALUE
            else -> value.roundToLong()
        }
    }

    fun calculateAssetValuation(
        asset: AssetEntity,
        transactions: List<AssetTransactionEntity>,
        usdPriceRial: Long = 0L
    ): AssetValuation {
        val sorted = transactions
            .filter { it.assetId == asset.id }
            .sortedWith(compareBy<AssetTransactionEntity> { it.date }.thenBy { it.id })

        var holdingQty = 0.0
        var costBasis = 0.0
        var realizedPnl = 0.0

        for (tx in sorted) {
            if (!tx.quantity.isFinite() || tx.quantity <= 0.0) continue
            val unitPrice = max(0L, tx.unitPrice).toDouble()
            val fee = max(0L, tx.feeAmount).toDouble()

            when (tx.type) {
                AssetTransactionType.BUY -> {
                    val lotCost = tx.quantity * unitPrice + fee
                    holdingQty += tx.quantity
                    costBasis += lotCost
                }
                AssetTransactionType.SELL -> {
                    if (holdingQty > QUANTITY_EPSILON) {
                        val effectiveSellQty = min(tx.quantity, holdingQty)
                        val avgCost = costBasis / holdingQty
                        val removedCost = avgCost * effectiveSellQty
                        val netProceeds = effectiveSellQty * unitPrice - fee
                        realizedPnl += (netProceeds - removedCost)

                        holdingQty = max(0.0, holdingQty - effectiveSellQty)
                        costBasis = if (holdingQty <= QUANTITY_EPSILON) {
                            holdingQty = 0.0
                            0.0
                        } else {
                            max(0.0, costBasis - removedCost)
                        }
                    }
                }
            }
        }

        val hasHolding = holdingQty > QUANTITY_EPSILON
        val avgBuyDouble = if (hasHolding) costBasis / holdingQty else 0.0
        val avgBuyPrice = if (hasHolding) safeDoubleToLong(avgBuyDouble) else 0L

        val sellFeeRate = estimatedSellFeeRate(asset.category)
        val breakEvenSellPrice = if (hasHolding && avgBuyDouble > 0.0) {
            safeDoubleToLong(avgBuyDouble / (1.0 - sellFeeRate))
        } else {
            0L
        }

        val totalInvestedCost = if (hasHolding) safeDoubleToLong(costBasis) else 0L
        val safeUnitPrice = max(0L, asset.currentUnitPrice)
        val currentMarketValue = if (hasHolding && safeUnitPrice > 0L) {
            safeDoubleToLong(holdingQty * safeUnitPrice.toDouble())
        } else {
            0L
        }

        val unrealizedPnl = if (hasHolding) {
            SafeMath.safeSubtract(currentMarketValue, totalInvestedCost)
        } else {
            0L
        }

        val unrealizedPnlPercent = if (hasHolding && totalInvestedCost > 0L) {
            (unrealizedPnl.toDouble() / totalInvestedCost.toDouble()) * 100.0
        } else {
            null
        }

        val realizedPnlLong = safeDoubleToLong(realizedPnl)
        val totalPnl = SafeMath.safeAdd(unrealizedPnl, realizedPnlLong)
        val currentValueUsd = if (usdPriceRial > 0L && currentMarketValue > 0L) {
            currentMarketValue.toDouble() / usdPriceRial.toDouble()
        } else {
            null
        }

        return AssetValuation(
            asset = asset,
            holdingQuantity = if (hasHolding) holdingQty else 0.0,
            averageBuyPrice = avgBuyPrice,
            breakEvenSellPrice = breakEvenSellPrice,
            totalInvestedCost = totalInvestedCost,
            currentMarketValue = currentMarketValue,
            unrealizedPnl = unrealizedPnl,
            unrealizedPnlPercent = unrealizedPnlPercent,
            realizedPnl = realizedPnlLong,
            totalPnl = totalPnl,
            currentValueUsd = currentValueUsd,
            transactionCount = sorted.size
        )
    }

    fun calculatePortfolioSummary(
        assets: List<AssetEntity>,
        allTransactions: List<AssetTransactionEntity>,
        bankLiquidityTotal: Long,
        usdPriceRial: Long = 0L
    ): PortfolioSummary {
        val groupedTx = allTransactions.groupBy { it.assetId }
        val valuations = assets
            .map { asset ->
                calculateAssetValuation(
                    asset = asset,
                    transactions = groupedTx[asset.id].orEmpty(),
                    usdPriceRial = usdPriceRial
                )
            }
            .sortedWith(
                compareByDescending<AssetValuation> { it.currentMarketValue }
                    .thenByDescending { it.holdingQuantity > QUANTITY_EPSILON }
                    .thenByDescending { it.asset.createdAt }
            )

        var totalAssetsValue = 0L
        var totalInvestedCost = 0L
        var totalUnrealizedPnl = 0L
        var totalRealizedPnl = 0L
        var activeCount = 0

        val categoryTotals = linkedMapOf<AssetCategory, Long>()

        for (v in valuations) {
            totalAssetsValue = SafeMath.safeAdd(totalAssetsValue, v.currentMarketValue)
            totalInvestedCost = SafeMath.safeAdd(totalInvestedCost, v.totalInvestedCost)
            totalUnrealizedPnl = SafeMath.safeAdd(totalUnrealizedPnl, v.unrealizedPnl)
            totalRealizedPnl = SafeMath.safeAdd(totalRealizedPnl, v.realizedPnl)
            if (v.holdingQuantity > QUANTITY_EPSILON) {
                activeCount++
            }
            if (v.currentMarketValue > 0L) {
                val prev = categoryTotals[v.asset.category] ?: 0L
                categoryTotals[v.asset.category] = SafeMath.safeAdd(prev, v.currentMarketValue)
            }
        }

        val totalPnl = SafeMath.safeAdd(totalUnrealizedPnl, totalRealizedPnl)
        val totalUnrealizedPnlPercent = if (totalInvestedCost > 0L) {
            (totalUnrealizedPnl.toDouble() / totalInvestedCost.toDouble()) * 100.0
        } else {
            null
        }

        val netWorth = SafeMath.safeAdd(bankLiquidityTotal, totalAssetsValue)
        val positiveBank = max(0L, bankLiquidityTotal)
        val allocationDenominator = SafeMath.safeAdd(positiveBank, totalAssetsValue)

        val rawSlices = mutableListOf<PortfolioAllocationSlice>()
        if (positiveBank > 0L && allocationDenominator > 0L) {
            rawSlices.add(
                PortfolioAllocationSlice(
                    key = "BANK_LIQUIDITY",
                    label = "نقدینگی بانکی",
                    amountRial = positiveBank,
                    percentage = ((positiveBank.toDouble() / allocationDenominator.toDouble()) * 100.0).toFloat(),
                    category = null
                )
            )
        }
        for ((category, amount) in categoryTotals) {
            if (amount > 0L && allocationDenominator > 0L) {
                rawSlices.add(
                    PortfolioAllocationSlice(
                        key = category.name,
                        label = category.persianLabel,
                        amountRial = amount,
                        percentage = ((amount.toDouble() / allocationDenominator.toDouble()) * 100.0).toFloat(),
                        category = category
                    )
                )
            }
        }

        val sortedSlices = rawSlices.sortedByDescending { it.amountRial }
        val totalAssetsValueUsd = if (usdPriceRial > 0L && totalAssetsValue > 0L) {
            totalAssetsValue.toDouble() / usdPriceRial.toDouble()
        } else {
            null
        }
        val netWorthUsd = if (usdPriceRial > 0L && netWorth > 0L) {
            netWorth.toDouble() / usdPriceRial.toDouble()
        } else {
            null
        }

        return PortfolioSummary(
            valuations = valuations,
            totalAssetsValue = totalAssetsValue,
            totalInvestedCost = totalInvestedCost,
            totalUnrealizedPnl = totalUnrealizedPnl,
            totalRealizedPnl = totalRealizedPnl,
            totalPnl = totalPnl,
            totalUnrealizedPnlPercent = totalUnrealizedPnlPercent,
            bankLiquidityTotal = bankLiquidityTotal,
            netWorth = netWorth,
            totalAssetsValueUsd = totalAssetsValueUsd,
            netWorthUsd = netWorthUsd,
            allocationSlices = sortedSlices,
            activeAssetsCount = activeCount
        )
    }
}
