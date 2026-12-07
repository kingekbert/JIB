package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    fun getAllAssets(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    suspend fun getAllAssetsList(): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE id = :id")
    fun getAssetById(id: Long): Flow<AssetEntity?>

    @Query("SELECT * FROM assets WHERE id = :id")
    suspend fun getAssetByIdOnce(id: Long): AssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: AssetEntity): Long

    @Update
    suspend fun updateAsset(asset: AssetEntity)

    @Delete
    suspend fun deleteAsset(asset: AssetEntity)

    @Query("UPDATE assets SET currentUnitPrice = :unitPrice, lastPriceUpdatedAt = :updatedAt, priceSource = :source WHERE id = :assetId")
    suspend fun updateAssetPrice(
        assetId: Long,
        unitPrice: Long,
        updatedAt: Long,
        source: String?
    )

    @Query("DELETE FROM assets")
    suspend fun deleteAllAssets()

    @Query("SELECT * FROM asset_transactions ORDER BY date DESC, id DESC")
    fun getAllAssetTransactions(): Flow<List<AssetTransactionEntity>>

    @Query("SELECT * FROM asset_transactions ORDER BY date DESC, id DESC")
    suspend fun getAllAssetTransactionsList(): List<AssetTransactionEntity>

    @Query("SELECT * FROM asset_transactions WHERE assetId = :assetId ORDER BY date DESC, id DESC")
    fun getTransactionsForAsset(assetId: Long): Flow<List<AssetTransactionEntity>>

    @Query("SELECT * FROM asset_transactions WHERE assetId = :assetId ORDER BY date ASC, id ASC")
    suspend fun getTransactionsForAssetAsc(assetId: Long): List<AssetTransactionEntity>

    @Query("SELECT * FROM asset_transactions WHERE id = :id")
    suspend fun getAssetTransactionByIdOnce(id: Long): AssetTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssetTransaction(tx: AssetTransactionEntity): Long

    @Update
    suspend fun updateAssetTransaction(tx: AssetTransactionEntity)

    @Delete
    suspend fun deleteAssetTransaction(tx: AssetTransactionEntity)

    @Query("DELETE FROM asset_transactions")
    suspend fun deleteAllAssetTransactions()
}
