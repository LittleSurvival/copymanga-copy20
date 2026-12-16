package eu.kanade.tachiyomi.extension.zh.vomicmh.special

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.LoginResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.json
import eu.kanade.tachiyomi.extension.zh.vomicmh.setTokenInfo
import eu.kanade.tachiyomi.extension.zh.vomicmh.tokenInfo
import eu.kanade.tachiyomi.extension.zh.vomicmh.userEmail
import eu.kanade.tachiyomi.network.POST
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class TokenProvider(
    private val preference: SharedPreferences,
    private val client: OkHttpClient,
) {
    private val tokenInfo = AtomicReference(TokenInfo.parseFromJson(preference.tokenInfo))
    val message: String get() = tokenInfo.get().message

    private val mainLoop by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }

    private val dispatch: (Runnable) -> Unit = if (RuntimePlatform.isTachiDesk) {
        { execution -> execution.run() }
    } else {
        { execution -> mainLoop.post(execution) }
    }

    @Serializable
    data class TokenInfo(
        val accessToken: String,
        val status: LoginStatus,
        val message: String,
    ) {
        companion object {
            fun parseFromJson(jsonText: String): TokenInfo = runCatching {
                Json.decodeFromString(serializer(), jsonText)
            }.getOrElse {
                TokenInfo("", LoginStatus.NOT_LOGGED_IN, "未登入")
            }
        }

        fun toJson(): String = Json.encodeToString(serializer(), this@TokenInfo)
    }

    enum class LoginStatus {
        LOGIN_SUCCESS,
        LOGIN_FAILED,
        LOGIN_EXPIRED,
        NOT_LOGGED_IN,
        ;
    }

    fun login(password: String, onResult: (String) -> Unit) {
        thread {
            val result = getToken(preference.userEmail, password)
            tokenInfo.set(result)
            dispatch {
                if (result.status == LoginStatus.LOGIN_SUCCESS) preference.setTokenInfo(result.toJson())
                onResult(result.message)
            }
        }
    }

    private fun getToken(userName: String, password: String): TokenInfo {
        if (userName.isEmpty()) return TokenInfo("", LoginStatus.LOGIN_FAILED, "登入失敗：請輸入用戶名")
        if (password.isEmpty()) return TokenInfo("", LoginStatus.LOGIN_FAILED, "登入失敗：請輸入密碼")

        val request = POST(
            url = ApiRepo.LOGIN_URL,
            body = FormBody.Builder()
                .add("identity", userName)
                .add("password", password)
                .build(),
        )
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return TokenInfo("", LoginStatus.LOGIN_FAILED, "登入失敗：HTTP ${response.code}")
                }
                val result = json.decodeFromString<LoginResult>(response.body.string())
                val token = result.token
                val user = result.data
                if (result.code != 200 || token.isNullOrBlank() || user == null) {
                    return TokenInfo("", LoginStatus.LOGIN_FAILED, "登入失敗，請確認帳號與密碼")
                }
                TokenInfo(
                    token,
                    LoginStatus.LOGIN_SUCCESS,
                    """
                    登入成功
                    用戶名：${user.name}
                    用戶ID：${user.id}
                    """.trimIndent(),
                )
            }
        } catch (_: Exception) {
            TokenInfo("", LoginStatus.LOGIN_FAILED, "登入失敗，請確認網路連線與帳號設定")
        }
    }
}
