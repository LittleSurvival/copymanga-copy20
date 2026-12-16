package eu.kanade.tachiyomi.extension.zh.manwayuplus.language

import eu.kanade.tachiyomi.extension.zh.manwayuplus.CCOption
import eu.kanade.tachiyomi.lib.chineseutils.ChineseUtils

fun String.convertCC(option: CCOption): String = when (option) {
    CCOption.SIMPLIFIED -> ChineseUtils.toSimplified(this)
    CCOption.TRADITIONAL -> ChineseUtils.toTraditional(this)
}
