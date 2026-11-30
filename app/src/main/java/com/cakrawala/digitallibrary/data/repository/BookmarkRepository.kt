package com.cakrawala.digitallibrary.data.repository

import android.content.Context
import android.util.Log
import com.cakrawala.digitallibrary.DummyData
import com.cakrawala.digitallibrary.PageBookmark
import com.cakrawala.digitallibrary.data.local.CakrawalaDatabase
import com.cakrawala.digitallibrary.data.local.dao.BookmarkDao
import com.cakrawala.digitallibrary.data.local.entity.BookmarkEntity
import com.cakrawala.digitallibrary.data.local.entity.toEntity
import com.cakrawala.digitallibrary.data.local.entity.toPageBookmark
import com.cakrawala.digitallibrary.data.remote.api.ApiClient
import com.cakrawala.digitallibrary.data.remote.api.CakrawalaApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class BookmarkRepository(
    private val context: Context,
    private val bookmarkDao: BookmarkDao = CakrawalaDatabase.getDatabase(context).bookmarkDao(),
    private val apiService: CakrawalaApiService = ApiClient.getApiService(context)
) {

    init {
        migrateFromSharedPreferences()
    }

    private fun migrateFromSharedPreferences() {
        val prefs = context.getSharedPreferences("cakrawala_bookmarks_prefs", Context.MODE_PRIVATE)
        val isMigrated = prefs.getBoolean("is_migrated_to_room", false)
        if (isMigrated) return

        val jsonStr = prefs.getString("saved_bookmarks_json", null) ?: return
        try {
            val array = JSONArray(jsonStr)
            val list = mutableListOf<BookmarkEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val bookId = obj.optInt("bookId")
                val pageNumber = obj.optInt("pageNumber", 1)
                val totalPages = obj.optInt("totalPages", 100)
                val pct = obj.optInt("percentage", 1)
                val title = obj.optString("bookTitle", "Buku")
                val id = obj.optString("id", UUID.randomUUID().toString())
                val timestamp = obj.optLong("timestamp", System.currentTimeMillis())

                list.add(
                    BookmarkEntity(
                        id = id,
                        bookId = bookId,
                        bookTitle = title,
                        pageNumber = pageNumber,
                        totalPages = totalPages,
                        percentage = pct,
                        timestamp = timestamp
                    )
                )
            }

            if (list.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    bookmarkDao.insertBookmarks(list)
                    prefs.edit().putBoolean("is_migrated_to_room", true).apply()
                    Log.d("BOOKMARK_REPO", "Migrated ${list.size} bookmarks from SharedPreferences to Room")
                }
            } else {
                prefs.edit().putBoolean("is_migrated_to_room", true).apply()
            }
        } catch (e: Exception) {
            Log.e("BOOKMARK_REPO", "Migration error: ${e.message}", e)
        }
    }

    fun getAllBookmarksFlow(): Flow<List<PageBookmark>> = bookmarkDao.getAllBookmarksFlow().map { list ->
        list.map { it.toPageBookmark() }
    }

    fun getBookmarksForBookFlow(bookId: Int): Flow<List<PageBookmark>> =
        bookmarkDao.getBookmarksForBookFlow(bookId).map { list ->
            list.map { it.toPageBookmark() }
        }

    suspend fun getBookmarksForBook(bookId: Int): List<PageBookmark> = withContext(Dispatchers.IO) {
        bookmarkDao.getBookmarksForBook(bookId).map { it.toPageBookmark() }
    }

    suspend fun isPageBookmarked(bookId: Int, pageNumber: Int): Boolean = withContext(Dispatchers.IO) {
        bookmarkDao.getBookmark(bookId, pageNumber) != null
    }

    suspend fun toggleBookmark(
        bookId: Int,
        bookTitle: String,
        pageNumber: Int,
        totalPages: Int
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = bookmarkDao.getBookmark(bookId, pageNumber)
        val isAdded: Boolean
        if (existing != null) {
            bookmarkDao.deleteBookmark(bookId, pageNumber)
            isAdded = false
        } else {
            val pct = ((pageNumber.toFloat() / totalPages.coerceAtLeast(1).toFloat()) * 100).toInt().coerceIn(1, 100)
            val newBookmark = BookmarkEntity(
                id = UUID.randomUUID().toString(),
                bookId = bookId,
                bookTitle = bookTitle,
                pageNumber = pageNumber,
                totalPages = totalPages,
                percentage = pct,
                timestamp = System.currentTimeMillis()
            )
            bookmarkDao.insertBookmark(newBookmark)
            isAdded = true
        }

        // Keep legacy DummyData state synced
        withContext(Dispatchers.Main) {
            DummyData.toggleBookmark(bookId, bookTitle, pageNumber, totalPages)
        }

        isAdded
    }

    suspend fun deleteBookmarkById(id: String) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteBookmarkById(id)
        withContext(Dispatchers.Main) {
            DummyData.removeBookmark(id)
        }
    }
}
