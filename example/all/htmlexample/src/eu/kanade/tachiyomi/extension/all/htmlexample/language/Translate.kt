package eu.kanade.tachiyomi.extension.all.htmlexample.language

internal fun String.localized(zh: String, en: String): String = if (this == "en") en else zh
