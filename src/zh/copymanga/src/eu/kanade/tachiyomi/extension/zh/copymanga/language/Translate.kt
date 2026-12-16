package eu.kanade.tachiyomi.extension.zh.copymanga.language

import eu.kanade.tachiyomi.extension.zh.copymanga.CCOption
import eu.kanade.tachiyomi.lib.chineseutils.ChineseUtils

fun translate(text: String, type: CCOption): String = when (type) {
    CCOption.TRADITIONAL -> ChineseUtils.toTraditional(text)
    CCOption.SIMPLIFIED -> ChineseUtils.toSimplified(text)
    else -> text
}
