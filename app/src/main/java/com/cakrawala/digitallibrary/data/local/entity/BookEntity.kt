package com.cakrawala.digitallibrary.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import com.cakrawala.digitallibrary.Book
import com.cakrawala.digitallibrary.R

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey
    val id: Int,
    val title: String,
    val author: String,
    val rating: Double = 4.3,
    val imageRes: Int = 0,
    val coverUrl: String? = null,
    val pdfUrl: String? = null,
    val pages: String = "124 Halaman",
    val size: String = "25.6 MB",
    val category: String = "Fiksi",
    val synopsis: String = "",
    val progress: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val isInReadingHistory: Boolean = false,
    val isWishlist: Boolean = false,
    val isRecommended: Boolean = false,
    val isPopular: Boolean = false,
    val lastReadPage: Int = 1,
    val totalPages: Int = 1,
    @ColumnInfo(defaultValue = "0")
    val isPdfPageCountVerified: Boolean = false,
    val lastReadTimestamp: Long = 0L,
    val isDownloaded: Boolean = false,
    val localPdfPath: String? = null,
    val lastSyncedAt: Long = System.currentTimeMillis()
)

fun BookEntity.toBook(): Book = Book(
    id = id,
    title = title,
    author = author,
    rating = rating,
    imageRes = if (imageRes != 0) imageRes else R.drawable.buku1,
    coverUrl = coverUrl,
    pdfUrl = pdfUrl,
    pages = pages,
    size = size,
    category = category,
    synopsis = synopsis.ifEmpty { "Sinopsis buku ini belum tersedia. Jelajahi keindahan cerita melalui lembaran visual yang mendalam." },
    progress = progress,
    isWishlist = isWishlist,
    isRecommended = isRecommended,
    isPopular = isPopular
)

fun Book.toEntity(
    lastReadPage: Int = 1,
    totalPages: Int = 1,
    lastReadTimestamp: Long = 0L,
    isDownloaded: Boolean = false,
    localPdfPath: String? = null
): BookEntity = BookEntity(
    id = id,
    title = title,
    author = author,
    rating = rating,
    imageRes = imageRes,
    coverUrl = coverUrl,
    pdfUrl = pdfUrl,
    pages = pages,
    size = size,
    category = category,
    synopsis = synopsis,
    progress = progress,
    isInReadingHistory = progress > 0,
    isWishlist = isWishlist,
    isRecommended = isRecommended,
    isPopular = isPopular,
    lastReadPage = lastReadPage,
    totalPages = totalPages,
    lastReadTimestamp = lastReadTimestamp,
    isDownloaded = isDownloaded,
    localPdfPath = localPdfPath
)
