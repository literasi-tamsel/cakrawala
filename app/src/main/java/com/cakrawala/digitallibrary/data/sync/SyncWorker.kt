package com.cakrawala.digitallibrary.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cakrawala.digitallibrary.data.repository.ArticleRepository
import com.cakrawala.digitallibrary.data.repository.BannerRepository
import com.cakrawala.digitallibrary.data.repository.BookRepository
import com.cakrawala.digitallibrary.data.repository.CategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        Log.d("SYNC_WORKER", "SyncWorker starting background synchronization...")
        try {
            val bookRepo = BookRepository(applicationContext)
            val catRepo = CategoryRepository(applicationContext)
            val articleRepo = ArticleRepository(applicationContext)
            val bannerRepo = BannerRepository(applicationContext)

            bookRepo.syncBooks()
            catRepo.syncCategories()
            articleRepo.syncArticles()
            bannerRepo.syncBanners()

            Log.d("SYNC_WORKER", "SyncWorker completed successfully.")
            Result.success()
        } catch (e: Exception) {
            Log.w("SYNC_WORKER", "SyncWorker failed: ${e.message}")
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
