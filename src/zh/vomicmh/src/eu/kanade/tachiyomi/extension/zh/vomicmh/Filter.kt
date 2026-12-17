package eu.kanade.tachiyomi.extension.zh.vomicmh

import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ThemeResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.parseResult
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import okhttp3.Response

internal data class Tag(val name: String, val pathWord: String)

private val sortFilter: List<Tag> = listOf(
    Tag("最新", "process_at"),
    Tag("热门", "hot_value"),
)

private val processFilter: List<Tag> = listOf(
    Tag("全部", ""),
    Tag("连载中", "连载中"),
    Tag("已完结", "已完结"),
)

private val creativityFilter: List<Tag> = listOf(
    Tag("全部", "全部"),
    Tag("原创", "原创"),
    Tag("汉化", "汉化"),
    Tag("转载", "转载"),
)

internal class ThemeFilter(private val options: List<Tag>) : Filter.Select<String>(
    name = "主题",
    values = options.map { it.name }.toTypedArray(),
) {
    val value: String get() = options.getOrElse(state) { options.first() }.pathWord
}

internal class RefreshThemeInfo : Filter.Select<String>(
    name = "主题",
    values = arrayOf("主题尚未加载，请稍后重置筛选"),
)

internal class SortFilter : Filter.Select<String>(
    name = "排序",
    values = sortFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = sortFilter.getOrElse(state) { sortFilter.first() }.pathWord
}

internal class ProcessFilter : Filter.Select<String>(
    name = "连载状态",
    values = processFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = processFilter.getOrElse(state) { processFilter.first() }.pathWord
}

internal class CreativityFilter : Filter.Select<String>(
    name = "创作类型",
    values = creativityFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = creativityFilter.getOrElse(state) { creativityFilter.first() }.pathWord
}

private val rankFilter: List<Tag> = listOf(
    Tag("不查看", "-1"),
    Tag("漫评榜", "3"),
    Tag("热门榜", "1"),
    Tag("收藏榜", "2"),
    Tag("更新榜", "4"),
    Tag("连载榜", "7"),
    Tag("完结榜", "8"),
    Tag("差评榜", "9"),
)

internal class RankFilter : Filter.Select<String>(
    name = "排行榜",
    values = rankFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = rankFilter.getOrElse(state) { rankFilter.first() }.pathWord
}

internal fun parseThemes(response: Response): List<Tag>? {
    val tags = parseResult<ThemeResult>(response)
    if (tags.isEmpty()) return null
    return listOf(Tag("全部", "0")) + tags.map { Tag(it.name, it.id.toString()) }
}

internal fun vomicFilters(themes: List<Tag>?): FilterList = FilterList(
    Filter.Header("本插件唯一更新地址為Github(made by thenano)"),
    Filter.Separator(),
    Filter.Header("搜索時無效"),
    RankFilter(),
    Filter.Separator(),
    Filter.Header("搜索和查看排行榜時無效"),
    if (themes.isNullOrEmpty()) RefreshThemeInfo() else ThemeFilter(themes),
    SortFilter(),
    ProcessFilter(),
    CreativityFilter(),
)
