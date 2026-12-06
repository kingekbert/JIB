package com.example.domain.asset

import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.AssetTransactionType
import com.example.data.local.entity.AssetUnit
import com.example.data.remote.LiveMarketPriceService
import com.example.data.remote.MarketCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetPortfolioAndPriceTest {

    @Test
    fun `weighted average cost realized and unrealized pnl with partial sell and fees`() {
        val goldAsset = AssetEntity(
            id = 1L,
            name = "طلای ۱۸ عیار",
            category = AssetCategory.GOLD,
            symbol = MarketCatalog.SYMBOL_GOLD_18K,
            unit = AssetUnit.GRAM,
            purity = 750,
            currentUnitPrice = 70_000_000L
        )
        val lots = listOf(
            // Buy 2g @ 50M + 1M fee => cost 101M
            AssetTransactionEntity(
                id = 1L,
                assetId = 1L,
                type = AssetTransactionType.BUY,
                quantity = 2.0,
                unitPrice = 50_000_000L,
                feeAmount = 1_000_000L,
                date = 1000L
            ),
            // Buy 2g @ 60M + 1M fee => cost 121M => total 4g, cost 222M, avg = 55.5M/g
            AssetTransactionEntity(
                id = 2L,
                assetId = 1L,
                type = AssetTransactionType.BUY,
                quantity = 2.0,
                unitPrice = 60_000_000L,
                feeAmount = 1_000_000L,
                date = 2000L
            ),
            // Sell 1g @ 65M - 0.5M fee => net proceeds 64.5M; cost basis removed = 55.5M => realized +9M
            // Remaining: 3g, cost basis = 166.5M, market value @ 70M = 210M => unrealized = +43.5M
            AssetTransactionEntity(
                id = 3L,
                assetId = 1L,
                type = AssetTransactionType.SELL,
                quantity = 1.0,
                unitPrice = 65_000_000L,
                feeAmount = 500_000L,
                date = 3000L
            )
        )

        val valuation = AssetValuationEngine.calculateAssetValuation(
            asset = goldAsset,
            transactions = lots,
            usdPriceRial = 1_000_000L
        )

        assertEquals(3.0, valuation.holdingQuantity, 1e-6)
        assertEquals(55_500_000L, valuation.averageBuyPrice)
        assertEquals(166_500_000L, valuation.totalInvestedCost)
        assertEquals(210_000_000L, valuation.currentMarketValue)
        assertEquals(43_500_000L, valuation.unrealizedPnl)
        assertEquals(9_000_000L, valuation.realizedPnl)
        assertEquals(52_500_000L, valuation.totalPnl)
        assertEquals(210.0, valuation.currentValueUsd!!, 1e-3)
    }

    @Test
    fun `stock break even includes estimated sell fee and portfolio allocation sums to 100 percent`() {
        val stock = AssetEntity(
            id = 2L,
            name = "سهام فملی",
            category = AssetCategory.STOCK,
            symbol = "فملی",
            unit = AssetUnit.SHARE,
            currentUnitPrice = 10_000L
        )
        val stockLot = AssetTransactionEntity(
            id = 10L,
            assetId = 2L,
            type = AssetTransactionType.BUY,
            quantity = 1_000.0,
            unitPrice = 10_000L,
            feeAmount = 0L,
            date = 1000L
        )

        val summary = AssetValuationEngine.calculatePortfolioSummary(
            assets = listOf(stock),
            allTransactions = listOf(stockLot),
            bankLiquidityTotal = 30_000_000L,
            usdPriceRial = 1_000_000L
        )

        val stockVal = summary.valuations.first()
        assertTrue(stockVal.breakEvenSellPrice > stockVal.averageBuyPrice)
        assertEquals(10_000_000L, summary.totalAssetsValue)
        assertEquals(40_000_000L, summary.netWorth)
        assertEquals(2, summary.allocationSlices.size)
        assertEquals(75.0f, summary.allocationSlices[0].percentage, 0.1f)
        assertEquals(25.0f, summary.allocationSlices[1].percentage, 0.1f)
    }

    @Test
    fun `full sell zeros out holding cleanly without negative residual`() {
        val usdAsset = AssetEntity(
            id = 3L,
            name = "دلار",
            category = AssetCategory.CURRENCY,
            symbol = MarketCatalog.SYMBOL_USD,
            unit = AssetUnit.CURRENCY_UNIT,
            currentUnitPrice = 900_000L
        )
        val lots = listOf(
            AssetTransactionEntity(1L, 3L, AssetTransactionType.BUY, 100.0, 800_000L, 0L, 1000L),
            AssetTransactionEntity(2L, 3L, AssetTransactionType.SELL, 100.0, 850_000L, 0L, 2000L)
        )
        val valResult = AssetValuationEngine.calculateAssetValuation(usdAsset, lots)
        assertEquals(0.0, valResult.holdingQuantity, 1e-9)
        assertEquals(0L, valResult.currentMarketValue)
        assertEquals(0L, valResult.unrealizedPnl)
        assertNull(valResult.unrealizedPnlPercent)
        assertEquals(5_000_000L, valResult.realizedPnl)
    }

    @Test
    fun `live market parsers handle TGJU Nobitex TSETMC and purity scaling`() = runBlocking {
        val tgjuJson = """
            {
              "current": {
                "geram18": { "p": "65,000,000" },
                "mesghal": { "p": "281,500,000" },
                "sekee": { "p": "740,000,000" },
                "price_dollar_rl": { "p": "۹۲۰,۰۰۰" }
              }
            }
        """.trimIndent()
        val nobitexJson = """
            {
              "status": "ok",
              "stats": {
                "usdt-rls": { "latest": "915000" },
                "btc-rls": { "latest": "85000000000" }
              }
            }
        """.trimIndent()
        val tsetmcSearchJson = """
            {
              "instrumentSearch": [
                { "lVal18AFC": "فملي", "insCode": "35425587644337450" }
              ]
            }
        """.trimIndent()
        val tsetmcClosingJson = """
            {
              "closingPriceInfo": {
                "pDrCotVal": 7250.0,
                "pClosing": 7190.0
              }
            }
        """.trimIndent()

        val tgjuParsed = LiveMarketPriceService.parseTgjuAjaxJson(tgjuJson)
        assertEquals(65_000_000L, tgjuParsed[MarketCatalog.SYMBOL_GOLD_18K]?.unitPriceRial)
        assertEquals(65_000_000L, tgjuParsed[MarketCatalog.SYMBOL_GOLD_MELTED_GRAM]?.unitPriceRial)
        assertEquals(920_000L, tgjuParsed[MarketCatalog.SYMBOL_USD]?.unitPriceRial)

        val nobitexParsed = LiveMarketPriceService.parseNobitexStatsJson(nobitexJson)
        assertEquals(915_000L, nobitexParsed[MarketCatalog.SYMBOL_USDT]?.unitPriceRial)
        assertEquals(85_000_000_000L, nobitexParsed[MarketCatalog.SYMBOL_BTC]?.unitPriceRial)

        val insCode = LiveMarketPriceService.parseTsetmcSearchJson(tsetmcSearchJson, "فملی")
        assertEquals("35425587644337450", insCode)
        assertEquals(7250L, LiveMarketPriceService.parseTsetmcClosingPriceJson(tsetmcClosingJson))

        // Full service orchestration with stubbed HTTP client (no live network required)
        val service = LiveMarketPriceService { url ->
            when {
                url.contains("tgju.org") -> tgjuJson
                url.contains("nobitex.ir") -> nobitexJson
                url.contains("GetInstrumentSearch") -> tsetmcSearchJson
                url.contains("GetClosingPriceInfo") -> tsetmcClosingJson
                else -> null
            }
        }

        val assets = listOf(
            AssetEntity(1L, "طلای آب‌شده ۷۰۵", AssetCategory.GOLD, MarketCatalog.SYMBOL_GOLD_MELTED_GRAM, AssetUnit.GRAM, purity = 705),
            AssetEntity(2L, "بیت‌کوین", AssetCategory.CRYPTO, MarketCatalog.SYMBOL_BTC, AssetUnit.CRYPTO_UNIT),
            AssetEntity(3L, "فملی", AssetCategory.STOCK, "فملی", AssetUnit.SHARE),
            AssetEntity(4L, "خودرو", AssetCategory.CUSTOM, null, AssetUnit.PIECE)
        )

        val refresh = service.refreshPrices(assets)
        assertEquals(3, refresh.updatedCount)
        assertEquals(1, refresh.skippedCount)
        assertEquals(0, refresh.failedCount)
        assertEquals(920_000L, refresh.usdPriceRial)

        // 705 purity gold scaled cleanly from 750 base price: 65_000_000 * 705 / 750 = 61_100_000
        val gold705Quote = refresh.updatedPricesByAssetId[1L]
        assertNotNull(gold705Quote)
        assertEquals(61_100_000L, gold705Quote!!.unitPriceRial)
        assertEquals(85_000_000_000L, refresh.updatedPricesByAssetId[2L]?.unitPriceRial)
        assertEquals(7250L, refresh.updatedPricesByAssetId[3L]?.unitPriceRial)
    }
}
