package com.cakrawala.digitallibrary.data.repository

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.cakrawala.digitallibrary.CakrawalaApplication
import com.cakrawala.digitallibrary.DummyData
import com.cakrawala.digitallibrary.R
import com.cakrawala.digitallibrary.data.remote.api.ServerConfig
import com.cakrawala.digitallibrary.data.local.CakrawalaDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

sealed class DownloadStatus {
    object Idle : DownloadStatus()
    data class Downloading(val progress: Float) : DownloadStatus()
    data class Completed(val file: File) : DownloadStatus()
    data class Failed(val error: String) : DownloadStatus()
}

class PdfDownloadManager(private val context: Context) {

    private val applicationContext = context.applicationContext
    private val bookDao = CakrawalaDatabase.getDatabase(applicationContext).bookDao()
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    private val _downloadStates = MutableStateFlow<Map<Int, DownloadStatus>>(emptyMap())
    val downloadStates: StateFlow<Map<Int, DownloadStatus>> = _downloadStates.asStateFlow()

    private val activeJobs = ConcurrentHashMap<Int, Job>()

    fun getDownloadDir(): File {
        return File(applicationContext.filesDir, "downloaded_books").apply {
            if (!exists()) mkdirs()
        }
    }

    fun getDownloadedFile(bookId: Int): File? {
        val file = File(getDownloadDir(), "book_${bookId}.pdf")
        return if (file.exists() && file.length() > 1000) file else null
    }

    fun isBookDownloaded(bookId: Int): Boolean {
        return getDownloadedFile(bookId) != null
    }

    fun getDownloadStatus(bookId: Int): DownloadStatus {
        if (isBookDownloaded(bookId)) {
            return DownloadStatus.Completed(getDownloadedFile(bookId)!!)
        }
        return _downloadStates.value[bookId] ?: DownloadStatus.Idle
    }

    fun downloadBook(bookId: Int, bookTitle: String, remoteUrl: String? = null) {
        if (isBookDownloaded(bookId)) {
            Log.d("DOWNLOAD_MGR", "Book $bookId is already downloaded.")
            return
        }

        if (activeJobs[bookId]?.isActive == true) {
            Log.d("DOWNLOAD_MGR", "Book $bookId is already downloading.")
            return
        }

        val job = scope.launch {
            updateStatus(bookId, DownloadStatus.Downloading(0.01f))
            try {
                val candidateUrls = mutableListOf<String>()
                val activeBase = ServerConfig.baseUrl(applicationContext).trimEnd('/')
                candidateUrls.add("$activeBase/api/books/$bookId/pdf")

                if (!remoteUrl.isNullOrEmpty()) {
                    ServerConfig.normalizeBackendUrl(remoteUrl, applicationContext)?.let(candidateUrls::add)
                }

                val downloadDir = getDownloadDir()
                val targetFile = File(downloadDir, "book_${bookId}.pdf")
                val tempFile = File(downloadDir, "temp_download_${bookId}_${System.currentTimeMillis()}.tmp")

                var success = false
                var failureReason = "Gagal menghubungi server"

                for (candidate in candidateUrls.distinct()) {
                    try {
                        var currentUrl = candidate
                        var redirects = 0
                        var conn: HttpURLConnection? = null

                        while (redirects < 5) {
                            conn = URL(currentUrl).openConnection() as HttpURLConnection
                            conn.connectTimeout = 15000
                            conn.readTimeout = 30000
                            conn.instanceFollowRedirects = true
                            conn.setRequestProperty("Accept", "application/pdf, */*")

                            val code = conn.responseCode
                            if (code in 300..399) {
                                val loc = conn.getHeaderField("Location")
                                conn.disconnect()
                                if (!loc.isNullOrEmpty()) {
                                    currentUrl = loc
                                    redirects++
                                    continue
                                }
                            }
                            break
                        }

                        if (conn != null && conn.responseCode == 200) {
                            val totalBytes = conn.contentLength.coerceAtLeast(1)
                            var readBytes = 0L

                            conn.inputStream.use { input ->
                                tempFile.outputStream().use { output ->
                                    val buffer = ByteArray(32 * 1024)
                                    var count: Int
                                    while (input.read(buffer).also { count = it } != -1) {
                                        output.write(buffer, 0, count)
                                        readBytes += count
                                        val progress = (readBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.98f)
                                        updateStatus(bookId, DownloadStatus.Downloading(progress))
                                    }
                                }
                            }
                            conn.disconnect()

                            if (tempFile.exists() && tempFile.length() > 500) {
                                if (tempFile.renameTo(targetFile) || copyAndReplace(tempFile, targetFile)) {
                                    success = true
                                    break
                                }
                            }
                        } else {
                            failureReason = "HTTP ${conn?.responseCode}"
                        }
                    } catch (e: Exception) {
                        failureReason = e.message ?: "Koneksi gagal"
                    } finally {
                        if (tempFile.exists()) tempFile.delete()
                    }
                }

                if (success) {
                    bookDao.updateDownloadStatus(bookId, true, targetFile.absolutePath)
                    updateStatus(bookId, DownloadStatus.Completed(targetFile))
                    showDownloadNotification(bookId, bookTitle)
                    Log.d("DOWNLOAD_MGR", "Downloaded book $bookId: ${targetFile.length()} bytes")
                } else {
                    updateStatus(bookId, DownloadStatus.Failed(failureReason))
                }
            } catch (e: Exception) {
                Log.e("DOWNLOAD_MGR", "Download failed for book $bookId: ${e.message}")
                updateStatus(bookId, DownloadStatus.Failed(e.message ?: "Kesalahan unduhan"))
            } finally {
                activeJobs.remove(bookId)
            }
        }

        activeJobs[bookId] = job
    }

    fun cancelDownload(bookId: Int) {
        activeJobs[bookId]?.cancel()
        activeJobs.remove(bookId)
        updateStatus(bookId, DownloadStatus.Idle)
    }

    suspend fun deleteBook(bookId: Int): Boolean = withContext(Dispatchers.IO) {
        val file = getDownloadedFile(bookId)
        var deleted = false
        if (file != null && file.exists()) {
            deleted = file.delete()
        }
        bookDao.updateDownloadStatus(bookId, false, null)
        updateStatus(bookId, DownloadStatus.Idle)
        deleted
    }

    private fun copyAndReplace(src: File, dst: File): Boolean {
        return try {
            src.copyTo(dst, overwrite = true)
            src.delete()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun updateStatus(bookId: Int, status: DownloadStatus) {
        val current = _downloadStates.value.toMutableMap()
        current[bookId] = status
        _downloadStates.value = current
    }

    private fun showDownloadNotification(bookId: Int, title: String) {
        try {
            val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val builder = NotificationCompat.Builder(applicationContext, CakrawalaApplication.CHANNEL_DOWNLOADS)
                .setSmallIcon(R.drawable.logo1)
                .setContentTitle("Buku Berhasil Diunduh")
                .setContentText("\"$title\" kini tersedia untuk dibaca secara offline!")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)

            notificationManager.notify(bookId + 2000, builder.build())
        } catch (e: Exception) {
            Log.w("DOWNLOAD_MGR", "Notification error: ${e.message}")
        }
    }
}
