package nanosource.utils

import android.annotation.SuppressLint
import android.app.Application
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Runs [block] on the main thread in a temporary [WebView] with JavaScript and DOM storage enabled.
 * Suspend until the page is ready. The view is destroyed on completion, failure or cancellation.
 *
 * @param timeoutMillis time allowed for [block] in milliseconds. Defaults to 15 seconds.
 * @return The result of [block].
 */
@SuppressLint("SetJavaScriptEnabled")
suspend fun <T> runWebView(timeoutMillis: Long = 15_000, block: suspend WebView.() -> T): T =
    withContext(Dispatchers.Main.immediate) {
        val view = WebView(Injekt.get<Application>())
        try {
            view.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
            }
            withTimeout(timeoutMillis) { view.block() }
        } finally {
            try {
                view.webViewClient = WebViewClient()
                view.stopLoading()
                view.removeAllViews()
            } finally {
                view.destroy()
            }
        }
    }
