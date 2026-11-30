package com.cakrawala.digitallibrary.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cakrawala.digitallibrary.PageBookmark

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey
    val id: String,
    val bookId: Int,
    val bookTitle: String,
    val pageNumber: Int,
    val totalPages: Int,
    val percentage: Int,
    val timestamp: Long = System.currentTimeMillis()
)

fun BookmarkEntity.toPageBookmark(): PageBookmark = PageBookmark(
    id = id,
    bookId = bookId,
    bookTitle = bookTitle,
    pageNumber = pageNumber,
    totalPages = totalPages,
    percentage = percentage,
    timestamp = timestamp
)

fun PageBookmark.toEntity(): BookmarkEntity = BookmarkEntity(
    id = id,
    bookId = bookId,
    bookTitle = bookTitle,
    pageNumber = pageNumber,
    totalPages = totalPages,
    percentage = percentage,
    timestamp = timestamp
)
