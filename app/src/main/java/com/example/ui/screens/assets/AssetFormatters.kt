package com.example.ui.screens.assets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Savings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.local.entity.AssetCategory
import com.example.data.local.entity.AssetUnit
import com.example.ui.theme.LocalIsDarkTheme
import com.example.util.AmountFormatter
import com.example.util.SafeMath
import com.example.util.toPersianDigits
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object AssetFormatters {
    fun formatQuantity(quantity: Double, unit: AssetUnit): String {
        val formattedNumber = formatDecimal(quantity)
        return "$formattedNumber ${unit.persianLabel}"
    }

    fun formatDecimal(value: Double): String {
        if (!value.isFinite()) return "۰"
        val pattern = when {
            value == 0.0 -> "0"
            kotlin.math.abs(value) >= 100.0 -> "#,##0.##"
            kotlin.math.abs(value) >= 1.0 -> "#,##0.####"
            else -> "0.######"
        }
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        return df.format(value).toPersianDigits()
    }

    fun formatSignedRial(amount: Long): String {
        val absFormatted = AmountFormatter.format(SafeMath.safeAbs(amount), includeCurrency = true)
        return when {
            amount > 0L -> "+ $absFormatted"
            amount < 0L -> "- $absFormatted"
            else -> absFormatted
        }
    }

    fun formatSignedPercent(percent: Double?): String {
        if (percent == null || !percent.isFinite()) return "—"
        val df = DecimalFormat("0.#", DecimalFormatSymbols(Locale.US))
        val formatted = df.format(kotlin.math.abs(percent)).toPersianDigits()
        return when {
            percent > 0.05 -> "+$formatted٪"
            percent < -0.05 -> "-$formatted٪"
            else -> "۰٪"
        }
    }

    fun formatUsd(usdAmount: Double?): String {
        if (usdAmount == null || !usdAmount.isFinite() || usdAmount <= 0.0) return "—"
        val df = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
        return "$${df.format(usdAmount).toPersianDigits()}"
    }

    fun parseDecimalInput(raw: String): Double? {
        val normalized = buildString {
            for (ch in raw.trim()) {
                when (ch) {
                    in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                    in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                    in '0'..'9' -> append(ch)
                    '.', '٫', '/' -> append('.')
                }
            }
        }
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        return parsed.takeIf { it.isFinite() }
    }

    /**
     * Computes unit price (Rial) when the user enters total paid/received amount instead of unit price.
     * BUY: totalPaid = qty * unitPrice + fee => unitPrice = round((totalPaid - fee) / qty)
     * SELL: totalReceived = qty * unitPrice - fee => unitPrice = round((totalReceived + fee) / qty)
     */
    fun computeUnitPriceFromTotal(
        quantity: Double,
        totalAmountRial: Long,
        feeAmountRial: Long,
        isBuy: Boolean
    ): Long? {
        if (!quantity.isFinite() || quantity <= 0.0 || totalAmountRial <= 0L || feeAmountRial < 0L) return null
        val gross = if (isBuy) {
            if (feeAmountRial >= totalAmountRial) return null
            totalAmountRial - feeAmountRial
        } else {
            SafeMath.safeAdd(totalAmountRial, feeAmountRial)
        }
        val rawUnit = gross.toDouble() / quantity
        if (!rawUnit.isFinite() || rawUnit < 1.0) return null
        return com.example.domain.asset.AssetValuationEngine.safeDoubleToLong(rawUnit).takeIf { it > 0L }
    }

    fun computeTotalFromUnitPrice(
        quantity: Double,
        unitPriceRial: Long,
        feeAmountRial: Long,
        isBuy: Boolean
    ): Long {
        if (!quantity.isFinite() || quantity <= 0.0 || unitPriceRial <= 0L) return 0L
        val gross = com.example.domain.asset.AssetValuationEngine.safeDoubleToLong(quantity * unitPriceRial.toDouble())
        return if (isBuy) SafeMath.safeAdd(gross, feeAmountRial) else maxOf(0L, SafeMath.safeSubtract(gross, feeAmountRial))
    }

    fun formatEditableDecimal(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return ""
        val df = DecimalFormat("0.######", DecimalFormatSymbols(Locale.US))
        return df.format(value)
    }
}

enum class AssetPriceInputMode {
    UNIT_PRICE,
    TOTAL_AMOUNT
}

fun AssetCategory.iconVector(): ImageVector = when (this) {
    AssetCategory.GOLD -> Icons.Default.Diamond
    AssetCategory.SILVER -> Icons.Default.Savings
    AssetCategory.CURRENCY -> Icons.Default.AttachMoney
    AssetCategory.CRYPTO -> Icons.Default.CurrencyBitcoin
    AssetCategory.STOCK -> Icons.AutoMirrored.Filled.ShowChart
    AssetCategory.CUSTOM -> Icons.Default.Category
}

@Composable
fun assetCategoryColor(category: AssetCategory?): Color {
    val dark = LocalIsDarkTheme.current
    return when (category) {
        null -> if (dark) Color(0xFF34D399) else Color(0xFF0F766E) // Bank liquidity (Emerald)
        AssetCategory.GOLD -> if (dark) Color(0xFFFBBF24) else Color(0xFFD97706) // Gold
        AssetCategory.SILVER -> if (dark) Color(0xFF94A3B8) else Color(0xFF64748B) // Silver Slate
        AssetCategory.CURRENCY -> if (dark) Color(0xFF38BDF8) else Color(0xFF0284C7) // Sky Blue
        AssetCategory.CRYPTO -> if (dark) Color(0xFFA78BFA) else Color(0xFF7C3AED) // Violet
        AssetCategory.STOCK -> if (dark) Color(0xFFFB7185) else Color(0xFFE11D48) // Rose
        AssetCategory.CUSTOM -> if (dark) Color(0xFF2DD4BF) else Color(0xFF0D9488) // Teal
    }
}

fun bankLiquidityIcon(): ImageVector = Icons.Default.AccountBalance
