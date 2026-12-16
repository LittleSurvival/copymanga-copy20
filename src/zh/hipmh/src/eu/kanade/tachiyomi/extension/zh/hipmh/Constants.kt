package eu.kanade.tachiyomi.extension.zh.hipmh

object PluginMetaData {
    const val ID = 10879178251255350L
    const val NAME = "嬉皮漫畫"
    const val LANG = "zh"
    const val BASE_URL = "https://m.hipmh.com"
    const val API_URL = "https://hipapi1.s3file.top"
    const val READER_URL = "https://reader.hipmh.top"
    const val COVER_URL = "https://cover.s3imgs.top"
    const val USER_AGENT = "Mozilla/5.0"
    val imageHosts = setOf(
        "hip-tx-1.s3imgs.top",
        "hip-cf-1.s3imgs.top",
        "hip-tx-s1.s3imgs.top",
        "hip-cf-s1.s3imgs.top",
    )
}

enum class ReadingLine(val label: String, val value: String) {
    FIRST("線路1", "line1"),
    SECOND("線路2", "line2"),
    ;

    companion object {
        const val KEY = "reading_line"

        fun from(value: String?): ReadingLine = values().find { it.value == value } ?: FIRST
    }
}

enum class ChineseVariant(val label: String, val value: String) {
    SIMPLIFIED("简体", "simplified"),
    TRADITIONAL("繁體", "traditional"),
    ;

    companion object {
        const val KEY = "chinese_variant"

        fun from(value: String?): ChineseVariant = values().find { it.value == value } ?: SIMPLIFIED
    }
}
