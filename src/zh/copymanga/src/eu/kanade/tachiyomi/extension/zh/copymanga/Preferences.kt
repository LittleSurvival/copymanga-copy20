package eu.kanade.tachiyomi.extension.zh.copymanga

import android.content.Context
import android.content.SharedPreferences
import android.text.InputType
import android.widget.Toast
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import eu.kanade.tachiyomi.extension.zh.copymanga.special.TokenProvider

fun initPreferences(
    context: Context,
    preferences: SharedPreferences,
    tokenProvider: TokenProvider,
): Array<Preference> {
    val customApiDomainPreferences = EditTextPreference(context)
    val customChapterCommentApiDomainPreference = EditTextPreference(context)
    val customWebViewDomainPreferences = EditTextPreference(context)

    val enableLoginPreference = SwitchPreferenceCompat(context)
    val loginCreditPreference = EditTextPreference(context)

    val reserveChapterCommentPreference = SwitchPreferenceCompat(context)
    val chapterCommentLimitPreference = ListPreference(context)
    val chapterCommentPerformModePreference = ListPreference(context)
    val chapterCommentApiPreference = ListPreference(context)
    val commentBlockRegexPreference = EditTextPreference(context)

    fun ensureDefault(key: String, value: Any) {
        if (preferences.contains(key)) return
        when (value) {
            is Boolean -> preferences.edit().putBoolean(key, value).apply()
            is String -> preferences.edit().putString(key, value).apply()
        }
    }

    fun fixInvalidValue(key: String, validKeys: Array<String>, fallback: String) {
        val current = preferences.getString(key, fallback) ?: fallback
        if (current !in validKeys) {
            preferences.edit().putString(key, fallback).apply()
        }
    }

    preferences.apply {
        ensureDefault(ApiDomainOption.KEY, ApiDomainOption.DEFAULT)
        ensureDefault(WebViewDomainOption.KEY, WebViewDomainOption.DEFAULT)
        ensureDefault(LatestUpdateOption.KEY, LatestUpdateOption.DEFAULT)
        ensureDefault(CCOption.KEY, CCOption.DEFAULT.entryKey)
        ensureDefault(ChapterCommentLimit.KEY, ChapterCommentLimit.DEFAULT)
        ensureDefault(ChapterCommentPerformOption.KEY, ChapterCommentPerformOption.DEFAULT)
        ensureDefault(ChapterCommentApiOption.KEY, ChapterCommentApiOption.DEFAULT)
        ensureDefault(ResolutionOption.KEY, ResolutionOption.DEFAULT)
        ensureDefault(PlatFormOption.KEY, PlatFormOption.DEFAULT)

        ensureDefault(ApiDomainOption.KEY_CUSTOM, PluginMetaData.BASE_URL)
        ensureDefault(ChapterCommentApiOption.KEY_CUSTOM, PluginMetaData.BASE_URL)
        ensureDefault(WebViewDomainOption.KEY_CUSTOM, PluginMetaData.BASE_URL)
        ensureDefault(PreferencesKeys.USER_AGENT, PluginMetaData.USER_AGENT)
        ensureDefault(PreferencesKeys.HIDE_DEFAULT_CONTINUOUS_CHAPTER, "")
        ensureDefault(PreferencesKeys.LOGIN_CREDENTIALS, "")
        ensureDefault(PreferencesKeys.COMMENT_BLOCK_REGEX, "")

        ensureDefault(PreferencesKeys.SHOW_MANGA_COMMENTS, false)
        ensureDefault(PreferencesKeys.SHOW_CHAPTER_COMMENTS, false)
        ensureDefault(PreferencesKeys.RESERVE_CHAPTER_COMMENTS, false)
        ensureDefault(PreferencesKeys.ENABLE_LOGIN, false)

        fixInvalidValue(ApiDomainOption.KEY, ApiDomainOption.ENTRY_KEYS, ApiDomainOption.DEFAULT)
        fixInvalidValue(WebViewDomainOption.KEY, WebViewDomainOption.ENTRY_KEYS, WebViewDomainOption.DEFAULT)
        fixInvalidValue(LatestUpdateOption.KEY, LatestUpdateOption.ENTRY_KEYS, LatestUpdateOption.DEFAULT)
        fixInvalidValue(CCOption.KEY, CCOption.ENTRY_KEYS, CCOption.DEFAULT.entryKey)
        fixInvalidValue(ChapterCommentLimit.KEY, ChapterCommentLimit.values, ChapterCommentLimit.DEFAULT)
        fixInvalidValue(
            ChapterCommentPerformOption.KEY,
            ChapterCommentPerformOption.ENTRY_KEYS,
            ChapterCommentPerformOption.DEFAULT,
        )
        fixInvalidValue(
            ChapterCommentApiOption.KEY,
            ChapterCommentApiOption.ENTRY_KEYS,
            ChapterCommentApiOption.DEFAULT,
        )
        fixInvalidValue(ResolutionOption.KEY, ResolutionOption.ENTRY_KEYS, ResolutionOption.DEFAULT)
        fixInvalidValue(PlatFormOption.KEY, PlatFormOption.ENTRY_KEYS, PlatFormOption.DEFAULT)
    }
    return arrayOf(
        EditTextPreference(context).apply {
            key = PreferencesKeys.ONLY_UPDATE_LINK
            title = "本插件資訊"
            summary = PluginCommunityInfo.SUMMARY
            setDefaultValue(PluginCommunityInfo.SUMMARY)
            setOnPreferenceChangeListener { _, _ -> false }
        },
        ListPreference(context).apply {
            key = ApiDomainOption.KEY
            title = "API 域名"
            summary = "%s"
            entries = ApiDomainOption.ENTRIES
            entryValues = ApiDomainOption.ENTRY_KEYS
            setDefaultValue(ApiDomainOption.DEFAULT)
            setOnPreferenceChangeListener { _, newValue ->
                runCatching {
                    customApiDomainPreferences.setVisible(newValue.toString() == ApiDomainOption.CUSTOM.entryKey)
                }
                true
            }
        },
        customApiDomainPreferences.apply {
            key = ApiDomainOption.KEY_CUSTOM
            title = "自訂 API 域名"
            summary = preferences.customApiDomain
            setDefaultValue("")
            setOnPreferenceChangeListener { _, newValue ->
                summary = newValue.toString()
                true
            }
            runCatching { setVisible(preferences.apiDomain == ApiDomainOption.CUSTOM.entryKey) }
        },
        ListPreference(context).apply {
            key = WebViewDomainOption.KEY
            title = "WebView 链接"
            summary = "%s"
            entries = WebViewDomainOption.ENTRIES
            entryValues = WebViewDomainOption.ENTRY_KEYS
            setDefaultValue(WebViewDomainOption.DEFAULT)
            setOnPreferenceChangeListener { _, newValue ->
                runCatching {
                    val custom = newValue.toString() == WebViewDomainOption.CUSTOM.entryKey
                    customWebViewDomainPreferences.setVisible(custom)
                }
                return@setOnPreferenceChangeListener true
            }
        },
        customWebViewDomainPreferences.apply {
            key = WebViewDomainOption.KEY_CUSTOM
            title = "自訂 WebView 域名"
            summary = preferences.customWebViewDomain
            setDefaultValue("")
            setOnPreferenceChangeListener { _, newValue ->
                summary = newValue.toString()
                true
            }
            runCatching { setVisible(preferences.webViewDomain == WebViewDomainOption.CUSTOM.entryKey) }
        },
        ListPreference(context).apply {
            key = LatestUpdateOption.KEY
            title = "最新更新列表"
            summary = "%s"
            entries = LatestUpdateOption.ENTRIES
            entryValues = LatestUpdateOption.ENTRY_KEYS
            setDefaultValue(LatestUpdateOption.DEFAULT)
        },
        ListPreference(context).apply {
            key = CCOption.KEY
            title = "简繁設定"
            summary = "%s"
            entries = CCOption.ENTRIES
            entryValues = CCOption.ENTRY_KEYS
            setDefaultValue(CCOption.DEFAULT.entryKey)
        },
        // Login
        enableLoginPreference.apply {
            key = PreferencesKeys.ENABLE_LOGIN
            title = "启用登入状态浏览"
            summary = PreferencesKeys.ENABLE_LOGIN_SUMMARY
                .format(
                    TokenProvider.LoginStatus.token2StatusMessage(preferences.copyMangaToken),
                    TokenProvider.LoginStatus.token2StatusMessage(preferences.hotMangaToken),
                )
            setDefaultValue(false)
            setOnPreferenceChangeListener { _, newValue ->
                if (newValue as Boolean) {
                    tokenProvider.login(enableLoginPreference)
                    tokenProvider.updateSummary(enableLoginPreference)
                }
                runCatching { loginCreditPreference.setVisible(newValue) }
                true
            }
        },
        loginCreditPreference.apply {
            key = PreferencesKeys.LOGIN_CREDENTIALS
            title = "填寫登入資訊(帳號密碼)"
            summary = """
                输入帐号密码，分别为拷贝(copy)帐密和热辣(hot)帐密
                请遵照格式分别填写，不填写对应选项则维持未登入状态
                登入状态会在填写完成点选确定后更新，并提示于启用登入选项下方
                若登入信息未更新，可重启启动登入状态浏览选项
                出于资讯安全考虑，输入的帐密会在输入完确认后清空
                帐密填写格式如下所述(一行一项资讯，可一次亦可分別輸入)：
                copy:帐号名称 密码
                hot:帐号名称 密码
                输入clear清除登入Token
            """.trimIndent()
            setDefaultValue("")
            setOnPreferenceChangeListener { _, newValue ->
                return@setOnPreferenceChangeListener (newValue as String).isEmpty().also { empty ->
                    if (!empty) tokenProvider.login(newValue, enableLoginPreference)
                    preferences.clearLoginCredentials()
                }
            }
            runCatching { setVisible(preferences.enableLogin) }
        },
        SwitchPreferenceCompat(context).apply {
            key = PreferencesKeys.SHOW_MANGA_COMMENTS
            title = "顯示漫畫總評"
            summary = """
                在漫畫第一話前插入"漫畫評論"章節，顯示漫畫總評
                (注意，此功能將會一次擷取所有漫畫評論，會導致章節獲取時間延長，若過於頻繁使用可能會觸發防盜版，關於漫畫評論依然建議使用webview觀看)
                (目前可能不支持IOS)
            """.trimIndent()
            setDefaultValue(false)
            setOnPreferenceChangeListener { _, newValue ->
                runCatching {
                    commentBlockRegexPreference.setVisible(newValue as Boolean || preferences.showChapterComments)
                }
                true
            }
        },
        SwitchPreferenceCompat(context).apply {
            key = PreferencesKeys.SHOW_CHAPTER_COMMENTS
            title = "章末吐槽页"
            summary = """
                与其相关设定修改后，已加载的章节需要清除章节缓存才生效
                (目前可能不支持IOS)
            """.trimIndent()
            setDefaultValue(false)
            setOnPreferenceChangeListener { _, newValue ->
                runCatching {
                    reserveChapterCommentPreference.setVisible(newValue as Boolean)
                    chapterCommentApiPreference.setVisible(newValue)
                    customChapterCommentApiDomainPreference.setVisible(
                        newValue && preferences.chapterCommentApiDomain == ApiDomainOption.CUSTOM.entryKey,
                    )
                    chapterCommentLimitPreference.setVisible(newValue)
                    chapterCommentPerformModePreference.setVisible(newValue)
                    commentBlockRegexPreference.setVisible(newValue || preferences.showMangaComments)
                }
                true
            }
        },
        chapterCommentLimitPreference.apply {
            key = ChapterCommentLimit.KEY
            title = "每章最多加载吐槽数"
            summary = "%s"
            entries = ChapterCommentLimit.entries
            entryValues = ChapterCommentLimit.values
            setDefaultValue(ChapterCommentLimit.DEFAULT)
            runCatching { setVisible(preferences.showChapterComments) }
        },
        chapterCommentPerformModePreference.apply {
            key = ChapterCommentPerformOption.KEY
            title = "章末吐槽页格式"
            summary = """
                %s
            """.trimIndent()
            entries = ChapterCommentPerformOption.ENTRIES
            entryValues = ChapterCommentPerformOption.ENTRY_KEYS
            setDefaultValue(ChapterCommentPerformOption.DEFAULT)
            runCatching { setVisible(preferences.showChapterComments) }
        },
        reserveChapterCommentPreference.apply {
            key = PreferencesKeys.RESERVE_CHAPTER_COMMENTS
            title = "倒叙展开评论"
            summary = """
                将 新→旧 的吐槽顺序更改为 旧→新
            """.trimIndent()
            setDefaultValue(false)
            runCatching { setVisible(preferences.showChapterComments) }
        },
        // Comments
        commentBlockRegexPreference.apply {
            key = PreferencesKeys.COMMENT_BLOCK_REGEX
            title = "吐槽正则屏蔽"
            summary = "每行一个正则表达式，匹配评论正文任意部分即屏蔽；空行忽略，留空关闭。适用于漫画总评和章末吐槽，不影响 WebView。例：广告|引战。修改后需清除章节缓存。"
            setDefaultValue("")
            setOnBindEditTextListener {
                it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                it.setSingleLine(false)
            }
            setOnPreferenceChangeListener { _, newValue ->
                try {
                    CommentFilter(newValue as String)
                    true
                } catch (e: IllegalArgumentException) {
                    Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                    false
                }
            }
            runCatching { setVisible(preferences.showMangaComments || preferences.showChapterComments) }
        },
        chapterCommentApiPreference.apply {
            key = ChapterCommentApiOption.KEY
            title = "章節吐槽 API 域名"
            summary = "%s"
            entries = ChapterCommentApiOption.ENTRIES
            entryValues = ChapterCommentApiOption.ENTRY_KEYS
            setDefaultValue(ChapterCommentApiOption.DEFAULT)
            setOnPreferenceChangeListener { _, newValue ->
                runCatching {
                    customChapterCommentApiDomainPreference.setVisible(
                        preferences.showChapterComments && newValue.toString() == ApiDomainOption.CUSTOM.entryKey,
                    )
                }
                true
            }
            runCatching { setVisible(preferences.showChapterComments) }
        },
        customChapterCommentApiDomainPreference.apply {
            key = ChapterCommentApiOption.KEY_CUSTOM
            title = "自訂章節吐槽 API 域名"
            summary = preferences.customChapterCommentApiDomain
            setDefaultValue(PluginMetaData.BASE_URL)
            setOnPreferenceChangeListener { _, newValue ->
                summary = newValue.toString()
                true
            }
            runCatching {
                setVisible(
                    preferences.showChapterComments &&
                        preferences.chapterCommentApiDomain == ApiDomainOption.CUSTOM.entryKey,
                )
            }
        },
        ListPreference(context).apply {
            key = ResolutionOption.KEY
            title = "图片分辨率（像素）"
            summary = ResolutionOption.SUMMARY.format(preferences.getImageResolution())
            entries = ResolutionOption.ENTRIES
            entryValues = ResolutionOption.ENTRY_KEYS
            setDefaultValue(ResolutionOption.DEFAULT)
            setOnPreferenceChangeListener { _, newValue ->
                summary = ResolutionOption.SUMMARY.format(ResolutionOption.key2value(newValue.toString()))
                true
            }
        },
        EditTextPreference(context).apply {
            key = PreferencesKeys.HIDE_DEFAULT_CONTINUOUS_CHAPTER
            title = "隐藏默认连载章节"
            summary = "部分作品的默认连载章节陈旧，而新章节却更新在“其他系列”中；在这里填写作品名称（一行一个，简繁体必须与书架中的作品对应）即可在检查更新时隐藏默认的连载章节，只显示其他系列"
            setDefaultValue("")
        },
        ListPreference(context).apply {
            key = PlatFormOption.KEY
            title = "平台参数"
            summary = "%s"
            entries = PlatFormOption.ENTRIES
            entryValues = PlatFormOption.ENTRY_KEYS
            setDefaultValue(PlatFormOption.DEFAULT)
            setOnPreferenceChangeListener { _, newValue ->
                preferences.updatePlatformIndex(newValue.toString())
                true
            }
        },
        EditTextPreference(context).apply {
            key = PreferencesKeys.USER_AGENT
            title = "User-Agent"
            summary = PreferencesKeys.USER_AGENT_SUMMARY.format(preferences.userAgent)
            setDefaultValue(PluginMetaData.USER_AGENT)
            setOnPreferenceChangeListener { it, newValue ->
                val reset = newValue == "reset"
                if (reset) {
                    preferences.edit().putString(PreferencesKeys.USER_AGENT, PluginMetaData.USER_AGENT).apply()
                }
                it.summary = PreferencesKeys.USER_AGENT_SUMMARY.format(if (reset) preferences.userAgent else newValue)
                return@setOnPreferenceChangeListener !reset
            }
        },
    )
}

