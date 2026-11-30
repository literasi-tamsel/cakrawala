package com.cakrawala.digitallibrary.data.remote.api

import android.content.Context
import android.util.Log
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    private const val TAG = "API_CLIENT"
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun getBaseUrl(): String {
        return ServerConfig.baseUrl(appContext)
    }

    private fun getAuthToken(): String? {
        val context = appContext ?: return null
        val userToken = com.cakrawala.digitallibrary.DummyData.currentUser?.token
        if (!userToken.isNullOrEmpty()) return userToken

        val authPrefs = context.getSharedPreferences("cakrawala_auth_prefs", Context.MODE_PRIVATE)
        return authPrefs.getString("auth_token", null)
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()

        builder.header("Accept", "application/json")

        val token = getAuthToken()
        if (!token.isNullOrEmpty() && !original.headers.names().contains("Authorization")) {
            builder.header("Authorization", "Bearer $token")
        }

        chain.proceed(builder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d(TAG, message)
    }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(45, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    private var currentRetrofit: Retrofit? = null
    private var cachedBaseUrl: String? = null
    private var apiService: CakrawalaApiService? = null

    @Synchronized
    fun getApiService(context: Context? = null): CakrawalaApiService {
        if (context != null && appContext == null) {
            init(context)
        }

        val baseUrl = getBaseUrl()
        if (apiService != null && cachedBaseUrl == baseUrl) {
            return apiService!!
        }

        cachedBaseUrl = baseUrl
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        currentRetrofit = retrofit
        val service = retrofit.create(CakrawalaApiService::class.java)
        apiService = service
        return service
    }
}
