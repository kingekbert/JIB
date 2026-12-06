package com.example.data.remote

import android.util.Log
import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetUnit
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToLong

data class LivePriceQuote(
    val unitPriceRial: Long,
    val sourceLabel: String
)

data class MarketRefreshResult(
    val updatedPricesByAssetId: Map<Long, LivePriceQuote>,
    val updatedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val usdPriceRial: Long?,
    val summaryMessage: String
)

/**
 * Privacy-preserving, user-triggered live market price fetcher.
 * Never uploads any user financial data; only performs read-only GET requests
 * to public market endpoints (TGJU, Nobitex, TSETMC).
 */
class LiveMarketPriceService(
    private val httpGet: (String) -> String? = ::defaultHttpGet
) {
    companion object {
        private const val TAG = "LiveMarketPriceService"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000

        private const val NOBITEX_STATS_URL = "https://api.nobitex.ir/market/stats"
        private const val TGJU_PRIMARY_URL = "https://call1.tgju.org/ajax.json"
        private const val TGJU_FALLBACK_URL = "https://call2.tgju.org/ajax.json"
        private const val TSETMC_SEARCH_BASE = "https://cdn.tsetmc.com/api/Instrument/GetInstrumentSearch/"
        private const val TSETMC_CLOSING_BASE = "https://cdn.tsetmc.com/api/ClosingPrice/GetClosingPriceInfo/"

        // Standard Iranian market ratio: 1 Mithqal (17K/705) = 4.331802 grams of 18K (750) gold
        private const val MITHQAL_TO_18K_GRAM_DIVISOR = 4.331802

        private fun defaultHttpGet(urlString: String): String? {
            var connection: HttpURLConnection? = null
            return try {
                val url = URL(urlString)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile) JeebBan/1.0")
                }
                val code = connection.responseCode
                if (code in 200..299) {
                    BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                        reader.readText()
                    }
                } else {
                    Log.w(TAG, "HTTP $code from $urlString")
                    null
                }
            } catch (e: Exception) {
                Log.w(TAG, "Network fetch failed for $urlString: ${e.message}")
                null
            } finally {
                connection?.disconnect()
            }
        }

        internal fun normalizePersianSymbol(raw: String): String {
            return raw.trim()
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('\u200C', ' ')
                .replace(Regex("\\s+"), "")
        }

        internal fun parseRialNumber(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            val ascii = buildString {
                for (ch in raw) {
                    when (ch) {
                        in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                        in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                        in '0'..'9', '.' -> append(ch)
                    }
                }
            }
            if (ascii.isBlank()) return null
            val parsed = ascii.toDoubleOrNull() ?: return null
            if (!parsed.isFinite() || parsed <= 0.0) return null
            return parsed.roundToLong()
        }

        internal fun parseNobitexStatsJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val stats = root.getAsJsonObject("stats") ?: return result

            val mapping = mapOf(
                "usdt-rls" to MarketCatalog.SYMBOL_USDT,
                "btc-rls" to MarketCatalog.SYMBOL_BTC,
                "eth-rls" to MarketCatalog.SYMBOL_ETH,
                "sol-rls" to MarketCatalog.SYMBOL_SOL,
                "ton-rls" to MarketCatalog.SYMBOL_TON,
                "trx-rls" to MarketCatalog.SYMBOL_TRX
            )
            for ((pairKey, symbol) in mapping) {
                val entry = stats.getAsJsonObject(pairKey) ?: continue
                val price = parseRialNumber(entry.get("latest")?.asString)
                    ?: parseRialNumber(entry.get("dayClose")?.asString)
                if (price != null && price > 0L) {
                    result[symbol] = LivePriceQuote(price, "نوبیتکس")
                }
            }
            return result
        }

        internal fun parseTgjuAjaxJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val current = root.getAsJsonObject("current") ?: return result

            val mapping = mapOf(
                "geram18" to MarketCatalog.SYMBOL_GOLD_18K,
                "mesghal" to MarketCatalog.SYMBOL_GOLD_MELTED_MITHQAL,
                "sekee" to MarketCatalog.SYMBOL_COIN_EMAMI,
                "sekeb" to MarketCatalog.SYMBOL_COIN_BAHAR,
                "nim" to MarketCatalog.SYMBOL_COIN_HALF,
                "rob" to MarketCatalog.SYMBOL_COIN_QUARTER,
                "gerami" to MarketCatalog.SYMBOL_COIN_GRAM,
                "silver_999" to MarketCatalog.SYMBOL_SILVER_999,
                "price_dollar_rl" to MarketCatalog.SYMBOL_USD,
                "price_eur" to MarketCatalog.SYMBOL_EUR,
                "price_aed" to MarketCatalog.SYMBOL_AED,
                "price_gbp" to MarketCatalog.SYMBOL_GBP,
                "price_try" to MarketCatalog.SYMBOL_TRY
            )
            for ((tgjuKey, symbol) in mapping) {
                val entry = current.getAsJsonObject(tgjuKey) ?: continue
                val price = parseRialNumber(entry.get("p")?.asString)
                if (price != null && price > 0L) {
                    result[symbol] = LivePriceQuote(price, "TGJU")
                }
            }

            // Derive melted gold 750 per gram from geram18 or mesghal
            val gold18k = result[MarketCatalog.SYMBOL_GOLD_18K]
            val mithqal = result[MarketCatalog.SYMBOL_GOLD_MELTED_MITHQAL]
            if (gold18k != null) {
                result[MarketCatalog.SYMBOL_GOLD_MELTED_GRAM] = gold18k
            } else if (mithqal != null) {
                val derivedGram = (mithqal.unitPriceRial.toDouble() / MITHQAL_TO_18K_GRAM_DIVISOR).roundToLong()
                if (derivedGram > 0L) {
                    result[MarketCatalog.SYMBOL_GOLD_MELTED_GRAM] = LivePriceQuote(derivedGram, "TGJU")
                    result[MarketCatalog.SYMBOL_GOLD_18K] = LivePriceQuote(derivedGram, "TGJU")
                }
            }
            return result
        }

        internal fun parseTsetmcSearchJson(json: String, targetSymbol: String): String? {
            val normalizedTarget = normalizePersianSymbol(targetSymbol)
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
            val list = root.getAsJsonArray("instrumentSearch") ?: return null

            var fallbackInsCode: String? = null
            for (elem in list) {
                val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val lVal = obj.get("lVal18AFC")?.takeIf { !it.isJsonNull }?.asString ?: continue
                val insCode = obj.get("insCode")?.takeIf { !it.isJsonNull }?.asString?.trim() ?: continue
                if (insCode.isEmpty()) continue
                val normalized = normalizePersianSymbol(lVal)
                if (normalized == normalizedTarget) {
                    return insCode
                }
                if (fallbackInsCode == null && normalized.startsWith(normalizedTarget)) {
                    fallbackInsCode = insCode
                }
            }
            return fallbackInsCode
        }

        internal fun parseTsetmcClosingPriceJson(json: String): Long? {
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
            val info = root.getAsJsonObject("closingPriceInfo") ?: return null
            val lastTrade = info.get("pDrCotVal")?.takeIf { !it.isJsonNull }?.asDouble
            val closing = info.get("pClosing")?.takeIf { !it.isJsonNull }?.asDouble
            val chosen = when {
                lastTrade != null && lastTrade.isFinite() && lastTrade > 0.0 -> lastTrade
                closing != null && closing.isFinite() && closing > 0.0 -> closing
                else -> return null
            }
            return chosen.roundToLong()
        }
    }

    suspend fun refreshPrices(assets: List<AssetEntity>): MarketRefreshResult = withContext(Dispatchers.IO) {
        val needsTgju = assets.any {
            it.category in setOf(AssetCategory.GOLD, AssetCategory.SILVER, AssetCategory.CURRENCY)
        } || assets.isNotEmpty() // Always try to refresh USD reference rate when portfolio has assets
        val needsNobitex = assets.any { it.category == AssetCategory.CRYPTO } || assets.isNotEmpty()
        val stockAssets = assets.filter {
            it.category == AssetCategory.STOCK && !it.symbol.isNullOrBlank()
        }

        val tgjuQuotes = mutableMapOf<String, LivePriceQuote>()
        val nobitexQuotes = mutableMapOf<String, LivePriceQuote>()
        val stockQuotesByAssetId = mutableMapOf<Long, LivePriceQuote>()

        coroutineScope {
            val tgjuDeferred = if (needsTgju) {
                async {
                    val primary = httpGet(TGJU_PRIMARY_URL)
                    val parsedPrimary = primary?.let { parseTgjuAjaxJson(it) }.orEmpty()
                    if (parsedPrimary.isNotEmpty()) {
                        parsedPrimary
                    } else {
                        val fallback = httpGet(TGJU_FALLBACK_URL)
                        fallback?.let { parseTgjuAjaxJson(it) }.orEmpty()
                    }
                }
            } else {
                null
            }

            val nobitexDeferred = if (needsNobitex) {
                async {
                    val raw = httpGet(NOBITEX_STATS_URL)
                    raw?.let { parseNobitexStatsJson(it) }.orEmpty()
                }
            } else {
                null
            }

            val stockDeferreds = stockAssets.map { stockAsset ->
                async {
                    val symbol = stockAsset.symbol?.trim().orEmpty()
                    val quote = fetchTseStockQuote(symbol)
                    stockAsset.id to quote
                }
            }

            tgjuDeferred?.await()?.let { tgjuQuotes.putAll(it) }
            nobitexDeferred?.await()?.let { nobitexQuotes.putAll(it) }
            stockDeferreds.awaitAll().forEach { (id, quote) ->
                if (quote != null) {
                    stockQuotesByAssetId[id] = quote
                }
            }
        }

        val combinedQuotes = LinkedHashMap<String, LivePriceQuote>().apply {
            putAll(tgjuQuotes)
            putAll(nobitexQuotes)
        }
        val usdPriceRial = tgjuQuotes[MarketCatalog.SYMBOL_USD]?.unitPriceRial
            ?: nobitexQuotes[MarketCatalog.SYMBOL_USDT]?.unitPriceRial

        val updates = linkedMapOf<Long, LivePriceQuote>()
        var skippedCount = 0
        var failedCount = 0

        for (asset in assets) {
            if (asset.category == AssetCategory.CUSTOM || asset.symbol.isNullOrBlank()) {
                skippedCount++
                continue
            }
            if (asset.category == AssetCategory.STOCK) {
                val stockQuote = stockQuotesByAssetId[asset.id]
                if (stockQuote != null) {
                    updates[asset.id] = stockQuote
                } else {
                    failedCount++
                }
                continue
            }

            val symbolKey = asset.symbol.trim().uppercase()
            val rawQuote = combinedQuotes[symbolKey]
            if (rawQuote != null) {
                val adjustedPrice = adjustForPurityIfNeeded(asset, symbolKey, rawQuote.unitPriceRial)
                updates[asset.id] = rawQuote.copy(unitPriceRial = adjustedPrice)
            } else {
                failedCount++
            }
        }

        val summary = when {
            assets.isEmpty() -> "دارایی ثبت‌شده‌ای برای بروزرسانی قیمت وجود ندارد."
            updates.isNotEmpty() && failedCount == 0 ->
                "قیمت ${updates.size} دارایی با موفقیت بروزرسانی شد."
            updates.isNotEmpty() && failedCount > 0 ->
                "قیمت ${updates.size} دارایی بروزرسانی شد؛ دریافت قیمت $failedCount مورد ممکن نشد."
            failedCount > 0 ->
                "اتصال به منابع قیمت بازار برقرار نشد. می‌توانید قیمت را به صورت دستی ویرایش کنید."
            else ->
                "دارایی‌های ثبت‌شده دارای قیمت دستی هستند."
        }

        MarketRefreshResult(
            updatedPricesByAssetId = updates,
            updatedCount = updates.size,
            skippedCount = skippedCount,
            failedCount = failedCount,
            usdPriceRial = usdPriceRial,
            summaryMessage = summary
        )
    }

    private fun adjustForPurityIfNeeded(
        asset: AssetEntity,
        symbolKey: String,
        basePriceRial: Long
    ): Long {
        if (asset.category == AssetCategory.GOLD &&
            asset.unit == AssetUnit.GRAM &&
            asset.purity != null &&
            asset.purity in 1..1000 &&
            asset.purity != 750 &&
            (symbolKey == MarketCatalog.SYMBOL_GOLD_18K || symbolKey == MarketCatalog.SYMBOL_GOLD_MELTED_GRAM)
        ) {
            return (basePriceRial.toDouble() * (asset.purity.toDouble() / 750.0)).roundToLong().coerceAtLeast(1L)
        }
        return basePriceRial
    }

    private fun fetchTseStockQuote(symbol: String): LivePriceQuote? {
        if (symbol.isBlank()) return null
        return runCatching {
            val encoded = URLEncoder.encode(symbol, "UTF-8")
            val searchJson = httpGet("$TSETMC_SEARCH_BASE$encoded") ?: return null
            val insCode = parseTsetmcSearchJson(searchJson, symbol) ?: return null
            val closingJson = httpGet("$TSETMC_CLOSING_BASE$insCode") ?: return null
            val priceRial = parseTsetmcClosingPriceJson(closingJson) ?: return null
            LivePriceQuote(priceRial, "بورس تهران")
        }.getOrNull()
    }
}
