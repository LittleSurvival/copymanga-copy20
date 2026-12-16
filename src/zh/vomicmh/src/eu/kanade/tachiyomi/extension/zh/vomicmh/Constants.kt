package eu.kanade.tachiyomi.extension.zh.vomicmh

object PluginMetaData {
    const val ID = 3001986353L
    const val APP_NAME = "vomic漫+"
    const val LANG = "zh"
    const val BASE_URL = "https://vomicmh.com/"
    const val API_HOST = "43.143.245.32"
    const val IMAGE_HOST = "cdm.vomicer.com"
    const val SUPPORT_LATEST = true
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

object PreferencesKeys {
    const val ONLY_UPDATE_LINK = "key.extension_update_link"
    const val USER_EMAIL = "key.user_email"
    const val USER_PASSWORD = "key.user_password"
    const val TOKEN = "key.token"
    const val CHAPTER_COMMENT = "key.chapter_comment"

    val PASSWORD_SUMMARY = """
        輸入密碼後嘗試登入(或刷新登入狀態)
        登入信息會在此更新 :
        %s
    """.trimIndent()
}

enum class ResolutionOption(
    private val entry: String,
    private val entryKey: String,
    val imageSuffix: String,
) {
    HIGH_QUALITY("高清", "key.resolution.high_quality", "imageMogr2/thumbnail/800x/format/webp/quality/75"),
    ORIGINAL("原畫", "key.resolution.original", "imageMogr2/format/webp"),
    ;

    companion object {
        const val KEY = "key.resolution"
        val DEFAULT = HIGH_QUALITY.entryKey
        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        fun getOption(key: String?): ResolutionOption = values().find { it.entryKey == key } ?: HIGH_QUALITY
    }
}

enum class CCOption(private val entry: String, private val entryKey: String) {
    SIMPLIFIED("简体", "key.cco.simplified"),
    TRADITIONAL("繁體", "key.cco.traditional"),
    ;

    companion object {
        const val KEY = "key.cco"
        val DEFAULT = SIMPLIFIED.entryKey
        val ENTRIES: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()

        fun getOption(key: String?): CCOption =
            values().find { it.entryKey == key } ?: SIMPLIFIED
    }
}
