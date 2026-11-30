package com.cakrawala.digitallibrary.data.remote.dto

import com.google.gson.annotations.SerializedName

data class BaseResponse<T>(
    @SerializedName("status") val status: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: T? = null
)

data class HomeDataDto(
    @SerializedName("banners") val banners: List<BannerDto>? = null,
    @SerializedName("recommended_books") val recommendedBooks: List<BookDto>? = null,
    @SerializedName("popular_books") val popularBooks: List<BookDto>? = null,
    @SerializedName("new_books") val newBooks: List<BookDto>? = null,
    @SerializedName("articles") val articles: List<ArticleDto>? = null,
    @SerializedName("categories") val categories: List<CategoryDto>? = null
)

data class BookDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String? = null,
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("author") val author: String? = null,
    @SerializedName("publisher") val publisher: String? = null,
    @SerializedName("publication_year") val publicationYear: Any? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("category_id") val categoryId: Int? = null,
    @SerializedName("rating") val rating: Double? = null,
    @SerializedName("pages") val pages: String? = null,
    @SerializedName("size") val size: String? = null,
    @SerializedName("synopsis") val synopsis: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("pdf_url") val pdfUrl: String? = null,
    @SerializedName("file_url") val fileUrl: String? = null,
    @SerializedName("is_popular") val isPopular: Boolean? = null,
    @SerializedName("is_recommended") val isRecommended: Boolean? = null,
    @SerializedName("is_new_collection") val isNewCollection: Boolean? = null
)

data class CategoryDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("books_count") val booksCount: Int? = null
)

data class ArticleDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String? = null,
    @SerializedName("summary") val summary: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("image") val image: String? = null,
    @SerializedName("published_at") val publishedAt: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class BannerDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String? = null,
    @SerializedName("subtitle") val subtitle: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("link_url") val linkUrl: String? = null
)

data class ShelfResponseDto(
    @SerializedName("reading") val reading: List<ShelfItemDto>? = null,
    @SerializedName("wishlist") val wishlist: List<ShelfItemDto>? = null
)

data class ShelfItemDto(
    @SerializedName("id") val id: Int,
    @SerializedName("book_id") val bookId: Int,
    @SerializedName("type") val type: String,
    @SerializedName("last_page_read") val lastPageRead: Int? = null,
    @SerializedName("progress_percentage") val progressPercentage: Int? = null,
    @SerializedName("book") val book: BookDto? = null
)
