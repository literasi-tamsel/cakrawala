package com.cakrawala.digitallibrary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.cakrawala.digitallibrary.data.local.entity.BannerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BannerDao {
    @Query("SELECT * FROM banners ORDER BY id ASC")
    fun getAllBannersFlow(): Flow<List<BannerEntity>>

    @Query("SELECT * FROM banners ORDER BY id ASC")
    suspend fun getAllBanners(): List<BannerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBanners(banners: List<BannerEntity>)

    @Transaction
    suspend fun replaceBanners(banners: List<BannerEntity>) {
        clearAll()
        if (banners.isNotEmpty()) {
            insertBanners(banners)
        }
    }

    @Query("SELECT COUNT(*) FROM banners")
    suspend fun getBannerCount(): Int

    @Query("DELETE FROM banners")
    suspend fun clearAll()
}
