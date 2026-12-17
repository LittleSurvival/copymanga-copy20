package eu.kanade.tachiyomi.extension.zh.copymanga

import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ThemeResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.parseResult
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import okhttp3.Response
import java.util.regex.PatternSyntaxException

internal data class Tag(val name: String, val pathWord: String)

internal class CommentFilter(rules: String) {
    private val patterns = rules.lineSequence().mapIndexedNotNull { index, rule ->
        if (rule.isBlank()) return@mapIndexedNotNull null
        try {
            Regex(rule)
        } catch (e: PatternSyntaxException) {
            throw IllegalArgumentException("吐槽屏蔽规则第 ${index + 1} 行正则无效：${e.description}", e)
        }
    }.toList()

    fun isBlocked(comment: String): Boolean = patterns.any { it.containsMatchIn(comment) }
}

private val typeFilter: List<Tag> = listOf(
    Tag("全部", ""),
    Tag("名称", "name"),
    Tag("作者", "author"),
    Tag("汉化组", "local"),
)

private val rankFilter: List<Tag> = listOf(
    Tag("不查看", ""),
    Tag("日榜(上升最快)", "day"),
    Tag("周榜(最近7天)", "week"),
    Tag("月榜(最近30天)", "month"),
    Tag("总榜单(即热门排序)", "total"),
)

private val audienceFilter: List<Tag> = listOf(
    Tag("默認(男頻)", "male"),
    Tag("男频", "male"),
    Tag("女频", "female"),
)

private val sortFilter: List<Tag> = listOf(
    Tag("热门", "popular"),
    Tag("更新时间", "datetime_updated"),
)

private val regionFilter: List<Tag> = listOf(
    Tag("全部", ""),
    Tag("日本", "japan"),
    Tag("韩国", "korea"),
    Tag("欧美", "west"),
    Tag("已完结", "finish"),
)

private val freeTypeFilter: List<Tag> = listOf(
    Tag("全部", ""),
    Tag("免费", "1"),
    Tag("付费", "2"),
)

private val migrateFilter: List<Tag> = listOf(
    Tag("無", ""),
    Tag("源站收藏 (切换域名获取拷贝/热辣的收藏)", "migrate"),
)

internal class TypeFilter : Filter.Select<String>(
    name = "搜尋類型",
    values = typeFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = typeFilter.getOrElse(state) { typeFilter.first() }.pathWord
}

internal class RankFilter : Filter.Select<String>(
    name = "排行榜",
    values = rankFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = rankFilter.getOrElse(state) { rankFilter.first() }.pathWord
}

internal class AudienceFilter : Filter.Select<String>(
    name = "受众类型 (仅限拷贝)",
    values = audienceFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = audienceFilter.getOrElse(state) { audienceFilter.first() }.pathWord
}

internal class SortFilter : Filter.Sort(
    name = "排序方式",
    values = sortFilter.map { it.name }.toTypedArray(),
    state = Selection(1, true),
) {
    val ordering: String
        get() {
            val selection = state ?: return "-datetime_updated"
            val field = sortFilter.getOrNull(selection.index)?.pathWord ?: return "-datetime_updated"
            return if (selection.ascending) field else "-$field"
        }
}

internal class RegionFilter : Filter.Select<String>(
    name = "地區/狀態 (仅限拷贝)",
    values = regionFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = regionFilter.getOrElse(state) { regionFilter.first() }.pathWord
}

internal class ThemeFilter(private val options: List<Tag>) : Filter.Select<String>(
    name = "題材",
    values = options.map { it.name }.toTypedArray(),
) {
    val value: String get() = options.getOrElse(state) { options.first() }.pathWord
}

internal class RefreshThemeInfo : Filter.Select<String>(
    name = "題材",
    values = arrayOf("題材尚未載入，請稍後重置篩選"),
)

internal class FreeTypeFilter : Filter.Select<String>(
    name = "免费/付费 (仅限热辣)",
    values = freeTypeFilter.map { it.name }.toTypedArray(),
) {
    val value: String get() = freeTypeFilter.getOrElse(state) { freeTypeFilter.first() }.pathWord
}

internal class MigrateFilter : Filter.Select<String>(
    name = "拷贝/热辣源站书柜 (需登入)",
    values = migrateFilter.map { it.name }.toTypedArray(),
) {
    val enabled: Boolean get() = state == 1
}

internal fun copyFilters(themes: List<Tag>?): FilterList = FilterList(
    Filter.Header("\"本插件唯一更新地址為Github(made by thenano)\""),
    Filter.Separator(),
    TypeFilter(),
    Filter.Separator(),
    RankFilter(),
    AudienceFilter(),
    Filter.Separator(),
    Filter.Header("搜索文本，查看排行榜時無效"),
    SortFilter(),
    RegionFilter(),
    if (themes.isNullOrEmpty()) RefreshThemeInfo() else ThemeFilter(themes),
    FreeTypeFilter(),
    Filter.Separator(),
    Filter.Header("使用時其他篩選均無效"),
    MigrateFilter(),
)

internal fun parseThemes(response: Response): List<Tag>? {
    val tags = parseResult<ThemeResult>(response).themeList
    if (tags.isEmpty()) return null
    val total = tags.sumOf { it.count }
    return listOf(Tag("全部 ($total)", "")) + tags.map { Tag("${it.name} (${it.count})", it.pathWord) }
}
