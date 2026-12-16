package eu.kanade.tachiyomi.extension.zh.copymanga

import okhttp3.Headers

object PluginMetaData {
    const val ID = 6696312508930833206L
    const val APP_NAME = "拷贝漫画"
    const val LANG = "zh"
    const val BASE_URL = "https://www.copy3000.com"
    const val SUPPORT_LATEST = true
    const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:109.0) Gecko/20100101 Firefox/114.0"
}

object PluginCommunityInfo {
    val SUMMARY = """
        https://github.com/LittleSurvival/copymanga-copy20
        支持我 : https://afdian.com/a/littlesurvival0001
        qq : 516631221
        tg : https://t.me/+ZOWwLAnYYvhlYzA9
        discord : https://discord.gg/kE2VAZk2pd
    """.trimIndent()
}

/**
 * i18n format keys for future i18n multi language support? idk
 */
object PreferencesKeys {
    /** 唯一更新地址 */
    const val ONLY_UPDATE_LINK = "v2.key.extension_update_link"

    /** 漫畫總吐槽頁 */
    const val SHOW_MANGA_COMMENTS = "v2.key.show_manga_comments"

    /** 章末吐槽頁 */
    const val SHOW_CHAPTER_COMMENTS = "v2.key.show_chapter_comments"

    const val COMMENT_BLOCK_REGEX = "v2.key.comment_block_regex"

    /** 吐槽頁倒敘展開 */
    const val RESERVE_CHAPTER_COMMENTS = "v2.key.reserve_chapter_comments"

    /** 隱藏默認連載章節 */
    const val HIDE_DEFAULT_CONTINUOUS_CHAPTER = "v2.key.hide_default_continuous_chapter"

    /** UA設定 */
    const val USER_AGENT = "v2.key.user_agent"

    const val USER_AGENT_SUMMARY = "%s \n" +
        "用户代理字符串：\n" +
        "输入 reset 恢复默认\n" +
        "输入 desktop 设置为 随机 Windows 代理\n" +
        "输入 mobile 设置为 随机 移动端 代理\n" +
        "输入 app 設置為 App 默認 代理字串\n" +
        "输入 none 禁用 User-Agent"

    /** 啟用登入瀏覽 */
    const val ENABLE_LOGIN = "v2.key.enable_login"

    const val ENABLE_LOGIN_SUMMARY = "启用后，将使用登入状态搜寻/载入漫画，重启此选项刷新登入信息\n" +
        "重新支持透过WebView登入，重启此选项后，会侦测目前选择的WebView域名登入\n" +
        "拷貝登入狀態 : %s\n" +
        "熱辣登入狀態 : %s\n"

    /** 拷貝/熱辣帳密輸入框 */
    const val LOGIN_CREDENTIALS = "v2.key.login_credentials"

    /** 拷貝漫畫Token */
    const val COPY_MANGA_TOKEN = "v2.key.copy_manga_token"

    /** 熱辣漫畫Token */
    const val HOT_MANGA_TOKEN = "v2.key.hot_manga_token"
}

internal object ApiHeaders {
    val COPY_MANGA_HEADER: Headers = Headers.headersOf(
        "Accept", "application/json",
        "Accept-Language", "en-US,en;q=0.9,zh-TW;q=0.8,zh;q=0.7",
        "Origin", "https://2025copy.com",
        "Version", "2026.08.21",
        "Region", "0",
        "Webp", "0",
    )

    val HOT_MANGA_HEADER: Headers = Headers.headersOf(
        "Accept", "application/json",
        "Accept-Language", "en-US,en;q=0.9,zh-TW;q=0.8,zh;q=0.7",
        "Origin", "https://m.relamanhua.org",
        "Version", "2025.11.21",
        "Webp", "1",
    )
}

