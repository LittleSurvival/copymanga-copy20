package eu.kanade.tachiyomi.extension.zh.hipmh.language

import eu.kanade.tachiyomi.extension.zh.hipmh.ChineseVariant
import eu.kanade.tachiyomi.lib.chineseutils.ChineseUtils

fun String.translate(variant: ChineseVariant): String = when (variant) {
    ChineseVariant.SIMPLIFIED -> ChineseUtils.toSimplified(this)
    ChineseVariant.TRADITIONAL -> ChineseUtils.toTraditional(this)
}
