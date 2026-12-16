package eu.kanade.tachiyomi.extension.zh.vomicmh.language

import eu.kanade.tachiyomi.extension.zh.vomicmh.CCOption
import eu.kanade.tachiyomi.lib.chineseutils.ChineseUtils

object Translate {
    fun get(input: String, option: CCOption): String = when (option) {
        CCOption.SIMPLIFIED -> ChineseUtils.toSimplified(input)
        CCOption.TRADITIONAL -> ChineseUtils.toTraditional(input)
    }

    fun fixQueryToSimplified(input: String): String = ChineseUtils.toSimplified(input)
}
