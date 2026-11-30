package com.cakrawala.digitallibrary.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cakrawala.digitallibrary.data.repository.ArticleRepository
import com.cakrawala.digitallibrary.data.repository.BannerRepository
import com.cakrawala.digitallibrary.data.repository.BookRepository
import com.cakrawala.digitallibrary.data.repository.CategoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class SyncManager(private val context: Context) {

    private val applicationContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val networkMonitor = NetworkMonitor(applicationContext)

    private val bookRepository by lazy { BookRepository(applicationContext) }
    private val categoryRepository by lazy { CategoryRepository(applicationContext) }
    private val articleRepository by lazy { ArticleRepository(applicationContext) }
    private val bannerRepository by lazy { BannerRepository(applicationContext) }

    init {
        observeNetworkChanges()
        schedulePeriodicSync()
    }

    private fun observeNetworkChanges() {
        scope.launch {
            networkMonitor.isOnline
                .collectLatest { online ->
                    if (online) {
                        Log.d("SYNC_MANAGER", "Internet connection restored. Triggering automatic sync...")
                        syncAll()
                    } else {
                        Log.d("SYNC_MANAGER", "Device is offline. Serving all content from local Room DB.")
                    }
                }
        }
    }

    fun syncAll(onComplete: ((Boolean) -> Unit)? = null) {
        scope.launch {
            try {
                Log.d("SYNC_MANAGER", "syncAll: Starting synchronous data sync...")
                bookRepository.syncBooks()
                categoryRepository.syncCategories()
                articleRepository.syncArticles()
                bannerRepository.syncBanners()
                Log.d("SYNC_MANAGER", "syncAll: Sync finished successfully.")
                onComplete?.invoke(true)
            } catch (e: Exception) {
                Log.w("SYNC_MANAGER", "syncAll: Sync finished with note: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    fun triggerOneTimeWork() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            "CakrawalaOneTimeSync",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun schedulePeriodicSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "CakrawalaPeriodicSync",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