enum class ApiDomainOption(val entry: String, val entryKey: String, val description: String, val headers: Headers) {
    COPY1("api.mangacopy.com", "api.mangacopy.com", "國際服", ApiHeaders.COPY_MANGA_HEADER),
    COPY3("mapi.copy20.com", "mapi.copy20.com", "大陸專線1", ApiHeaders.COPY_MANGA_HEADER),
    COPY4("mapi.copy2000.site", "mapi.copy2000.site", "大陸專線2", ApiHeaders.COPY_MANGA_HEADER),
    COPY6("api.2026copy.com", "api.2026copy.com", "大陸專線3", ApiHeaders.COPY_MANGA_HEADER),
    COPY7("api.copy3000.com", "api.copy3000.com", "大陸專線 拷貝新站", ApiHeaders.COPY_MANGA_HEADER),
    COPY8("api.copy4000.com", "api.copy4000.com", "大陸專線 拷貝新站2", ApiHeaders.COPY_MANGA_HEADER),
    COPY9("api.copy5000.com", "api.copy5000.com", "大陸專線 拷貝新站3", ApiHeaders.COPY_MANGA_HEADER),
    HOTMANGA("mapi.hotmangasd.com", "mapi.hotmangasd.com", "熱辣漫畫", ApiHeaders.HOT_MANGA_HEADER),
    HOTMANGA2("api.manga2025.com", "api.manga2025.com", "熱辣漫畫 線路2", ApiHeaders.HOT_MANGA_HEADER),
    HOTMANGA3("mapi.hotmangasf.com", "mapi.hotmangasf.com", "熱辣漫畫 線路3", ApiHeaders.HOT_MANGA_HEADER),
    HOTMANGA4("mapi.hotmangasg.com", "mapi.hotmangasg.com", "熱辣漫畫 線路4", ApiHeaders.HOT_MANGA_HEADER),
    HOTMANGA5("mapi.elfgjfghkk.club", "mapi.elfgjfghkk.club", "熱辣漫畫 線路5", ApiHeaders.HOT_MANGA_HEADER),
    HOTMANGA6("mapi.fgjfghkk.club", "mapi.fgjfghkk.club", "熱辣漫畫 線路6", ApiHeaders.HOT_MANGA_HEADER),
    HOTMANGA7("mapi.fgjfghkkcenter.club", "mapi.fgjfghkkcenter.club", "熱辣漫畫 線路7", ApiHeaders.HOT_MANGA_HEADER),
    CUSTOM("custom", "custom", "自訂義", ApiHeaders.COPY_MANGA_HEADER),
    ;

    companion object {
        const val KEY = "v2.pref.api_domain"
        const val KEY_CUSTOM = "v2.pref.api_domain_custom"

        val ENTRIES: Array<String> = values().map { "${it.entry}(${it.description})" }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        val DEFAULT = COPY8.entryKey

        fun getOptionByHttp(url: String): ApiDomainOption {
            return values().find { it.entry in url } ?: CUSTOM
        }

        fun isHotManga(key: String): Boolean =
            values().any { it.name.startsWith("HOTMANGA") && it.entryKey in key }

        fun isCopyManga(key: String): Boolean =
            values().any { it.name.startsWith("COPY") && it.entryKey in key }

        fun toHttpsUrl(key: String, custom: String): String {
            val result = if (key == CUSTOM.entryKey) custom else key
            return if (result.startsWith("https://") || result.startsWith("http://")) {
                result
            } else {
                "https://$result"
            }
        }
    }
}

object ChapterCommentApiOption {
    const val KEY = "v2.pref.chapter_comment_api_domain"
    const val KEY_CUSTOM = "v2.pref.chapter_comment_api_domain_custom"

    private val options = ApiDomainOption.values().filterNot { ApiDomainOption.isHotManga(it.entryKey) }

    val ENTRIES: Array<String> = options.map { "${it.entry}(${it.description})" }.toTypedArray()
    val ENTRY_KEYS: Array<String> = options.map { it.entryKey }.toTypedArray()
    val DEFAULT = ApiDomainOption.DEFAULT
}

enum class WebViewDomainOption(
    val entry: String,
    val entryKey: String,
    val description: String,
) {
    COPY1("www.mangacopy.com", "www.mangacopy.com", "國際服"),
    COPY2("www.copy20.com", "www.copy20.com", "大陸專線"),
    COPY4("www.2026copy.com", "www.2026copy.com", "大陸專線2"),
    COPY5("www.copy3000.com", "www.copy3000.com", "大陸專線3"),
    COPY6("www.copy4000.com", "www.copy4000.com", "大陸專線4"),
    COPY7("www.copy5000.com", "www.copy5000.com", "大陸專線5"),
    HOTMANGA_MOBILE("m.manga2025.com", "m.manga2025.com", "熱辣漫畫 (移動端)"),
    HOTMANGA_DESKTOP("www.manga2025.com", "www.manga2025.com", "熱辣漫畫 (桌面端)"),
    CUSTOM("custom", "custom", "自訂義"),
    ;

    companion object {
        const val KEY = "v2.pref.web_view_link"
        const val KEY_CUSTOM = "v2.pref.web_view_link_custom"

        val ENTRIES: Array<String> = values().map { "${it.entry}(${it.description})" }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        val DEFAULT = COPY7.entryKey

        fun isHotManga(key: String): Boolean =
            values().any { it.name.startsWith("HOTMANGA") && it.entryKey in key }

        fun toHttpsUrl(key: String, custom: String): String {
            val result = if (key == CUSTOM.entryKey) custom else key
            return if (result.startsWith("https://") || result.startsWith("http://")) {
                result
            } else {
                "https://$result"
            }
        }
    }
}

