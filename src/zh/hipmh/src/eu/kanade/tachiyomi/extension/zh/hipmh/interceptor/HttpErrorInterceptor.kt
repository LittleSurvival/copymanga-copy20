package eu.kanade.tachiyomi.extension.zh.hipmh.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class HttpErrorInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.isSuccessful) return response
        val message = when (response.code) {
            403 -> "網站拒絕存取，請先在 WebView 開啟網站確認，或稍後重試"
            429 -> "網站限制請求頻率，請稍後重試"
            404 -> "網站找不到此頁面（HTTP 404），請在 WebView 確認入口或重新整理目錄"
            410 -> "此章節已下架或被替換，請重新整理目錄"
            else -> "網站連線失敗（HTTP ${response.code}），請稍後重試"
        }
        response.close()
        throw IOException(message)
    }
}