@get:JvmName("getApiDomainFromPrefs")
val SharedPreferences.apiDomain: String
    get() = getString(ApiDomainOption.KEY, ApiDomainOption.DEFAULT) ?: ApiDomainOption.DEFAULT

val SharedPreferences.customApiDomain: String
    get() = getString(ApiDomainOption.KEY_CUSTOM, PluginMetaData.BASE_URL) ?: PluginMetaData.BASE_URL

@get:JvmName("getWebViewDomainFromPrefs")
val SharedPreferences.webViewDomain: String
    get() = getString(WebViewDomainOption.KEY, WebViewDomainOption.DEFAULT) ?: WebViewDomainOption.DEFAULT

val SharedPreferences.customWebViewDomain: String
    get() = getString(WebViewDomainOption.KEY_CUSTOM, PluginMetaData.BASE_URL) ?: PluginMetaData.BASE_URL

val SharedPreferences.latestUpdateOptionPref: String
    get() = getString(LatestUpdateOption.KEY, LatestUpdateOption.DEFAULT) ?: LatestUpdateOption.DEFAULT

val SharedPreferences.ccKeyPref: String
    get() = getString(CCOption.KEY, CCOption.DEFAULT.entryKey) ?: CCOption.DEFAULT.entryKey

val SharedPreferences.showMangaComments: Boolean
    get() = getBoolean(PreferencesKeys.SHOW_MANGA_COMMENTS, false)

