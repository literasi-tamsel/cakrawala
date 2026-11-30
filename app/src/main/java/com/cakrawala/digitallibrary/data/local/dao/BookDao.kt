package com.cakrawala.digitallibrary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.cakrawala.digitallibrary.data.local.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY id ASC")
    fun getAllBooksFlow(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY id ASC")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: Int): BookEntity?

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    fun getBookByIdFlow(id: Int): Flow<BookEntity?>

    @Query("SELECT * FROM books ORDER BY isRecommended DESC, rating DESC, id DESC LIMIT 5")
    fun getRecommendedBooksFlow(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE category = :category AND id != :excludeBookId ORDER BY rating DESC, id DESC LIMIT 10")
    fun getBooksByCategoryFlow(category: String, excludeBookId: Int): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY isPopular DESC, id DESC LIMIT 5")
    fun getPopularBooksFlow(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE isWishlist = 1 ORDER BY id ASC")
    fun getWishlistBooksFlow(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE isInReadingHistory = 1 ORDER BY lastReadTimestamp DESC")
    fun getReadingHistoryBooksFlow(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%' OR synopsis LIKE '%' || :query || '%' ORDER BY id DESC")
    fun searchBooksFlow(query: String): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%' OR synopsis LIKE '%' || :query || '%' ORDER BY id DESC")
    suspend fun searchBooks(query: String): List<BookEntity>

    @Query("SELECT * FROM books ORDER BY id DESC LIMIT :limit OFFSET :offset")
    suspend fun getPagedBooks(limit: Int, offset: Int): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET isWishlist = :isWishlist WHERE id = :bookId")
    suspend fun updateWishlistStatus(bookId: Int, isWishlist: Boolean)

    @Query("UPDATE books SET progress = :progress, isInReadingHistory = 1, lastReadPage = :page, totalPages = :totalPages, pages = :pageCountLabel, isPdfPageCountVerified = 1, lastReadTimestamp = :timestamp WHERE id = :bookId")
    suspend fun updateReadingProgress(
        bookId: Int,
        progress: Int,
        page: Int,
        totalPages: Int,
        pageCountLabel: String,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("UPDATE books SET pages = :pageCountLabel, totalPages = :totalPages, isPdfPageCountVerified = 1 WHERE id = :bookId")
    suspend fun updatePdfPageCount(bookId: Int, totalPages: Int, pageCountLabel: String)

    @Query("UPDATE books SET isInReadingHistory = 0 WHERE id = :bookId")
    suspend fun hideReadingBook(bookId: Int)

    @Query("UPDATE books SET isDownloaded = :isDownloaded, localPdfPath = :localPath WHERE id = :bookId")
    suspend fun updateDownloadStatus(bookId: Int, isDownloaded: Boolean, localPath: String?)

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getBookCount(): Int

    @Query("DELETE FROM books WHERE id NOT IN (:validIds)")
    suspend fun deleteBooksNotIn(validIds: List<Int>)

    @Query("DELETE FROM books")
    suspend fun clearAll()
}
