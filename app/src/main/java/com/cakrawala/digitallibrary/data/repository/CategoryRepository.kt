package com.cakrawala.digitallibrary.data.repository

import android.content.Context
import android.util.Log
import com.cakrawala.digitallibrary.data.local.CakrawalaDatabase
import com.cakrawala.digitallibrary.data.local.dao.CategoryDao
import com.cakrawala.digitallibrary.data.local.entity.CategoryEntity
import com.cakrawala.digitallibrary.data.remote.api.ApiClient
import com.cakrawala.digitallibrary.data.remote.api.CakrawalaApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CategoryRepository(
    private val context: Context,
    private val categoryDao: CategoryDao = CakrawalaDatabase.getDatabase(context).categoryDao()
) {
    private val apiService: CakrawalaApiService get() = ApiClient.getApiService(context)

    fun getAllCategoriesFlow(): Flow<List<CategoryEntity>> = categoryDao.getAllCategoriesFlow()

    suspend fun syncCategories(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val local = categoryDao.getAllCategories()
            if (local.isEmpty()) {
                val defaults = listOf(
                    CategoryEntity(1, "Semua", "semua"),
                    CategoryEntity(2, "Novel Fiksi", "novel-fiksi"),
                    CategoryEntity(3, "Psikologi", "psikologi"),
                    CategoryEntity(4, "Ilmiah", "ilmiah"),
                    CategoryEntity(5, "Anak", "anak"),
                    CategoryEntity(6, "Teknologi", "teknologi"),
                    CategoryEntity(7, "Sejarah", "sejarah")
                )
                categoryDao.insertCategories(defaults)
            }

            val response = apiService.getCategories()
            if (response.isSuccessful && response.body()?.data != null) {
                val dtos = response.body()!!.data!!
                if (dtos.isNotEmpty()) {
                    val entities = dtos.map { dto ->
                        CategoryEntity(
                            id = dto.id,
                            name = dto.name ?: "Kategori",
                            slug = dto.slug ?: "kategori-${dto.id}"
                        )
                    }
                    categoryDao.insertCategories(entities)
                    Log.d("REPO_SYNC", "Synced ${entities.size} categories into Room")
                    return@withContext Result.success(entities.size)
                }
            }
            Result.success(local.size)
        } catch (e: Exception) {
            Log.w("REPO_SYNC", "Category sync failed: ${e.message}")
            Result.failure(e)
        }
    }
}