val SharedPreferences.showChapterComments: Boolean
    get() = getBoolean(PreferencesKeys.SHOW_CHAPTER_COMMENTS, false)

val SharedPreferences.commentBlockRegex: String
    get() = getString(PreferencesKeys.COMMENT_BLOCK_REGEX, "").orEmpty()

val SharedPreferences.chapterCommentLimit: Int
    get() = when (val value = getString(ChapterCommentLimit.KEY, ChapterCommentLimit.DEFAULT).orEmpty()) {
        "all" -> Int.MAX_VALUE
        in ChapterCommentLimit.values -> value.toInt()
        else -> ChapterCommentLimit.DEFAULT.toInt()
    }

val SharedPreferences.reserveChapterComments: Boolean
    get() = getBoolean(PreferencesKeys.RESERVE_CHAPTER_COMMENTS, false)

val SharedPreferences.chapterCommentPerformMode: String
    get() = getString(ChapterCommentPerformOption.KEY, ChapterCommentPerformOption.DEFAULT)
        ?: ChapterCommentPerformOption.DEFAULT

val SharedPreferences.chapterCommentApiDomain: String
    get() = getString(ChapterCommentApiOption.KEY, ChapterCommentApiOption.DEFAULT) ?: ChapterCommentApiOption.DEFAULT

