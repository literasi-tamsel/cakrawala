package com.cakrawala.digitallibrary.data.repository

import android.content.Context
import android.util.Log
import com.cakrawala.digitallibrary.Article
import com.cakrawala.digitallibrary.DummyData
import com.cakrawala.digitallibrary.R
import com.cakrawala.digitallibrary.data.local.CakrawalaDatabase
import com.cakrawala.digitallibrary.data.remote.api.ServerConfig
import com.cakrawala.digitallibrary.data.local.dao.ArticleDao
import com.cakrawala.digitallibrary.data.local.entity.ArticleEntity
import com.cakrawala.digitallibrary.data.local.entity.toArticle
import com.cakrawala.digitallibrary.data.local.entity.toEntity
import com.cakrawala.digitallibrary.data.remote.api.ApiClient
import com.cakrawala.digitallibrary.data.remote.api.CakrawalaApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class ArticleRepository(
    private val context: Context,
    private val articleDao: ArticleDao = CakrawalaDatabase.getDatabase(context).articleDao()
) {
    private val apiService: CakrawalaApiService get() = ApiClient.getApiService(context)

    private val defaultDrawables = listOf(R.drawable.artikel1, R.drawable.artikel2)

    fun getAllArticlesFlow(): Flow<List<Article>> = articleDao.getAllArticlesFlow().map { list ->
        list.map { it.toArticle() }
    }

    suspend fun getArticleById(id: Int): Article? = withContext(Dispatchers.IO) {
        articleDao.getArticleById(id)?.toArticle()
    }

    suspend fun syncArticles(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val localCount = articleDao.getArticleCount()
            if (localCount == 0 && DummyData.articles.isNotEmpty()) {
                val initialEntities = DummyData.articles.map { it.toEntity() }
                articleDao.insertArticles(initialEntities)
            }

            val response = apiService.getArticles()
            if (response.isSuccessful && response.body()?.data != null) {
                val remoteArticles = response.body()!!.data!!
                if (remoteArticles.isNotEmpty()) {
                    val existingIds = articleDao.getAllArticles().map { it.id }.toSet()
                    if (existingIds.isNotEmpty()) {
                        val newlyAdded = remoteArticles.filter { !existingIds.contains(it.id) }
                        if (newlyAdded.isNotEmpty()) {
                            val firstNew = newlyAdded.first()
                            com.cakrawala.digitallibrary.data.sync.CakrawalaNotificationHelper.showNewArticleNotification(
                                context,
                                firstNew.title ?: "Artikel Literasi Baru"
                            )
                        }
                    }

                    val entities = remoteArticles.mapIndexed { index, dto ->
                        val imageUrl = dto.imageUrl ?: dto.image?.let { normalizeUrl(it) }
                        val rawDate = dto.publishedAt ?: "Mei 2025"
                        ArticleEntity(
                            id = dto.id,
                            title = dto.title ?: "Artikel Literasi",
                            date = com.cakrawala.digitallibrary.data.local.entity.formatDateString(rawDate),
                            imageRes = defaultDrawables[index % defaultDrawables.size],
                            imageUrl = imageUrl,
                            summary = dto.summary ?: "Ringkasan artikel tidak tersedia.",
                            content = dto.content ?: "Konten artikel belum tersedia.",
                            createdAt = System.currentTimeMillis()
                        )
                    }

                    articleDao.insertArticles(entities)
                    val remoteIds = remoteArticles.map { it.id }
                    if (remoteIds.isNotEmpty()) {
                        articleDao.deleteArticlesNotIn(remoteIds)
                    }

                    withContext(Dispatchers.Main) {
                        DummyData.articlesState.clear()
                        DummyData.articlesState.addAll(entities.map { it.toArticle() })
                    }

                    Log.d("REPO_SYNC", "Synced ${entities.size} articles into Room")
                    return@withContext Result.success(entities.size)
                }
            }
            Result.success(localCount)
        } catch (e: Exception) {
            Log.w("REPO_SYNC", "Article sync failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun normalizeUrl(url: String): String {
        return ServerConfig.normalizeBackendUrl(url, context).orEmpty()
    }
}
