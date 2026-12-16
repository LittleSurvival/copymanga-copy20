package eu.kanade.tachiyomi.extension.zh.copymanga.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.copymanga.UserAgentType
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.UserAgentListResult
import eu.kanade.tachiyomi.extension.zh.copymanga.getUserAgentType
import eu.kanade.tachiyomi.extension.zh.copymanga.userAgent
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.Response
import uy.kohesive.injekt.injectLazy
import java.io.IOException

class UserAgentInterceptor(private val preferences: SharedPreferences) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val newBuilder = chain.request().newBuilder()

        val userAgentString: String = when (preferences.getUserAgentType()) {
            UserAgentType.NONE -> return chain.proceed(newBuilder.removeHeader("User-Agent").build())
            UserAgentType.APP -> return chain.proceed(originalRequest)
            UserAgentType.CUSTOM -> preferences.userAgent.also {
                if (it.isBlank()) return chain.proceed(originalRequest)
            }
            UserAgentType.DESKTOP -> userAgentList.desktop.random()
            UserAgentType.MOBILE -> userAgentList.mobile.random()
        }
        return chain.proceed(newBuilder.header("User-Agent", userAgentString).build())
    }

    private val userAgentList: UserAgentListResult by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runBlocking(Dispatchers.IO) {
            try {
                val json = Json { ignoreUnknownKeys = true }
                val network: NetworkHelper by injectLazy()
                network.client
                    .newCall(GET(ApiRepo.USER_AGENTS))
                    .execute().use { response ->
                        json.decodeFromString<UserAgentListResult>(response.body.string())
                    }
            } catch (e: IOException) {
                UserAgentListResult(
                    desktop = listOf(
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:109.0) Gecko/20100101 Firefox/114.0",
                    ),
                    mobile = listOf("Mozilla/5.0 (Android 14; Mobile; rv:136.0) Gecko/136.0 Firefox/136."),
                )
            }
        }
    }
}
