package com.cakrawala.digitallibrary

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.util.DebugLogger
import com.cakrawala.digitallibrary.data.remote.api.ApiClient
import com.cakrawala.digitallibrary.data.sync.SyncManager

class CakrawalaApplication : Application(), ImageLoaderFactory {

    companion object {
        const val CHANNEL_NEW_CONTENT = "channel_cakrawala_new_content"
        const val CHANNEL_DOWNLOADS = "channel_cakrawala_downloads"
        lateinit var instance: CakrawalaApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        ApiClient.init(this)
        createNotificationChannels()

        // Inisialisasi background sync
        try {
            val syncManager = SyncManager(this)
            syncManager.syncAll()
        } catch (e: Exception) {
            Log.w("CAKRAWALA_APP", "SyncManager initialization note: ${e.message}")
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024) // 100 MB disk cache untuk cover dan gambar
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val contentChannel = NotificationChannel(
                CHANNEL_NEW_CONTENT,
                "Koleksi & Artikel Baru",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifikasi saat ada buku rekomendasi atau artikel literasi terbaru"
                enableLights(true)
                enableVibration(true)
            }

            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                "Unduhan Buku",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifikasi status unduhan buku offline"
            }

            notificationManager.createNotificationChannel(contentChannel)
            notificationManager.createNotificationChannel(downloadChannel)
        }
    }
}
