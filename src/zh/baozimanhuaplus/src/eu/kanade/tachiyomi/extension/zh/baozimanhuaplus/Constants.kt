package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

internal object PluginMetaData {
    const val ID = 4654438345013653772L
    const val NAME = "包子漫画Plus"
    const val LANG = "zh"
    const val SITE_URL = "https://www.baozimh.com"
    const val LAST_CHAPTER_MARK = "/last_chapter"
    val readerHosts = listOf(
        "appgb-vdkr.baozimh.com",
        "appgb1-vdkr.baozimh.com",
        "appgb2-vdkr.baozimh.com",
    )

    val EXTENSION_INFO = """
        https://github.com/LittleSurvival/copymanga-copy20
        支持我 : https://afdian.com/a/littlesurvival0001
        qq : 516631221
        tg : https://t.me/+ZOWwLAnYYvhlYzA9
        discord : https://discord.gg/kE2VAZk2pd
    """.trimIndent()
}

internal object PreferenceKeys {
    const val PLUGIN_INFO = "v1.key.plguin_info"
    const val API_OPTION = "v1.key.api_option"
    const val IMAGE_CDN = "v1.key.image_cdn_option"
    const val CHAPTER_QUALITY = "v1.key.chapter_quality"
    const val ANTI_WATERMARK = "v1.key.anti_watermark"
    const val CC_OPTION = "v1.key.cc_option"
}

enum class ApiDomainOption(val entryKey: String, val description: String = "") {
    BAOZI_MAIN("www.baozimh.com", "(主站，可能需要瀏覽器驗證)"),
    BAOZIMH_CN("cn.baozimh.com", "(可能需要瀏覽器驗證)"),
    BAOZIMH_TW("tw.baozimh.com", "(可能需要 Cloudflare 驗證)"),
    BAOZIMH_WWW("www.baozimh.com", "(可能需要瀏覽器驗證)"),
    WEBMOTA_CN("cn.webmota.com", "(網頁最新話圖片異常)"),
    WEBMOTA_TW("tw.webmota.com"),
    WEBMOTA_WWW("www.webmota.com"),
    KUKUC_CN("cn.kukuc.co", "(網頁最新話圖片異常)"),
    KUKUC_TW("tw.kukuc.co"),
    KUKUC_WWW("www.kukuc.co"),
    TWMANGA_CN("cn.twmanga.com", "(網頁最新話圖片異常)"),
    TWMANGA_TW("tw.twmanga.com"),
    TWMANGA_WWW("www.twmanga.com"),
    DINNERKU_CN("cn.dinnerku.com", "(網頁最新話圖片異常)"),
    DINNERKU_TW("tw.dinnerku.com"),
    DINNERKU_WWW("www.dinnerku.com"),
    TWBZMG_WWW("www.twbzmg.com", "(網站章節轉址使用)"),
    ;

    companion object {
        val ENTRY: Array<String> = values().map { "${it.entryKey} ${it.description}" }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()
        val DEFAULT: String = WEBMOTA_TW.entryKey
    }
}

enum class ImageCDNDomainOption(
    val entryKey: String,
    val description: String = "",
    val availableForRandom: Boolean = true,
) {
    DEFAULT_OPTION("default", "(不啟用)", false),
    RANDOM_OPTION("random", "(隨機)", false),

    // Hosts observed in the official app and public reader on 2026-11-14.
    S1_BAOZICDN("s1.baozicdn.com", "(官方 App 圖片)"),
    S_BAOZICDN("s.baozicdn.com", "(官方 App 圖床)"),
    S1_BZCDN("s1.bzcdn.net", "(網站圖床)"),
    S2_BZCDN("s2.bzcdn.net", "(網站圖床)"),

    // Taiwan CDN
    STATIC_TW_BAOZIMH("static-tw.baozimh.com", "(台北)"),
    AS_BAOZIMH("as.baozimh.com", "(台北)"),
    AS1_BAOZIMH("as1.baozimh.com", "(台北)"),
    AS2_BAOZIMH("as2.baozimh.com", "(台北)"),

    // CN / HK
    AS_DPA1_CNHK("as-dpa1-cnhk.baozicdn.com", "(香港)"),
    AS1_DPA1_CNHK("as1-dpa1-cnhk.baozicdn.com", "(香港)"),
    AS2_DPA1_CNHK("as2-dpa1-cnhk.baozicdn.com", "(香港)"),

    // US / Los Angeles
    AS_RSA1_USLA("as-rsa1-usla.baozicdn.com", "(洛杉磯)"),
    AS_RSM1_USLA("as-rsm1-usla.baozicdn.com", "(洛杉磯)"),
    AS1_RSA1_USLA("as1-rsa1-usla.baozicdn.com", "(洛杉磯)"),
    AS2_RSA1_USLA("as2-rsa1-usla.baozicdn.com", "(洛杉磯)"),
    AS1_RSM1_USLA("as1-rsm1-usla.baozicdn.com", "(洛杉磯)"),
    AS2_RSM1_USLA("as2-rsm1-usla.baozicdn.com", "(洛杉磯)"),

    // US / Phoenix
    AS_OGSM1_USPHO("as-ogsm1-uspho.baozicdn.com", "(鳳凰城)"),
    AS1_OGSM1_USPHO("as1-ogsm1-uspho.baozicdn.com", "(鳳凰城)"),

    // NL / Amsterdam
    AS_MHA1_NLAMS("as-mha1-nlams.baozicdn.com", "(無法連線)", false),
    AS1_MHA1_NLAMS("as1-mha1-nlams.baozicdn.com", "(無法連線)", false),
    AS2_MHA1_NLAMS("as2-mha1-nlams.baozicdn.com", "(無法連線)", false),
    ;

    companion object {
        val ENTRY: Array<String> = values().map { "${it.entryKey} ${it.description}" }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()
        private val RANDOM_HOSTS = values().filter { it.availableForRandom }.map { it.entryKey }
        val RANDOM: String get() = RANDOM_HOSTS.random()

        val DEFAULT: String = DEFAULT_OPTION.entryKey
    }
}

enum class ChapterQuality(val key: String, val label: String) {
    SITE("site", "跟隨站點"),
    ORIGINAL("original", "原圖"),
    WIDTH_640("640", "640p"),
}

enum class CCOption(val entry: String, val entryKey: String) {
    SIMPLIFIED("简体中文", "zh-cn"),
    TRADITIONAL("繁體中文", "zh-tw"),
    ;

    companion object {
        val ENTRY: Array<String> = values().map { it.entry }.toTypedArray()
        val ENTRY_KEYS: Array<String> = values().map { it.entryKey }.toTypedArray()
        val DEFAULT: String = SIMPLIFIED.entryKey
    }
}
