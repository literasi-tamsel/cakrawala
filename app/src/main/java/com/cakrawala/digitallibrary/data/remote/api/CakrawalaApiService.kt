package com.cakrawala.digitallibrary.data.remote.api

import com.cakrawala.digitallibrary.data.remote.dto.ArticleDto
import com.cakrawala.digitallibrary.data.remote.dto.BannerDto
import com.cakrawala.digitallibrary.data.remote.dto.BaseResponse
import com.cakrawala.digitallibrary.data.remote.dto.BookDto
import com.cakrawala.digitallibrary.data.remote.dto.CategoryDto
import com.cakrawala.digitallibrary.data.remote.dto.HomeDataDto
import com.cakrawala.digitallibrary.data.remote.dto.ShelfResponseDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface CakrawalaApiService {

    @GET("api/home")
    suspend fun getHome(): Response<BaseResponse<HomeDataDto>>

    @GET("api/books")
    suspend fun getBooks(
        @Query("search") search: String? = null,
        @Query("category") category: String? = null,
        @Query("category_id") categoryId: Int? = null,
        @Query("popular") popular: Boolean? = null,
        @Query("recommended") recommended: Boolean? = null
    ): Response<BaseResponse<List<BookDto>>>

    @GET("api/books/{id}")
    suspend fun getBookDetail(
        @Path("id") id: Int
    ): Response<BaseResponse<BookDto>>

    @GET("api/categories")
    suspend fun getCategories(): Response<BaseResponse<List<CategoryDto>>>

    @GET("api/articles")
    suspend fun getArticles(): Response<BaseResponse<List<ArticleDto>>>

    @GET("api/articles/{id}")
    suspend fun getArticleDetail(
        @Path("id") id: Int
    ): Response<BaseResponse<ArticleDto>>

    @GET("api/banners")
    suspend fun getBanners(): Response<BaseResponse<List<BannerDto>>>

    @GET("api/shelf")
    suspend fun getShelf(): Response<BaseResponse<ShelfResponseDto>>

    @POST("api/shelf/wishlist/toggle")
    suspend fun toggleWishlist(
        @Body body: Map<String, Int>
    ): Response<BaseResponse<Map<String, Any>>>

    @POST("api/shelf/progress")
    suspend fun updateProgress(
        @Body body: Map<String, Any>
    ): Response<BaseResponse<Map<String, Any>>>

    @DELETE("api/shelf/reading/{bookId}")
    suspend fun hideReadingBookFromShelf(
        @Path("bookId") bookId: Int
    ): Response<BaseResponse<Map<String, Any>>>

    @POST("api/auth/firebase-login")
    suspend fun firebaseLogin(
        @Body request: com.cakrawala.digitallibrary.data.remote.dto.FirebaseLoginRequest
    ): Response<BaseResponse<com.cakrawala.digitallibrary.data.remote.dto.AuthResponseData>>
}
