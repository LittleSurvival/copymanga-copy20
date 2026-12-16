package eu.kanade.tachiyomi.extension.zh.restexample.language

internal fun String.localized(zh: String, en: String): String = if (this == "en") en else zh
