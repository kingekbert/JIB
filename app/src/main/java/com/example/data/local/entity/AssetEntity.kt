package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AssetCategory(val persianLabel: String) {
    GOLD("طلا و سکه"),
    SILVER("نقره"),
    CURRENCY("ارز"),
    CRYPTO("رمزارز"),
    STOCK("بورس و صندوق"),
    CUSTOM("سایر دارایی‌ها")
}

enum class AssetUnit(val persianLabel: String) {
    GRAM("گرم"),
    MITHQAL("مثقال"),
    COIN("سکه"),
    CURRENCY_UNIT("واحد"),
    SHARE("سهم"),
    CRYPTO_UNIT("واحد"),
    PIECE("عدد")
}

enum class AssetTransactionType(val persianLabel: String) {
    BUY("خرید"),
    SELL("فروش")
}

@Entity(
    tableName = "assets",
    indices = [
        Index(value = ["category"]),
        Index(value = ["symbol"])
    ]
)
data class AssetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val category: AssetCategory,
    val symbol: String? = null,
    val unit: AssetUnit,
    val purity: Int? = null,
    val currentUnitPrice: Long = 0L,
    val lastPriceUpdatedAt: Long? = null,
    val priceSource: String? = null,
    val storageLocation: String? = null,
    val referenceCode: String? = null,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "asset_transactions",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["assetId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedBankTransactionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["assetId"]),
        Index(value = ["date"]),
        Index(value = ["linkedBankTransactionId"])
    ]
)
data class AssetTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val assetId: Long,
    val type: AssetTransactionType,
    val quantity: Double,
    val unitPrice: Long,
    val feeAmount: Long = 0L,
    val date: Long,
    val note: String? = null,
    val linkedBankTransactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
