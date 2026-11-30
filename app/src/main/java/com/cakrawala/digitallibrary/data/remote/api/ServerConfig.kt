package com.cakrawala.digitallibrary.data.remote.api

import android.content.Context
import com.cakrawala.digitallibrary.BuildConfig

object ServerConfig {
    const val SERVER_PREFERENCES = "cakrawala_server_prefs"
    const val SERVER_BASE_URL_KEY = "server_base_url"

    val productionBaseUrl: String
        get() = BuildConfig.BASE_URL.ensureTrailingSlash()

    fun baseUrl(context: Context? = null): String {
        if (!BuildConfig.ALLOW_CUSTOM_SERVER) {
            context?.getSharedPreferences(SERVER_PREFERENCES, Context.MODE_PRIVATE)?.let { preferences ->
                if (preferences.contains(SERVER_BASE_URL_KEY)) {
                    preferences.edit().remove(SERVER_BASE_URL_KEY).apply()
                }
            }
            return productionBaseUrl
        }

        val customUrl = context
            ?.getSharedPreferences(SERVER_PREFERENCES, Context.MODE_PRIVATE)
            ?.getString(SERVER_BASE_URL_KEY, null)
            ?.takeIf(String::isNotBlank)

        return (customUrl ?: BuildConfig.BASE_URL).ensureTrailingSlash()
    }

    fun customBaseUrl(context: Context): String? {
        if (!BuildConfig.ALLOW_CUSTOM_SERVER) {
            return null
        }

        return context.getSharedPreferences(SERVER_PREFERENCES, Context.MODE_PRIVATE)
            .getString(SERVER_BASE_URL_KEY, null)
            ?.takeIf(String::isNotBlank)
            ?.trimEnd('/')
    }

    fun setCustomBaseUrl(context: Context, url: String?): String {
        val preferences = context.getSharedPreferences(SERVER_PREFERENCES, Context.MODE_PRIVATE)
        if (!BuildConfig.ALLOW_CUSTOM_SERVER || url.isNullOrBlank()) {
            preferences.edit().remove(SERVER_BASE_URL_KEY).apply()
            return productionBaseUrl
        }

        val cleanUrl = url.trim().trimEnd('/')
        preferences.edit().putString(SERVER_BASE_URL_KEY, cleanUrl).apply()
        return cleanUrl.ensureTrailingSlash()
    }

    fun normalizeBackendUrl(url: String?, context: Context? = null): String? {
        if (url.isNullOrBlank()) {
            return url
        }

        val base = baseUrl(context).trimEnd('/')
        if (url.startsWith('/')) {
            return base + url
        }

        val localOrigins = listOf(
            "http://localhost:8000",
            "http://127.0.0.1:8000",
            "http://10.0.2.2:8000",
            "http://10.33.76.31:8000",
            "http://10.72.2.88:8000",
            "http://192.168.0.108:8000"
        )

        val localOrigin = localOrigins.firstOrNull { origin ->
            url == origin || url.startsWith("$origin/") || url.startsWith("$origin?")
        } ?: return url
        return base + url.removePrefix(localOrigin)
    }

    private fun String.ensureTrailingSlash(): String = trimEnd('/') + "/"
}
