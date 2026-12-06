package com.example.data.remote

import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetUnit

data class MarketPreset(
    val id: String,
    val name: String,
    val category: AssetCategory,
    val symbol: String?,
    val unit: AssetUnit,
    val defaultPurity: Int? = null,
    val supportsLivePrice: Boolean = true
)

object MarketCatalog {
    const val SYMBOL_GOLD_18K = "GOLD_18K"
    const val SYMBOL_GOLD_MELTED_MITHQAL = "GOLD_MELTED_MITHQAL"
    const val SYMBOL_GOLD_MELTED_GRAM = "GOLD_MELTED_GRAM"
    const val SYMBOL_COIN_EMAMI = "COIN_EMAMI"
    const val SYMBOL_COIN_BAHAR = "COIN_BAHAR"
    const val SYMBOL_COIN_HALF = "COIN_HALF"
    const val SYMBOL_COIN_QUARTER = "COIN_QUARTER"
    const val SYMBOL_COIN_GRAM = "COIN_GRAM"
    const val SYMBOL_SILVER_999 = "SILVER_999"

    const val SYMBOL_USD = "USD"
    const val SYMBOL_EUR = "EUR"
    const val SYMBOL_AED = "AED"
    const val SYMBOL_GBP = "GBP"
    const val SYMBOL_TRY = "TRY"

    const val SYMBOL_USDT = "USDT"
    const val SYMBOL_BTC = "BTC"
    const val SYMBOL_ETH = "ETH"
    const val SYMBOL_SOL = "SOL"
    const val SYMBOL_TON = "TON"
    const val SYMBOL_TRX = "TRX"

