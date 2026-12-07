package com.example.data.remote

import android.util.Log
import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetUnit
import com.google.gson.JsonElement
import com.google.gson.JsonObject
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
 * to public market endpoints (TGJU, Nobitex, Wallex, Bitpin, Tetherland, TSETMC).
 */
class LiveMarketPriceService(
    private val httpGet: (String) -> String? = ::defaultHttpGet
) {
    companion object {
        private const val TAG = "LiveMarketPriceService"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000

        private const val NOBITEX_V2_STATS_URL =
            "https://apiv2.nobitex.ir/market/stats?srcCurrency=usdt,btc,eth,sol,ton,trx&dstCurrency=rls"
        private const val NOBITEX_FALLBACK_STATS_URL =
            "https://api.nobitex.ir/market/stats?srcCurrency=usdt,btc,eth,sol,ton,trx&dstCurrency=rls"
        private const val WALLEX_MARKETS_URL = "https://api.wallex.ir/v1/markets"
        private const val BITPIN_MARKETS_URL = "https://api.bitpin.ir/v1/mkt/markets/"
        private const val TETHERLAND_CURRENCIES_URL = "https://api.tetherland.com/currencies"

        private const val TGJU_PRIMARY_URL = "https://call1.tgju.org/ajax.json"
        private const val TGJU_FALLBACK_URL = "https://call2.tgju.org/ajax.json"
        private const val TGJU_TERTIARY_URL = "https://call3.tgju.org/ajax.json"

        private const val TSETMC_SEARCH_BASE = "https://cdn.tsetmc.com/api/Instrument/GetInstrumentSearch/"
        private const val TSETMC_CLOSING_BASE = "https://cdn.tsetmc.com/api/ClosingPrice/GetClosingPriceInfo/"

        // Standard Iranian market ratio: 1 Mithqal (17K/705) = 4.331802 grams of 18K (750) gold
        private const val MITHQAL_TO_18K_GRAM_DIVISOR = 4.331802

        private val CRYPTO_SYMBOLS = setOf(
            MarketCatalog.SYMBOL_USDT,
            MarketCatalog.SYMBOL_BTC,
            MarketCatalog.SYMBOL_ETH,
            MarketCatalog.SYMBOL_SOL,
            MarketCatalog.SYMBOL_TON,
            MarketCatalog.SYMBOL_TRX
        )

        private fun defaultHttpGet(urlString: String): String? {
            var connection: HttpURLConnection? = null
            return try {
                val url = URL(urlString)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 JeebBan/1.0")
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

        private fun JsonObject.primitiveString(key: String): String? {
            val el: JsonElement = get(key) ?: return null
            if (el.isJsonNull || !el.isJsonPrimitive) return null
            return runCatching { el.asString }.getOrNull()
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

        private fun parseTomanAsRial(raw: String?): Long? {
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
            return (parsed * 10.0).roundToLong().takeIf { it > 0L }
        }

        internal fun resolveSymbolKey(asset: AssetEntity): String? {
            if (asset.category == AssetCategory.CUSTOM) return null
            if (asset.category == AssetCategory.STOCK) {
                return asset.symbol?.trim()?.takeIf { it.isNotEmpty() }
            }

            val candidates = listOfNotNull(
                asset.symbol?.trim()?.takeIf { it.isNotEmpty() },
                asset.name.trim().takeIf { it.isNotEmpty() }
            )

            for (raw in candidates) {
                val upper = raw.uppercase()
                val normalized = normalizePersianSymbol(raw).lowercase()
                val mapped = when {
                    upper == MarketCatalog.SYMBOL_USDT ||
                        upper == "USDT-RLS" ||
                        upper == "USDTIRT" ||
                        upper == "TETHER" ||
                        normalized.contains("usdt") ||
                        normalized.contains("tether") ||
                        normalized.contains("تتر") -> MarketCatalog.SYMBOL_USDT

                    upper == MarketCatalog.SYMBOL_BTC ||
                        upper == "BITCOIN" ||
                        normalized.contains("btc") ||
                        normalized.contains("bitcoin") ||
                        normalized.contains("بیتکوین") -> MarketCatalog.SYMBOL_BTC

                    upper == MarketCatalog.SYMBOL_ETH ||
                        upper == "ETHEREUM" ||
                        normalized.contains("eth") ||
                        normalized.contains("ethereum") ||
                        normalized.contains("اتریوم") -> MarketCatalog.SYMBOL_ETH

                    upper == MarketCatalog.SYMBOL_SOL ||
                        upper == "SOLANA" ||
                        normalized.contains("sol") ||
                        normalized.contains("سولانا") -> MarketCatalog.SYMBOL_SOL

                    upper == MarketCatalog.SYMBOL_TON ||
                        upper == "TONCOIN" ||
                        normalized.contains("ton") ||
                        normalized.contains("تونکوین") -> MarketCatalog.SYMBOL_TON

                    upper == MarketCatalog.SYMBOL_TRX ||
                        upper == "TRON" ||
                        normalized.contains("trx") ||
                        normalized.contains("ترون") -> MarketCatalog.SYMBOL_TRX

                    upper == MarketCatalog.SYMBOL_USD ||
                        upper == "DOLLAR" ||
                        normalized == "دلار" ||
                        normalized.contains("دلارآمریکا") ||
                        normalized.contains("دلارامریکا") -> MarketCatalog.SYMBOL_USD

                    upper == MarketCatalog.SYMBOL_EUR ||
                        upper == "EURO" ||
                        normalized.contains("یورو") -> MarketCatalog.SYMBOL_EUR

                    upper == MarketCatalog.SYMBOL_AED ||
                        upper == "DIRHAM" ||
                        normalized.contains("درهم") -> MarketCatalog.SYMBOL_AED

                    upper == MarketCatalog.SYMBOL_GBP ||
                        upper == "POUND" ||
                        normalized.contains("پوند") -> MarketCatalog.SYMBOL_GBP

                    upper == MarketCatalog.SYMBOL_TRY ||
                        upper == "LIRA" ||
                        normalized.contains("لیر") -> MarketCatalog.SYMBOL_TRY

                    upper == MarketCatalog.SYMBOL_GOLD_MELTED_MITHQAL ||
                        (normalized.contains("مثقال") && normalized.contains("طلا")) -> MarketCatalog.SYMBOL_GOLD_MELTED_MITHQAL

                    upper == MarketCatalog.SYMBOL_GOLD_MELTED_GRAM ||
                        normalized.contains("آبشده") ||
                        normalized.contains("ابشده") -> {
                        if (asset.unit == AssetUnit.MITHQAL) MarketCatalog.SYMBOL_GOLD_MELTED_MITHQAL
                        else MarketCatalog.SYMBOL_GOLD_MELTED_GRAM
                    }

                    upper == MarketCatalog.SYMBOL_GOLD_18K ||
                        normalized.contains("طلای18") ||
                        normalized.contains("طلای۱۸") ||
                        normalized.contains("طلا18") ||
                        normalized.contains("طلا۱۸") -> MarketCatalog.SYMBOL_GOLD_18K

                    upper == MarketCatalog.SYMBOL_COIN_EMAMI ||
                        normalized.contains("امامی") ||
                        normalized.contains("تمامسکه") -> MarketCatalog.SYMBOL_COIN_EMAMI

                    upper == MarketCatalog.SYMBOL_COIN_BAHAR ||
                        normalized.contains("بهارآزادی") ||
                        normalized.contains("بهارازادی") -> MarketCatalog.SYMBOL_COIN_BAHAR

                    upper == MarketCatalog.SYMBOL_COIN_HALF ||
                        normalized.contains("نیمسکه") -> MarketCatalog.SYMBOL_COIN_HALF

                    upper == MarketCatalog.SYMBOL_COIN_QUARTER ||
                        normalized.contains("ربعسکه") -> MarketCatalog.SYMBOL_COIN_QUARTER

                    upper == MarketCatalog.SYMBOL_COIN_GRAM ||
                        normalized.contains("یکگرمی") ||
                        normalized.contains("سکهگرمی") -> MarketCatalog.SYMBOL_COIN_GRAM

                    upper == MarketCatalog.SYMBOL_SILVER_999 ||
                        normalized.contains("نقره") -> MarketCatalog.SYMBOL_SILVER_999

                    else -> null
                }
                if (mapped != null) return mapped
            }

            return asset.symbol?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        }

        internal fun parseNobitexStatsJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val stats = root.get("stats")?.takeIf { it.isJsonObject }?.asJsonObject ?: return result

            val rlsMapping = mapOf(
                "usdt-rls" to MarketCatalog.SYMBOL_USDT,
                "btc-rls" to MarketCatalog.SYMBOL_BTC,
                "eth-rls" to MarketCatalog.SYMBOL_ETH,
                "sol-rls" to MarketCatalog.SYMBOL_SOL,
                "ton-rls" to MarketCatalog.SYMBOL_TON,
                "trx-rls" to MarketCatalog.SYMBOL_TRX
            )
            for ((pairKey, symbol) in rlsMapping) {
                val entry = stats.get(pairKey)?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val price = parseRialNumber(entry.primitiveString("latest"))
                    ?: parseRialNumber(entry.primitiveString("bestSell"))
                    ?: parseRialNumber(entry.primitiveString("bestBuy"))
                    ?: parseRialNumber(entry.primitiveString("dayClose"))
                if (price != null && price > 0L) {
                    result[symbol] = LivePriceQuote(price, "نوبیتکس")
                }
            }
            return result
        }

        internal fun parseWallexMarketsJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val symbolsObj = root.get("result")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("symbols")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return result

            val mapping = mapOf(
                "USDTTMN" to MarketCatalog.SYMBOL_USDT,
                "BTCTMN" to MarketCatalog.SYMBOL_BTC,
                "ETHTMN" to MarketCatalog.SYMBOL_ETH,
                "SOLTMN" to MarketCatalog.SYMBOL_SOL,
                "TONTMN" to MarketCatalog.SYMBOL_TON,
                "TRXTMN" to MarketCatalog.SYMBOL_TRX
            )
            for ((wallexKey, symbol) in mapping) {
                val statsObj = symbolsObj.get(wallexKey)?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.get("stats")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: continue
                val priceRial = parseTomanAsRial(statsObj.primitiveString("lastPrice"))
                    ?: parseTomanAsRial(statsObj.primitiveString("askPrice"))
                    ?: parseTomanAsRial(statsObj.primitiveString("bidPrice"))
                if (priceRial != null && priceRial > 0L) {
                    result[symbol] = LivePriceQuote(priceRial, "والکس")
                }
            }
            return result
        }

        internal fun parseBitpinMarketsJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val resultsArray = root.get("results")?.takeIf { it.isJsonArray }?.asJsonArray ?: return result

            val mapping = mapOf(
                "USDT_IRT" to MarketCatalog.SYMBOL_USDT,
                "BTC_IRT" to MarketCatalog.SYMBOL_BTC,
                "ETH_IRT" to MarketCatalog.SYMBOL_ETH,
                "SOL_IRT" to MarketCatalog.SYMBOL_SOL,
                "TON_IRT" to MarketCatalog.SYMBOL_TON,
                "TRX_IRT" to MarketCatalog.SYMBOL_TRX
            )
            for (elem in resultsArray) {
                val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val code = obj.primitiveString("code")?.uppercase() ?: continue
                val symbol = mapping[code] ?: continue
                val priceRial = parseTomanAsRial(obj.primitiveString("price"))
                    ?: obj.get("price_info")?.takeIf { it.isJsonObject }?.asJsonObject
                        ?.let { parseTomanAsRial(it.primitiveString("price")) }
                if (priceRial != null && priceRial > 0L) {
                    result[symbol] = LivePriceQuote(priceRial, "بیت‌پین")
                }
            }
            return result
        }

        internal fun parseTetherlandCurrenciesJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val currencies = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("currencies")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return result

            val mapping = mapOf(
                "USDT" to MarketCatalog.SYMBOL_USDT,
                "BTC" to MarketCatalog.SYMBOL_BTC,
                "ETH" to MarketCatalog.SYMBOL_ETH,
                "SOL" to MarketCatalog.SYMBOL_SOL,
                "TON" to MarketCatalog.SYMBOL_TON,
                "TRX" to MarketCatalog.SYMBOL_TRX
            )
            for ((key, symbol) in mapping) {
                val obj = currencies.get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val priceRial = parseTomanAsRial(obj.primitiveString("price"))
                if (priceRial != null && priceRial > 0L) {
                    result[symbol] = LivePriceQuote(priceRial, "تترلند")
                }
            }
            return result
        }

        internal fun parseTgjuAjaxJson(json: String): Map<String, LivePriceQuote> {
            val result = mutableMapOf<String, LivePriceQuote>()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return result
            val current = root.get("current")?.takeIf { it.isJsonObject }?.asJsonObject ?: return result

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
                "price_try" to MarketCatalog.SYMBOL_TRY,
                "crypto-tether-irr" to MarketCatalog.SYMBOL_USDT,
                "tether" to MarketCatalog.SYMBOL_USDT
            )
            for ((tgjuKey, symbol) in mapping) {
                if (result.containsKey(symbol)) continue
                val entry = current.get(tgjuKey)?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val price = parseRialNumber(entry.primitiveString("p"))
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
            val list = root.get("instrumentSearch")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null

            var fallbackInsCode: String? = null
            for (elem in list) {
                val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val lVal = obj.primitiveString("lVal18AFC") ?: continue
                val insCode = obj.primitiveString("insCode")?.trim() ?: continue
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
            val info = root.get("closingPriceInfo")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val lastTrade = info.get("pDrCotVal")?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asDouble
            val closing = info.get("pClosing")?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asDouble
            val chosen = when {
                lastTrade != null && lastTrade.isFinite() && lastTrade > 0.0 -> lastTrade
                closing != null && closing.isFinite() && closing > 0.0 -> closing
                else -> return null
            }
            return chosen.roundToLong()
        }
    }

    suspend fun refreshPrices(assets: List<AssetEntity>): MarketRefreshResult = withContext(Dispatchers.IO) {
        val resolvedSymbolsByAssetId = assets.associate { it.id to resolveSymbolKey(it) }
        val requestedCryptoSymbols = resolvedSymbolsByAssetId.values
            .filterNotNull()
            .filter { it in CRYPTO_SYMBOLS }
            .toSet()

        val needsTgju = assets.isNotEmpty()
        val needsCrypto = requestedCryptoSymbols.isNotEmpty() || assets.isNotEmpty()
        val stockAssets = assets.filter {
            it.category == AssetCategory.STOCK && !resolvedSymbolsByAssetId[it.id].isNullOrBlank()
        }

        val tgjuQuotes = mutableMapOf<String, LivePriceQuote>()
        val cryptoQuotes = mutableMapOf<String, LivePriceQuote>()
        val stockQuotesByAssetId = mutableMapOf<Long, LivePriceQuote>()

        coroutineScope {
            val tgjuDeferred = if (needsTgju) {
                async { fetchTgjuQuotes() }
            } else {
                null
            }

            val cryptoDeferred = if (needsCrypto) {
                async { fetchCryptoQuotesWithFallbacks(requestedCryptoSymbols.ifEmpty { setOf(MarketCatalog.SYMBOL_USDT) }) }
            } else {
                null
            }

            val stockDeferreds = stockAssets.map { stockAsset ->
                async {
                    val symbol = resolvedSymbolsByAssetId[stockAsset.id].orEmpty()
                    val quote = fetchTseStockQuote(symbol)
                    stockAsset.id to quote
                }
            }

            tgjuDeferred?.await()?.let { tgjuQuotes.putAll(it) }
            cryptoDeferred?.await()?.let { cryptoQuotes.putAll(it) }
            stockDeferreds.awaitAll().forEach { (id, quote) ->
                if (quote != null) {
                    stockQuotesByAssetId[id] = quote
                }
            }
        }

        val combinedQuotes = LinkedHashMap<String, LivePriceQuote>().apply {
            putAll(tgjuQuotes)
            putAll(cryptoQuotes) // Crypto exchange quotes take priority over TGJU for crypto symbols
        }
        val usdPriceRial = tgjuQuotes[MarketCatalog.SYMBOL_USD]?.unitPriceRial
            ?: cryptoQuotes[MarketCatalog.SYMBOL_USDT]?.unitPriceRial

        val updates = linkedMapOf<Long, LivePriceQuote>()
        var skippedCount = 0
        var failedCount = 0

        for (asset in assets) {
            val resolvedKey = resolvedSymbolsByAssetId[asset.id]
            if (asset.category == AssetCategory.CUSTOM || resolvedKey.isNullOrBlank()) {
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

            val rawQuote = combinedQuotes[resolvedKey]
            if (rawQuote != null) {
                val adjustedPrice = adjustForPurityIfNeeded(asset, resolvedKey, rawQuote.unitPriceRial)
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

    private fun fetchTgjuQuotes(): Map<String, LivePriceQuote> {
        for (url in listOf(TGJU_PRIMARY_URL, TGJU_FALLBACK_URL, TGJU_TERTIARY_URL)) {
            val body = httpGet(url) ?: continue
            val parsed = parseTgjuAjaxJson(body)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyMap()
    }

    private fun fetchCryptoQuotesWithFallbacks(targetSymbols: Set<String>): Map<String, LivePriceQuote> {
        val merged = linkedMapOf<String, LivePriceQuote>()

        fun hasAllTargets(): Boolean = targetSymbols.isNotEmpty() && targetSymbols.all { merged.containsKey(it) }

        // 1. Nobitex v2 public endpoint, then legacy api.nobitex.ir
        for (url in listOf(NOBITEX_V2_STATS_URL, NOBITEX_FALLBACK_STATS_URL)) {
            val body = httpGet(url) ?: continue
            val parsed = parseNobitexStatsJson(body)
            parsed.forEach { (k, v) -> merged.putIfAbsent(k, v) }
            if (hasAllTargets()) return merged
        }

        // 2. Tetherland (very fast & reliable for USDT in Iran)
        if (MarketCatalog.SYMBOL_USDT in targetSymbols && !merged.containsKey(MarketCatalog.SYMBOL_USDT)) {
            httpGet(TETHERLAND_CURRENCIES_URL)?.let { body ->
                parseTetherlandCurrenciesJson(body).forEach { (k, v) -> merged.putIfAbsent(k, v) }
            }
            if (hasAllTargets()) return merged
        }

        // 3. Wallex public markets fallback
        httpGet(WALLEX_MARKETS_URL)?.let { body ->
            parseWallexMarketsJson(body).forEach { (k, v) -> merged.putIfAbsent(k, v) }
        }
        if (hasAllTargets()) return merged

        // 4. Bitpin public markets fallback
        httpGet(BITPIN_MARKETS_URL)?.let { body ->
            parseBitpinMarketsJson(body).forEach { (k, v) -> merged.putIfAbsent(k, v) }
        }

        return merged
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
