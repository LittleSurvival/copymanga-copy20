package eu.kanade.tachiyomi.extension.all.restexample

import eu.kanade.tachiyomi.extension.all.restexample.language.localized
import eu.kanade.tachiyomi.source.model.Filter

private data class Option(val zh: String, val en: String, val code: String) {
    fun label(lang: String): String = lang.localized(zh, en)
}

private val genres = listOf(
    Option("全部", "All", ""),
    Option("奇幻", "Fantasy", "17"),
    Option("戀愛", "Romance", "42"),
)
private val sorts = listOf(
    Option("熱門", "Popular", "views"),
    Option("最新更新", "Updated", "updated"),
)

internal class GenreFilter(lang: String) : Filter.Select<String>(
    lang.localized("題材", "Genre"),
    genres.map { it.label(lang) }.toTypedArray(),
) {
    val value: String? get() = genres.getOrNull(state)?.code?.takeIf { it.isNotEmpty() }
}

internal class SortFilter(lang: String) : Filter.Select<String>(
    lang.localized("排序", "Order"),
    sorts.map { it.label(lang) }.toTypedArray(),
) {
    val value: String get() = sorts.getOrNull(state)?.code ?: sorts.first().code
}