    val presets: List<MarketPreset> = listOf(
        // Gold & Coins
        MarketPreset(
            id = "gold_18k",
            name = "طلای ۱۸ عیار",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_GOLD_18K,
            unit = AssetUnit.GRAM,
            defaultPurity = 750
        ),
        MarketPreset(
            id = "gold_melted_gram",
            name = "طلای آب‌شده (گرمی)",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_GOLD_MELTED_GRAM,
            unit = AssetUnit.GRAM,
            defaultPurity = 750
        ),
        MarketPreset(
            id = "gold_melted_mithqal",
            name = "طلای آب‌شده (مثقالی)",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_GOLD_MELTED_MITHQAL,
            unit = AssetUnit.MITHQAL,
            defaultPurity = 750
        ),
        MarketPreset(
            id = "coin_emami",
            name = "سکه امامی (تمام)",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_COIN_EMAMI,
            unit = AssetUnit.COIN,
            defaultPurity = 900
        ),
        MarketPreset(
            id = "coin_bahar",
            name = "سکه بهار آزادی",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_COIN_BAHAR,
            unit = AssetUnit.COIN,
            defaultPurity = 900
        ),
        MarketPreset(
            id = "coin_half",
            name = "نیم‌سکه",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_COIN_HALF,
            unit = AssetUnit.COIN,
            defaultPurity = 900
        ),
        MarketPreset(
            id = "coin_quarter",
            name = "ربع‌سکه",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_COIN_QUARTER,
            unit = AssetUnit.COIN,
            defaultPurity = 900
        ),
        MarketPreset(
            id = "coin_gram",
            name = "سکه یک‌گرمی",
            category = AssetCategory.GOLD,
            symbol = SYMBOL_COIN_GRAM,
            unit = AssetUnit.COIN,
            defaultPurity = 900
        ),

        // Silver
        MarketPreset(
            id = "silver_999",
            name = "نقره ۹۹۹",
            category = AssetCategory.SILVER,
            symbol = SYMBOL_SILVER_999,
            unit = AssetUnit.GRAM,
            defaultPurity = 999
        ),

        // Currencies
        MarketPreset(
            id = "usd",
            name = "دلار آمریکا",
            category = AssetCategory.CURRENCY,
            symbol = SYMBOL_USD,
            unit = AssetUnit.CURRENCY_UNIT
        ),
        MarketPreset(
            id = "eur",
            name = "یورو",
            category = AssetCategory.CURRENCY,
            symbol = SYMBOL_EUR,
            unit = AssetUnit.CURRENCY_UNIT
        ),
        MarketPreset(
            id = "aed",
            name = "درهم امارات",
            category = AssetCategory.CURRENCY,
            symbol = SYMBOL_AED,
            unit = AssetUnit.CURRENCY_UNIT
        ),
        MarketPreset(
            id = "gbp",
            name = "پوند انگلیس",
            category = AssetCategory.CURRENCY,
            symbol = SYMBOL_GBP,
            unit = AssetUnit.CURRENCY_UNIT
        ),
        MarketPreset(
            id = "try",
            name = "لیر ترکیه",
            category = AssetCategory.CURRENCY,
            symbol = SYMBOL_TRY,
            unit = AssetUnit.CURRENCY_UNIT
        ),

        // Crypto
        MarketPreset(
            id = "usdt",
            name = "تتر (USDT)",
            category = AssetCategory.CRYPTO,
            symbol = SYMBOL_USDT,
            unit = AssetUnit.CRYPTO_UNIT
        ),
        MarketPreset(
            id = "btc",
            name = "بیت‌کوین (BTC)",
            category = AssetCategory.CRYPTO,
            symbol = SYMBOL_BTC,
            unit = AssetUnit.CRYPTO_UNIT
        ),
        MarketPreset(
            id = "eth",
            name = "اتریوم (ETH)",
            category = AssetCategory.CRYPTO,
            symbol = SYMBOL_ETH,
            unit = AssetUnit.CRYPTO_UNIT
        ),
        MarketPreset(
            id = "sol",
            name = "سولانا (SOL)",
            category = AssetCategory.CRYPTO,
            symbol = SYMBOL_SOL,
            unit = AssetUnit.CRYPTO_UNIT
        ),
        MarketPreset(
            id = "ton",
            name = "تون‌کوین (TON)",
            category = AssetCategory.CRYPTO,
            symbol = SYMBOL_TON,
            unit = AssetUnit.CRYPTO_UNIT
        ),
        MarketPreset(
            id = "trx",
            name = "ترون (TRX)",
            category = AssetCategory.CRYPTO,
            symbol = SYMBOL_TRX,
            unit = AssetUnit.CRYPTO_UNIT
        ),

        // Iranian Stocks & ETFs
        MarketPreset(
            id = "stock_ayar",
            name = "صندوق طلای عیار",
            category = AssetCategory.STOCK,
            symbol = "عیار",
            unit = AssetUnit.SHARE
        ),
        MarketPreset(
            id = "stock_fomeli",
            name = "سهام فملی",
            category = AssetCategory.STOCK,
            symbol = "فملی",
            unit = AssetUnit.SHARE
        ),
        MarketPreset(
            id = "stock_foolad",
            name = "سهام فولاد",
            category = AssetCategory.STOCK,
            symbol = "فولاد",
            unit = AssetUnit.SHARE
        ),
        MarketPreset(
            id = "stock_shasta",
            name = "سهام شستا",
            category = AssetCategory.STOCK,
            symbol = "شستا",
            unit = AssetUnit.SHARE
        ),

        // Custom Assets
        MarketPreset(
            id = "custom_car",
            name = "خودرو",
            category = AssetCategory.CUSTOM,
            symbol = null,
            unit = AssetUnit.PIECE,
            supportsLivePrice = false
        ),
        MarketPreset(
            id = "custom_real_estate",
            name = "ملک / زمین",
            category = AssetCategory.CUSTOM,
            symbol = null,
            unit = AssetUnit.PIECE,
            supportsLivePrice = false
        )
    )

    fun presetsForCategory(category: AssetCategory): List<MarketPreset> =
        presets.filter { it.category == category }

    fun defaultUnitForCategory(category: AssetCategory): AssetUnit = when (category) {
        AssetCategory.GOLD -> AssetUnit.GRAM
        AssetCategory.SILVER -> AssetUnit.GRAM
        AssetCategory.CURRENCY -> AssetUnit.CURRENCY_UNIT
        AssetCategory.CRYPTO -> AssetUnit.CRYPTO_UNIT
        AssetCategory.STOCK -> AssetUnit.SHARE
        AssetCategory.CUSTOM -> AssetUnit.PIECE
    }
}
