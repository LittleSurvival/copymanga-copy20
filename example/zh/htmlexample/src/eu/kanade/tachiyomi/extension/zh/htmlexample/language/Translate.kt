package eu.kanade.tachiyomi.extension.zh.htmlexample.language

internal fun String.localized(zh: String, en: String): String = if (this == "en") en else zh