val SharedPreferences.customChapterCommentApiDomain: String
    get() = getString(ChapterCommentApiOption.KEY_CUSTOM, PluginMetaData.BASE_URL) ?: PluginMetaData.BASE_URL

val SharedPreferences.imageResolutionKey: String
    get() = getString(ResolutionOption.KEY, ResolutionOption.DEFAULT) ?: ResolutionOption.DEFAULT

val SharedPreferences.userAgent: String
    get() = getString(PreferencesKeys.USER_AGENT, PluginMetaData.USER_AGENT) ?: PluginMetaData.USER_AGENT

val SharedPreferences.hideDefaultContinuousChapter: String
    get() = getString(PreferencesKeys.HIDE_DEFAULT_CONTINUOUS_CHAPTER, "").orEmpty()

val SharedPreferences.platFormOptionKey: String
    get() = getString(PlatFormOption.KEY, PlatFormOption.DEFAULT) ?: PlatFormOption.DEFAULT

val SharedPreferences.enableLogin: Boolean
    get() = getBoolean(PreferencesKeys.ENABLE_LOGIN, false)

val SharedPreferences.loginCredentials: String
    get() = getString(PreferencesKeys.LOGIN_CREDENTIALS, "").orEmpty()

val SharedPreferences.copyMangaToken: String
    get() = getString(PreferencesKeys.COPY_MANGA_TOKEN, "").orEmpty()

