package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.language

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.CCOption
import eu.kanade.tachiyomi.lib.chineseutils.ChineseUtils

fun String.convertCC(option: CCOption): String = when (option) {
    CCOption.SIMPLIFIED -> ChineseUtils.toSimplified(this)
    CCOption.TRADITIONAL -> ChineseUtils.toTraditional(this)
}
