package com.cakrawala.digitallibrary.data.repository

import android.content.Context
import android.util.Log
import com.cakrawala.digitallibrary.Book
import com.cakrawala.digitallibrary.DummyData
import com.cakrawala.digitallibrary.R
import com.cakrawala.digitallibrary.data.local.CakrawalaDatabase
import com.cakrawala.digitallibrary.data.remote.api.ServerConfig
import com.cakrawala.digitallibrary.data.local.dao.BookDao
import com.cakrawala.digitallibrary.data.local.entity.BookEntity
import com.cakrawala.digitallibrary.data.local.entity.toBook
import com.cakrawala.digitallibrary.data.local.entity.toEntity
import com.cakrawala.digitallibrary.data.remote.api.ApiClient
import com.cakrawala.digitallibrary.data.remote.api.CakrawalaApiService
import com.cakrawala.digitallibrary.data.remote.dto.BookDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookRepository(
    private val context: Context,
    private val bookDao: BookDao = CakrawalaDatabase.getDatabase(context).bookDao()
) {
    private val apiService: CakrawalaApiService get() = ApiClient.getApiService(context)

    private val defaultDrawables = listOf(
        R.drawable.buku1,
        R.drawable.buku2,
        R.drawable.buku3,
        R.drawable.buku4,
        R.drawable.buku5,
        R.drawable.buku6,
        R.drawable.buku7,
        R.drawable.buku8
    )

    fun getAllBooksFlow(): Flow<List<Book>> = bookDao.getAllBooksFlow().map { entities ->
        entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    }

    fun getRecommendedBooksFlow(): Flow<List<Book>> = bookDao.getRecommendedBooksFlow().map { entities ->
        entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    }

    fun getBooksByCategoryFlow(category: String, excludeBookId: Int = -1): Flow<List<Book>> =
        bookDao.getBooksByCategoryFlow(category, excludeBookId).map { entities ->
            entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
        }

    fun getPopularBooksFlow(): Flow<List<Book>> = bookDao.getPopularBooksFlow().map { entities ->
        entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    }

    fun getWishlistBooksFlow(): Flow<List<Book>> = bookDao.getWishlistBooksFlow().map { entities ->
        entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    }

    fun getReadingHistoryBooksFlow(): Flow<List<Book>> = bookDao.getReadingHistoryBooksFlow().map { entities ->
        entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    }

    fun searchBooksFlow(query: String): Flow<List<Book>> = bookDao.searchBooksFlow(query).map { entities ->
        entities.map { it.toBook() }.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    }

    suspend fun searchBooksLocalAndServer(query: String): List<Book> = withContext(Dispatchers.IO) {
        val local = bookDao.searchBooks(query).map { it.toBook() }
        try {
            val response = apiService.getBooks(search = query)
            if (response.isSuccessful && response.body()?.data != null) {
                val remoteDtos = response.body()!!.data!!
                val remoteBooks = remoteDtos.mapIndexed { index, dto ->
                    Book(
                        id = dto.id,
                        title = dto.title ?: "Buku",
                        author = dto.author ?: "Penulis",
                        rating = dto.rating ?: 4.3,
                        imageRes = defaultDrawables[index % defaultDrawables.size],
                        coverUrl = dto.coverUrl?.let { normalizeUrl(it) },
                        pdfUrl = (dto.pdfUrl ?: dto.fileUrl)?.let { normalizeUrl(it) },
                        pages = dto.pages ?: "124 Halaman",
                        size = dto.size ?: "25.6 MB",
                        category = dto.category ?: "Umum",
                        synopsis = dto.synopsis ?: ""
                    )
                }
                (local + remoteBooks).distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
            } else {
                local
            }
        } catch (e: Exception) {
            local
        }
    }

    suspend fun getPagedBooks(page: Int, perPage: Int): List<Book> = withContext(Dispatchers.IO) {
        val offset = (page - 1).coerceAtLeast(0) * perPage
        bookDao.getPagedBooks(perPage, offset).map { it.toBook() }
    }

    suspend fun getBookById(id: Int): Book? = withContext(Dispatchers.IO) {
        bookDao.getBookById(id)?.toBook()
    }

    suspend fun getBookEntity(id: Int): BookEntity? = withContext(Dispatchers.IO) {
        bookDao.getBookById(id)
    }

    suspend fun updateDownloadStatus(bookId: Int, isDownloaded: Boolean, localPath: String?) = withContext(Dispatchers.IO) {
        bookDao.updateDownloadStatus(bookId, isDownloaded, localPath)
        Log.d("REPO_SYNC", "Updated download status for book $bookId: downloaded=$isDownloaded, path=$localPath")
    }

    suspend fun deleteDownloadedPdf(bookId: Int): Boolean = withContext(Dispatchers.IO) {
        val booksDir = java.io.File(context.filesDir, "downloaded_books")
        val file = java.io.File(booksDir, "book_${bookId}.pdf")
        var deleted = false
        if (file.exists()) {
            deleted = file.delete()
        }
        bookDao.updateDownloadStatus(bookId, false, null)
        Log.d("REPO_DOWNLOAD", "Deleted downloaded PDF for book $bookId. Success: $deleted")
        deleted
    }

    suspend fun isBookDownloaded(bookId: Int): Boolean = withContext(Dispatchers.IO) {
        val booksDir = java.io.File(context.filesDir, "downloaded_books")
        val file = java.io.File(booksDir, "book_${bookId}.pdf")
        file.exists() && file.length() > 1000
    }

    fun getDownloadedBooksStorageSize(): Long {
        val booksDir = java.io.File(context.filesDir, "downloaded_books")
        if (!booksDir.exists()) return 0L
        return booksDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun getBookByIdFlow(id: Int): Flow<Book?> = bookDao.getBookByIdFlow(id).map { it?.toBook() }

    /**
     * Cache-First Sync:
     * - Checks Room first; if completely empty on cold start, seeds initial data from DummyData
     * - Contacts Laravel API to fetch the latest catalogue
     * - Merges data while strictly preserving user's wishlist and reading progress
     */
    suspend fun syncBooks(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            // Seed initial data if database is empty so offline experience works immediately
            val localCount = bookDao.getBookCount()
            if (localCount == 0 && DummyData.allBooks.isNotEmpty()) {
                val initialEntities = DummyData.allBooks.mapIndexed { index, b ->
                    val lastPage = DummyData.getLastReadPage(context, b.id)
                    b.toEntity(
                        lastReadPage = lastPage,
                        totalPages = 1,
                        lastReadTimestamp = if (b.progress > 0) System.currentTimeMillis() else 0L
                    )
                }
                bookDao.insertBooks(initialEntities)
                Log.d("REPO_SYNC", "Initial seeded ${initialEntities.size} books into Room")
            }

            val response = apiService.getBooks()
            if (response.isSuccessful && response.body()?.data != null) {
                val remoteBooks = response.body()!!.data!!
                if (remoteBooks.isNotEmpty()) {
                    val currentEntities = bookDao.getAllBooks().associateBy { it.id }

                    // Deteksi buku baru untuk Push Notification
                    if (currentEntities.isNotEmpty()) {
                        val newlyAdded = remoteBooks.filter { !currentEntities.containsKey(it.id) }
                        if (newlyAdded.isNotEmpty()) {
                            val firstNew = newlyAdded.first()
                            com.cakrawala.digitallibrary.data.sync.CakrawalaNotificationHelper.showNewBookNotification(
                                context,
                                firstNew.title ?: "Buku Baru",
                                firstNew.author ?: "Penulis"
                            )
                        }
                    }

                    // Deduplikasi data remote
                    val uniqueRemote = remoteBooks.distinctBy { it.id }.distinctBy { it.title?.trim()?.lowercase() }

                    val entitiesToInsert = uniqueRemote.mapIndexed { index, dto ->
                        val existing = currentEntities[dto.id]
                        val rawCover = dto.coverUrl?.let { normalizeUrl(it) }
                        val rawPdf = (dto.pdfUrl ?: dto.fileUrl)?.let { normalizeUrl(it) }

                        BookEntity(
                            id = dto.id,
                            title = dto.title ?: "Buku Tanpa Judul",
                            author = dto.author ?: "Penulis",
                            rating = dto.rating ?: 4.3,
                            imageRes = defaultDrawables[index % defaultDrawables.size],
                            coverUrl = rawCover,
                            pdfUrl = rawPdf,
                            pages = existing?.takeIf { it.isPdfPageCountVerified && it.pdfUrl == rawPdf }?.pages
                                ?: dto.pages
                                ?: "124 Halaman",
                            size = dto.size ?: "25.6 MB",
                            category = dto.category ?: "Umum",
                            synopsis = dto.synopsis ?: "",
                            progress = existing?.progress ?: 0,
                            isInReadingHistory = existing?.isInReadingHistory ?: false,
                            isWishlist = existing?.isWishlist ?: false,
                            isRecommended = dto.isRecommended ?: false,
                            isPopular = dto.isPopular ?: false,
                            lastReadPage = existing?.lastReadPage ?: 1,
                            totalPages = existing?.totalPages ?: 1,
                            isPdfPageCountVerified = existing?.let {
                                it.isPdfPageCountVerified && it.pdfUrl == rawPdf
                            } ?: false,
                            lastReadTimestamp = existing?.lastReadTimestamp ?: 0L,
                            isDownloaded = existing?.isDownloaded ?: false,
                            localPdfPath = existing?.localPdfPath,
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    }

                    bookDao.insertBooks(entitiesToInsert)

                    // Hapus buku yang sudah dihapus dari server agar data selalu sinkron dengan CMS
                    val remoteIds = uniqueRemote.map { it.id }
                    if (remoteIds.isNotEmpty()) {
                        bookDao.deleteBooksNotIn(remoteIds)
                    }

                    // Synchronize in-memory DummyData state for backward compatibility
                    val mapped = entitiesToInsert.map { it.toBook() }
                    withContext(Dispatchers.Main) {
                        DummyData.allBooksState.clear()
                        DummyData.allBooksState.addAll(mapped)
                    }

                    Log.d("REPO_SYNC", "Synced ${entitiesToInsert.size} books from Laravel to Room")
                    return@withContext Result.success(entitiesToInsert.size)
                }
            }
            Result.success(localCount)
        } catch (e: Exception) {
            Log.w("REPO_SYNC", "Book sync failed (offline or cold-start): ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun toggleWishlist(bookId: Int): Boolean = withContext(Dispatchers.IO) {
        val currentBook = bookDao.getBookById(bookId)
        val newStatus = if (currentBook != null) !currentBook.isWishlist else true

        bookDao.updateWishlistStatus(bookId, newStatus)

        // Update DummyData legacy state
        withContext(Dispatchers.Main) {
            val idx = DummyData.allBooksState.indexOfFirst { it.id == bookId }
            if (idx != -1) {
                DummyData.allBooksState[idx] = DummyData.allBooksState[idx].copy(isWishlist = newStatus)
            }
        }

        // Sync with Laravel API asynchronously if authenticated
        val token = DummyData.currentUser?.token
        if (!token.isNullOrEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    apiService.toggleWishlist(mapOf("book_id" to bookId))
                    Log.d("REPO_SYNC", "Wishlist toggled remotely for book $bookId -> $newStatus")
                } catch (e: Exception) {
                    Log.w("REPO_SYNC", "Failed to sync wishlist to server: ${e.message}")
                }
            }
        }

        newStatus
    }

    suspend fun updateReadingProgress(
        bookId: Int,
        page: Int,
        totalPages: Int
    ) = withContext(Dispatchers.IO) {
        val validTotal = totalPages.coerceAtLeast(1)
        val safePage = page.coerceIn(1, validTotal)
        val progressPercent = ((safePage.toFloat() / validTotal.toFloat()) * 100).toInt().coerceIn(1, 100)
        val timestamp = System.currentTimeMillis()

        // 1. Update Room DB (Single Source of Truth)
        bookDao.updateReadingProgress(
            bookId = bookId,
            progress = progressPercent,
            page = safePage,
            totalPages = validTotal,
            pageCountLabel = "$validTotal Halaman",
            timestamp = timestamp
        )

        // 2. Update legacy SharedPreferences & DummyData for backward safety
        DummyData.saveLastReadPage(context, bookId, safePage, validTotal)

        Log.d("REPO_SYNC", "Updated reading progress for book $bookId: page $safePage/$validTotal ($progressPercent%)")
    }

    suspend fun updatePdfPageCount(bookId: Int, totalPages: Int) = withContext(Dispatchers.IO) {
        val verifiedPageCount = totalPages.coerceAtLeast(1)
        val pageCountLabel = "$verifiedPageCount Halaman"
        val existingBook = bookDao.getBookById(bookId)
        if (existingBook != null) {
            bookDao.updatePdfPageCount(bookId, verifiedPageCount, pageCountLabel)
        } else {
            DummyData.allBooks.find { it.id == bookId }?.let { book ->
                bookDao.insertBook(
                    book.toEntity(totalPages = verifiedPageCount).copy(
                        pages = pageCountLabel,
                        isPdfPageCountVerified = true
                    )
                )
            }
        }

        withContext(Dispatchers.Main) {
            val bookIndex = DummyData.allBooksState.indexOfFirst { it.id == bookId }
            if (bookIndex >= 0) {
                DummyData.allBooksState[bookIndex] = DummyData.allBooksState[bookIndex].copy(pages = pageCountLabel)
            }
        }
    }

    suspend fun verifyLocalPdfPageCount(bookId: Int) = withContext(Dispatchers.IO) {
        try {
            val booksDir = java.io.File(context.filesDir, "downloaded_books")
            val pdfFile = java.io.File(booksDir, "book_${bookId}.pdf")
            val cacheFile = java.io.File(context.cacheDir, "book_${bookId}.pdf")
            val targetFile = if (pdfFile.exists() && pdfFile.length() > 1000) pdfFile else if (cacheFile.exists() && cacheFile.length() > 1000) cacheFile else null

            if (targetFile != null) {
                android.os.ParcelFileDescriptor.open(targetFile, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    android.graphics.pdf.PdfRenderer(pfd).use { renderer ->
                        val pageCount = renderer.pageCount
                        if (pageCount > 0) {
                            updatePdfPageCount(bookId, pageCount)
                        }
                    }
                }
            }
        } catch (e: Throwable) {
            Log.w("PDF_VERIFY", "Could not verify PDF page count for book $bookId: ${e.message}")
        }
    }

    suspend fun hideReadingBookFromShelf(bookId: Int): Boolean = withContext(Dispatchers.IO) {
        bookDao.hideReadingBook(bookId)

        val token = DummyData.currentUser?.token
        if (token.isNullOrEmpty()) {
            return@withContext true
        }

        try {
            val response = apiService.hideReadingBookFromShelf(bookId)
            response.isSuccessful
        } catch (exception: Exception) {
            Log.w("REPO_SYNC", "Failed to remove reading shelf item $bookId from server: ${exception.message}")
            false
        }
    }

    fun getAppCacheSizeBytes(): Long {
        var size = 0L
        val imgCache = java.io.File(context.cacheDir, "image_cache")
        if (imgCache.exists()) {
            size += imgCache.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        val tempFiles = context.cacheDir.listFiles()
        tempFiles?.filter { it.isFile && (it.name.endsWith(".tmp") || it.name.endsWith(".pdf")) }?.forEach {
            size += it.length()
        }
        return size
    }

    suspend fun clearAppCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        val imgCache = java.io.File(context.cacheDir, "image_cache")
        if (imgCache.exists()) {
            freed += imgCache.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            imgCache.deleteRecursively()
        }
        val tempFiles = context.cacheDir.listFiles()
        tempFiles?.filter { it.isFile && (it.name.endsWith(".tmp") || it.name.endsWith(".pdf")) }?.forEach {
            freed += it.length()
            it.delete()
        }
        freed
    }

    private fun normalizeUrl(url: String): String {
        return ServerConfig.normalizeBackendUrl(url, context).orEmpty()
    }
}