val SharedPreferences.hotMangaToken: String
    get() = getString(PreferencesKeys.HOT_MANGA_TOKEN, "").orEmpty()

fun SharedPreferences.getCCOption(): CCOption = CCOption.key2mode(ccKeyPref)

fun SharedPreferences.getHttpApiDomain(): String = ApiDomainOption.toHttpsUrl(apiDomain, customApiDomain)

fun SharedPreferences.getHttpChapterCommentApiDomain(): String =
    ApiDomainOption.toHttpsUrl(chapterCommentApiDomain, customChapterCommentApiDomain)

fun SharedPreferences.getHttpWebViewDomain(): String =
    WebViewDomainOption.toHttpsUrl(webViewDomain, customWebViewDomain)

fun SharedPreferences.getLatestUpdateMode(): LatestUpdateOption =
    LatestUpdateOption.key2mode(latestUpdateOptionPref)

fun SharedPreferences.getChapterCommentPerformMode(): ChapterCommentPerformOption =
    ChapterCommentPerformOption.key2mode(chapterCommentPerformMode)

fun SharedPreferences.getUserAgentType(): UserAgentType =
    UserAgentType.getType(userAgent)

fun SharedPreferences.getImageResolution(): String =
    ResolutionOption.key2value(imageResolutionKey)

fun SharedPreferences.updatePlatformIndex(params: String) =
    edit().putString(PlatFormOption.KEY, params).apply()

fun SharedPreferences.clearLoginCredentials() =
    edit().putString(PreferencesKeys.LOGIN_CREDENTIALS, "").apply()

fun SharedPreferences.setCopyMangaToken(token: String) =
    edit().putString(PreferencesKeys.COPY_MANGA_TOKEN, token).apply()

fun SharedPreferences.setHotMangaToken(token: String) =
    edit().putString(PreferencesKeys.HOT_MANGA_TOKEN, token).apply()
