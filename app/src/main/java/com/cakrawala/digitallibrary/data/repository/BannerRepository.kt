package com.cakrawala.digitallibrary.data.repository

import android.content.Context
import android.util.Log
import com.cakrawala.digitallibrary.Banner
import com.cakrawala.digitallibrary.DummyData
import com.cakrawala.digitallibrary.R
import com.cakrawala.digitallibrary.data.local.CakrawalaDatabase
import com.cakrawala.digitallibrary.data.local.dao.BannerDao
import com.cakrawala.digitallibrary.data.local.entity.BannerEntity
import com.cakrawala.digitallibrary.data.local.entity.toBanner
import com.cakrawala.digitallibrary.data.local.entity.toEntity
import com.cakrawala.digitallibrary.data.remote.api.ApiClient
import com.cakrawala.digitallibrary.data.remote.api.CakrawalaApiService
import com.cakrawala.digitallibrary.data.remote.api.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BannerRepository(
    private val context: Context,
    private val bannerDao: BannerDao = CakrawalaDatabase.getDatabase(context).bannerDao()
) {
    private val apiService: CakrawalaApiService get() = ApiClient.getApiService(context)

    fun getAllBannersFlow(): Flow<List<Banner>> = bannerDao.getAllBannersFlow().map { list ->
        list.map { it.toBanner() }
    }

    suspend fun syncBanners(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val localCount = bannerDao.getBannerCount()
            if (localCount == 0 && DummyData.banners.isNotEmpty()) {
                val initialEntities = DummyData.banners.map { it.toEntity() }
                bannerDao.insertBanners(initialEntities)
            }

            val response = apiService.getBanners()
            if (response.isSuccessful && response.body()?.data != null) {
                val remoteBanners = response.body()!!.data!!
                val entities = remoteBanners.map { dto ->
                    BannerEntity(
                        id = dto.id,
                        title = dto.title ?: "Agenda Cakrawala",
                        subtitle = dto.subtitle,
                        imageUrl = dto.imageUrl?.let { normalizeUrl(it) },
                        imageRes = R.drawable.banner1
                    )
                }

                // Replace the local snapshot so deleted/disabled admin banners and
                // seeded dummy rows do not remain visible on the device.
                bannerDao.replaceBanners(entities)

                withContext(Dispatchers.Main) {
                    DummyData.bannersState.clear()
                    DummyData.bannersState.addAll(entities.map { it.toBanner() })
                }

                Log.d("REPO_SYNC", "Synced ${entities.size} banners into Room")
                return@withContext Result.success(entities.size)
            }
            Result.success(localCount)
        } catch (e: Exception) {
            Log.w("REPO_SYNC", "Banner sync failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun normalizeUrl(url: String): String {
        return ServerConfig.normalizeBackendUrl(url, context).orEmpty()
    }
}
