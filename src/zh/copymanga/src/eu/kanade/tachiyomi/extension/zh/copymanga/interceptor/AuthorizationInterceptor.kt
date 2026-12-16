package eu.kanade.tachiyomi.extension.zh.copymanga.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.copymanga.ApiDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.apiDomain
import eu.kanade.tachiyomi.extension.zh.copymanga.copyMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.enableLogin
import eu.kanade.tachiyomi.extension.zh.copymanga.hotMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.setCopyMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.setHotMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.special.TokenProvider
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class AuthorizationInterceptor(private val preferences: SharedPreferences) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val domain = preferences.apiDomain
        val originRequest = chain.request()
        if (domain != originRequest.url.host) return chain.proceed(originRequest)

        if (originRequest.url.encodedPath.endsWith(ApiRepo.CONFIG)) {
            originRequest.header("Authorization")?.let {
                if (it.startsWith("Token")) {
                    when {
                        ApiDomainOption.isHotManga(domain) ->
                            preferences.setHotMangaToken(it.removePrefix("Token ").trim())
                        ApiDomainOption.isCopyManga(domain) ->
                            preferences.setCopyMangaToken(it.removePrefix("Token ").trim())
                        else -> {}
                    }
                }
            }
        }

        val newBuilder = originRequest.newBuilder()
        val token = when {
            ApiDomainOption.isHotManga(domain) -> preferences.hotMangaToken
            ApiDomainOption.isCopyManga(domain) -> preferences.copyMangaToken
            else -> ""
        }
        if (preferences.enableLogin && TokenProvider.LoginStatus.isValidToken(token)) {
            newBuilder.addHeader("Authorization", "Token $token")
        }

        val response = chain.proceed(newBuilder.build())
        if (response.code == 401 && preferences.enableLogin) {
            when {
                ApiDomainOption.isHotManga(domain) && preferences.hotMangaToken.isNotEmpty() ->
                    preferences.setHotMangaToken(TokenProvider.LoginStatus.LOGIN_EXPIRED.key)
                ApiDomainOption.isCopyManga(domain) && preferences.copyMangaToken.isNotEmpty() ->
                    preferences.setCopyMangaToken(TokenProvider.LoginStatus.LOGIN_EXPIRED.key)
            }
            if (response.request.url.encodedPath.endsWith(ApiRepo.COLLECTION)) {
                val siteName = if (ApiDomainOption.isCopyManga(domain)) "拷貝" else "熱辣"
                response.close()
                throw AuthorizationFailedException(
                    "获取${siteName}源站书柜失败\n请在插件设置中开启 \"启用登入状态浏览\" 并登入" +
                        "\n可在设置中切换 API 域名，选择拷贝或热辣的书柜",
                )
            }
        }
        return response
    }

    internal class AuthorizationFailedException(msg: String) : IOException(msg) {
        override fun toString(): String = message ?: ""
        override fun getLocalizedMessage(): String = message ?: ""
    }
}
