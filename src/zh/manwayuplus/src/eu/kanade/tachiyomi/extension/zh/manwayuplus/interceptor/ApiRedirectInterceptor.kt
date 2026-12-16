package eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

class ApiRedirectInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var response = chain.proceed(request)

        repeat(MAX_REDIRECTS) {
            val redirectUrl = response.redirectUrl() ?: return response
            val redirectRequest = request.redirectTo(redirectUrl, response.code) ?: return response

            response.close()
            request = redirectRequest
            response = chain.proceed(request)
        }

        if (response.redirectUrl() == null) return response
        response.close()
        throw IOException("Too many Manwa API redirects")
    }

    private fun Response.redirectUrl(): HttpUrl? {
        if (code !in REDIRECT_CODES) return null
        return header("Location")?.let(request.url::resolve)
    }

    private fun Request.redirectTo(url: HttpUrl, statusCode: Int): Request? {
        if (!url.isHttps) return null

        val trustedApiRedirect =
            url.isApiUrl() && url.host.contains("manwa") && this.url.host.contains("manwa")
        val preserveBody = method != "GET" && method != "HEAD" && statusCode !in CONVERT_TO_GET_CODES
        if (preserveBody && !trustedApiRedirect) return null

        val originHeader = header("Origin")
        val refererHeader = header("Referer")

        return newBuilder()
            .url(url)
            .apply {
                if (this@redirectTo.method == "POST" && statusCode in CONVERT_TO_GET_CODES) {
                    method("GET", null)
                    removeHeader("Content-Length")
                    removeHeader("Content-Type")
                }

                if (this@redirectTo.url.host != url.host && !trustedApiRedirect) {
                    removeHeader("Authorization")
                    removeHeader("Cookie")
                }

                if (trustedApiRedirect) updateSiteHeaders(url, originHeader != null, refererHeader)
            }
            .build()
    }

    private fun Request.Builder.updateSiteHeaders(
        url: HttpUrl,
        hasOrigin: Boolean,
        refererHeader: String?,
    ) {
        val origin = url.newBuilder()
            .encodedPath("/")
            .query(null)
            .fragment(null)
            .build()
            .toString()
            .trimEnd('/')

        if (hasOrigin) header("Origin", origin)
        refererHeader?.toHttpUrlOrNull()?.let { referer ->
            header(
                "Referer",
                referer.newBuilder()
                    .scheme(url.scheme)
                    .host(url.host)
                    .port(url.port)
                    .build()
                    .toString(),
            )
        }
    }

    private fun HttpUrl.isApiUrl(): Boolean = encodedPath == "/api" || encodedPath.startsWith("/api/")

    private companion object {
        const val MAX_REDIRECTS = 5
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        val CONVERT_TO_GET_CODES = setOf(302, 303)
    }
}
