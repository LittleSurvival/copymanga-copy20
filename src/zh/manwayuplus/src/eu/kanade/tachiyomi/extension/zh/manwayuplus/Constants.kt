package eu.kanade.tachiyomi.extension.zh.manwayuplus

internal object PluginMetaData {
    const val ID = 1506592945012434101L
    const val NAME = "漫蛙2Plus"
    const val LANG = "zh"
    const val BASE_URL = "https://manwari.cc"

    const val DEFAULT_AES_KEY = "0B6666A0-BB59-1381-B746-a0E4C9AC"
    val EXTENSION_INFO = """
        https://github.com/LittleSurvival/copymanga-copy20
        支持我 : https://afdian.com/a/littlesurvival0001
        qq : 516631221
        tg : https://t.me/+ZOWwLAnYYvhlYzA9
        discord : https://discord.gg/kE2VAZk2pd
    """.trimIndent()
}

internal object PreferenceKeys {
    const val API_HOST = "v1.key.api_host"
    const val IMAGE_HOST = "v1.key.image_host"
    const val CC_OPTION = "v1.key.cc_option"
    const val AES_KEY = "v1.key.aes_key"
    const val EXTENSION_INFO = "v1.key.extension_info"
}

enum class ApiHostOption(
    val label: String,
    val host: String,
) {
    LINE1("路線一", PluginMetaData.BASE_URL),
    LINE2("路線二", "https://manwaan.cc"),
    LINE3("路線三", "https://manwaye.cc"),
    LINE4("路線四", "https://manware.cc"),
    LINE5("路線五", "https://manwaqi.cc"),
    LINE6("路線六", "https://manwana.cc"),
    ;

    companion object {
        val ENTRIES: Array<String> = values().map { it.label }.toTypedArray()
        val ENTRY_VALUES: Array<String> = values().map { it.host }.toTypedArray()
        val DEFAULT: String = LINE1.host

        val LEGACY_API_HOSTS = mapOf(
            "https://manwali.cc" to ApiHostOption.LINE1.host,
            "https://www.manwali.cc" to ApiHostOption.LINE1.host,
            "https://www.manwaan.cc" to ApiHostOption.LINE2.host,
            "https://www.manwaye.cc" to ApiHostOption.LINE3.host,
            "https://www.manware.cc" to ApiHostOption.LINE4.host,
            "https://www.manwaqi.cc" to ApiHostOption.LINE5.host,
            "https://www.manwana.cc" to ApiHostOption.LINE6.host,
        )
    }
}

enum class ImageHostOption(
    val label: String,
    val host: String,
) {
    FAST("高速源 (速度最快)", "tu.mwzu.cc"),
    STABLE("穩定源 (可用性高)", "svip.mwtt.cc"),
    BACKUP_ONE("備用源一", "fm.mwtt.cc"),
    BACKUP_TWO("備用源二", "mg.mwre.cc"),
    ;

    companion object {
        val ENTRIES: Array<String> = values().map { it.label }.toTypedArray()
        val ENTRY_VALUES: Array<String> = values().map { it.host }.toTypedArray()
        val DEFAULT: String = FAST.host
    }
}

enum class CCOption(
    val label: String,
    val value: String,
) {
    SIMPLIFIED("简体中文", "zh-cn"),
    TRADITIONAL("繁體中文", "zh-tw"),
    ;

    companion object {
        val ENTRIES: Array<String> = values().map { it.label }.toTypedArray()
        val ENTRY_VALUES: Array<String> = values().map { it.value }.toTypedArray()
        val DEFAULT: String = SIMPLIFIED.value
    }
}
