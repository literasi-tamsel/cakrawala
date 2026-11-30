package com.cakrawala.digitallibrary.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cakrawala.digitallibrary.Article
import com.cakrawala.digitallibrary.R

fun formatDateString(rawDate: String?): String {
    if (rawDate.isNullOrBlank()) return "Mei 2025"
    return try {
        val clean = if (rawDate.contains("T")) rawDate.substringBefore("T") else rawDate.substringBefore(" ")
        val parts = clean.split("-")
        if (parts.size == 3) {
            val year = parts[0]
            val monthInt = parts[1].toIntOrNull() ?: 0
            val dayInt = parts[2].toIntOrNull() ?: parts[2]
            val months = listOf("", "Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Ags", "Sep", "Okt", "Nov", "Des")
            val monthName = if (monthInt in 1..12) months[monthInt] else parts[1]
            "$dayInt $monthName $year"
        } else {
            rawDate
        }
    } catch (e: Exception) {
        rawDate
    }
}

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey
    val id: Int,
    val title: String,
    val date: String,
    val imageRes: Int = 0,
    val imageUrl: String? = null,
    val summary: String = "",
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

fun ArticleEntity.toArticle(): Article = Article(
    id = id,
    title = title,
    date = formatDateString(date),
    imageRes = if (imageRes != 0) imageRes else R.drawable.artikel1,
    imageUrl = imageUrl,
    summary = summary.ifEmpty { "Ringkasan artikel tidak tersedia." },
    content = content.ifEmpty { "Konten artikel belum tersedia." }
)

fun Article.toEntity(): ArticleEntity = ArticleEntity(
    id = id,
    title = title,
    date = formatDateString(date),
    imageRes = imageRes,
    imageUrl = imageUrl,
    summary = summary,
    content = content
)
