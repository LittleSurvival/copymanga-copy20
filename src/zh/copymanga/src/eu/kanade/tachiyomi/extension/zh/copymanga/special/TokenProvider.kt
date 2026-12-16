package eu.kanade.tachiyomi.extension.zh.copymanga.special

import android.annotation.SuppressLint
import android.app.Application
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.preference.SwitchPreferenceCompat
import eu.kanade.tachiyomi.extension.zh.copymanga.ApiDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.ApiHeaders
import eu.kanade.tachiyomi.extension.zh.copymanga.PlatFormOption
import eu.kanade.tachiyomi.extension.zh.copymanga.PreferencesKeys
import eu.kanade.tachiyomi.extension.zh.copymanga.WebViewDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.LoginResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.parseResult
import eu.kanade.tachiyomi.extension.zh.copymanga.apiDomain
import eu.kanade.tachiyomi.extension.zh.copymanga.copyMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.hotMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.platFormOptionKey
import eu.kanade.tachiyomi.extension.zh.copymanga.setCopyMangaToken
import eu.kanade.tachiyomi.extension.zh.copymanga.setHotMangaToken
import eu.kanade.tachiyomi.network.POST
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.FormBody
import okhttp3.Headers.Companion.toHeaders
import okhttp3.OkHttpClient
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class TokenProvider(
    private val client: OkHttpClient,
    private val preferences: SharedPreferences,
    private val api: ApiRepo,
) {
    private val dispatch: (Runnable) -> Unit = if (RuntimePlatform.isTachiDesk) {
        { runnable -> runnable.run() }
    } else {
        { runnable -> Handler(Looper.getMainLooper()).post(runnable) }
    }

    enum class LoginStatus(val message: String, val key: String) {
        NOT_LOGGED_IN("未登入", ""),
        LOGGED_IN("已登入", "logged_in:"),
        LOGIN_FAILED("登入失敗", "error:"),
        LOGIN_EXPIRED("登入已過期，请重新登入", "expired:"),
        ;

        companion object {
            fun token2StatusMessage(token: String): String = when {
                token.startsWith(LOGIN_FAILED.key) -> "${LOGIN_FAILED.message} (${token.substringAfter(':')})"
                token.isEmpty() -> NOT_LOGGED_IN.message
                token.startsWith(LOGIN_EXPIRED.key) -> LOGIN_EXPIRED.message
                else -> "${LOGGED_IN.message}(${token.maskMiddle(4, 4)})"
            }

            fun isValidToken(token: String): Boolean =
                token.isNotEmpty() && !token.startsWith(LOGIN_FAILED.key) && !token.startsWith(LOGIN_EXPIRED.key)

            private fun String.maskMiddle(visibleStart: Int, visibleEnd: Int): String {
                if (visibleStart + visibleEnd >= length) return "*".repeat(length)
                val hidden = "*".repeat(length - visibleStart - visibleEnd)
                return take(visibleStart) + hidden + takeLast(visibleEnd)
            }
        }
    }

    fun updateSummary(enableLoginPreferences: SwitchPreferenceCompat, setToken: () -> Unit = {}) {
        dispatch {
            setToken()
            enableLoginPreferences.summary = PreferencesKeys.ENABLE_LOGIN_SUMMARY.format(
                LoginStatus.token2StatusMessage(preferences.copyMangaToken),
                LoginStatus.token2StatusMessage(preferences.hotMangaToken),
            )
        }
    }

    private class LoginCredit(
        var copyName: String,
        var copyPassword: String,
        var hotName: String,
        var hotPassword: String,
    )

    fun login(newCredit: String, enableLoginPreferences: SwitchPreferenceCompat) {
        val credit = parseLoginCredit(newCredit)
        val clear = newCredit == "clear"
        thread {
            val domain = preferences.apiDomain.takeIf(ApiDomainOption::isCopyManga) ?: ApiDomainOption.COPY4.entryKey
            val copyToken = getToken(credit.copyName, credit.copyPassword, domain, clear)
            if (copyToken != null) updateSummary(enableLoginPreferences) { preferences.setCopyMangaToken(copyToken) }
        }
        thread {
            val domain = preferences.apiDomain.takeIf(ApiDomainOption::isHotManga)
                ?: ApiDomainOption.HOTMANGA2.entryKey
            val hotToken = getToken(credit.hotName, credit.hotPassword, domain, clear)
            if (hotToken != null) updateSummary(enableLoginPreferences) { preferences.setHotMangaToken(hotToken) }
        }
    }

    private fun getToken(userName: String?, password: String?, domain: String, clear: Boolean): String? {
        if (clear) return ""
        if (userName.isNullOrBlank() || password.isNullOrBlank()) return null
        return try {
            val randomSalt = (1000..9999).random().toString()
            // The server expects the literal spelling "Offical".
            val hot = ApiDomainOption.isHotManga(domain)
            val source = if (hot) "Offical" else "freeSite"
            val version = if (hot) "2025.02.12" else "2025.05.09"
            val salted = "$password-$randomSalt".toByteArray(Charsets.UTF_8)
            val loginPost = POST(
                url = api.loginURL(domain),
                headers = if (hot) ApiHeaders.HOT_MANGA_HEADER else ApiHeaders.COPY_MANGA_HEADER,
                body = FormBody.Builder()
                    .add("username", userName)
                    .add("password", Base64.encodeToString(salted, Base64.DEFAULT))
                    .add("salt", randomSalt)
                    .add("source", source)
                    .add("version", version)
                    .add("platform", PlatFormOption.key2value(preferences.platFormOptionKey))
                    .build(),
            )
            client.newCall(loginPost).execute().use { response ->
                if (!response.isSuccessful) {
                    "${LoginStatus.LOGIN_FAILED.key}HTTP ${response.code}"
                } else {
                    parseResult<LoginResult>(response).token
                }
            }
        } catch (_: Exception) {
            "${LoginStatus.LOGIN_FAILED.key}請確認網路與帳號設定"
        }
    }

    private fun parseLoginCredit(credential: String): LoginCredit = LoginCredit("", "", "", "").apply {
        Regex("(copy|hot):(\\S+)\\s+(\\S+)").findAll(credential).forEach {
            val (type, name, pass) = it.destructured
            when (type) {
                "copy" -> {
                    copyName = name
                    copyPassword = pass
                }
                "hot" -> {
                    hotName = name
                    hotPassword = pass
                }
            }
        }
    }

    // WebView sign-in is available only on Android.
    fun login(enableLoginPreferences: SwitchPreferenceCompat) {
        if (RuntimePlatform.isTachiDesk) return
        fun setToken(url: String, token: String) {
            if (token.isEmpty()) return
            if (WebViewDomainOption.isHotManga(url)) {
                preferences.setHotMangaToken(token)
            } else {
                preferences.setCopyMangaToken(token)
            }
        }
        val url = api.webLoginUrl()
        CoroutineScope(Dispatchers.Main).launch {
            runCatching { getToken(url) }
                .onSuccess { token ->
                    updateSummary(enableLoginPreferences) { setToken(url, token) }
                }
                .onFailure { error ->
                    if (error is CancellationException && error !is TimeoutCancellationException) throw error
                    updateSummary(enableLoginPreferences) {
                        setToken(url, "${LoginStatus.LOGIN_FAILED.key}請在 WebView 確認登入狀態")
                    }
                }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun getToken(url: String, cookieName: String = "token"): String = withContext(Dispatchers.Main) {
        var webView: WebView? = null
        try {
            withTimeout(15_000) {
                suspendCancellableCoroutine { continuation ->
                    val completed = AtomicBoolean(false)
                    fun complete(token: String) {
                        if (completed.compareAndSet(false, true)) continuation.resume(token)
                    }
                    fun fail(error: Throwable) {
                        if (completed.compareAndSet(false, true)) continuation.resumeWithException(error)
                    }
                    val app: Application = Injekt.get()
                    webView = WebView(app).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun sendToken(token: String) {
                                    complete(token)
                                }
                            },
                            "Native",
                        )
                        webViewClient = object : WebViewClient() {
                            @RequiresApi(Build.VERSION_CODES.M)
                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                fail(RuntimeException("WebView load error: ${error.description}"))
                            }

                            override fun shouldInterceptRequest(
                                view: WebView,
                                request: WebResourceRequest,
                            ): WebResourceResponse? {
                                val reqUrl = request.url.toString()
                                if (reqUrl.endsWith(ApiRepo.CONFIG)) {
                                    request.requestHeaders.toHeaders()["Authorization"]?.let {
                                        if (it.startsWith("Token ")) {
                                            val token = it.removePrefix("Token ").trim()
                                            complete(token)
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView, finishedUrl: String) {
                                val cookieString = CookieManager.getInstance().getCookie(url)
                                val tokenValue = cookieString
                                    ?.split(";")
                                    ?.map { it.trim() }
                                    ?.firstOrNull { it.startsWith("$cookieName=") }
                                    ?.substringAfter("$cookieName=")
                                tokenValue?.let {
                                    complete(it)
                                }
                            }
                        }
                    }
                    webView?.loadUrl(url)
                }
            }
        } finally {
            // Completion, timeout and cancellation all dispose the WebView on the main thread.
            webView?.destroyAll()
        }
    }

    private fun WebView.destroyAll() {
        try {
            stopLoading()
            removeAllViews()
            destroy()
        } catch (_: Exception) {
            // The WebView may already have been disposed by the host.
        }
    }
}