enum class CCOption(val entry: String, val entryKey: String) {
    DEFAULT("默認", "lan.default"),
    SIMPLIFIED("简体", "lan.zh-cn"),
    TRADITIONAL("繁體", "lan.zh-tw"),
    ;

    companion object {
        const val KEY = "v2.pref.lan_option"

        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        fun key2mode(key: String): CCOption =
            values().find { it.entryKey == key } ?: DEFAULT
    }
}

enum class LatestUpdateOption(val entry: String, val entryKey: String) {
    LATEST_UPDATE("近期更新", "latest_update.latest_update"),
    NEW_BOOKS("最新入库", "latest_update.new_books"),
    ;

    companion object {
        const val KEY = "v2.pref.latest_update"

        val DEFAULT = LATEST_UPDATE.entryKey
        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        fun key2mode(key: String): LatestUpdateOption =
            values().find { it.entryKey == key } ?: LATEST_UPDATE
    }
}

enum class ResolutionOption(val entry: String, val entryKey: String) {
    PIXEL800("800", "resolution.r800"),
    PIXEL1200("1200", "resolution.r1200"),
    PIXEL1500("1500", "resolution.r1500"),
    ;

    companion object {
        const val KEY = "v2.pref.resolution"

        val DEFAULT = PIXEL1500.entryKey
        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        const val SUMMARY = "%s\n阅读过的部分需要清空缓存才生效"

        fun key2value(key: String): String = when (key) {
            PIXEL800.entryKey -> "800"
            PIXEL1200.entryKey -> "1200"
            PIXEL1500.entryKey -> "1500"
            else -> PIXEL1500.entry
        }
    }
}

object ChapterCommentLimit {
    const val KEY = "v2.pref.chapter_comment_limit"
    const val DEFAULT = "40"
    val entries = arrayOf("20", "40", "60", "100", "全部")
    val values = arrayOf("20", "40", "60", "100", "all")
}

enum class ChapterCommentPerformOption(val entry: String, val entryKey: String) {
    SEPARATE("分页 (适合手机)", "chapter_comment.separate"),
    MERGE("合併 (适合平板)", "chapter_comment.merge"),
    ;

    companion object {
        const val KEY = "v2.pref.chapter_comment_perform"
        val DEFAULT = SEPARATE.entryKey
        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        fun key2mode(key: String): ChapterCommentPerformOption =
            values().find { it.entryKey == key } ?: SEPARATE
    }
}

enum class PlatFormOption(val entry: String, val entryKey: String) {
    NONE("無", "platform.none"),
    BLANK("空格", "platform.blank"),
    ONE("1", "platform.one"),
    TWO("2", "platform.two"),
    THREE("3", "platform.three"),
    FOUR("4", "platform.four"),
    FIVE("5", "platform.five"),
    ;

    companion object {
        const val KEY = "v2.pref.platform"

        val DEFAULT = ONE.entryKey
        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        fun key2value(key: String): String = when (key) {
            NONE.entryKey -> ""
            BLANK.entryKey -> " "
            ONE.entryKey -> "1"
            TWO.entryKey -> "2"
            THREE.entryKey -> "3"
            FOUR.entryKey -> "4"
            FIVE.entryKey -> "5"
            else -> ONE.entry
        }
    }
}

enum class UserAgentType(val key: String) {
    DESKTOP("desktop"),
    MOBILE("mobile"),
    APP("app"),
    CUSTOM("custom"),
    NONE("none"),
    ;

    companion object {
        fun getType(key: String): UserAgentType =
            UserAgentType.values().find { it.key == key } ?: CUSTOM
    }
}
