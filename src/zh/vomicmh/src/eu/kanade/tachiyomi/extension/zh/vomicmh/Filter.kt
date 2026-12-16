package eu.kanade.tachiyomi.extension.zh.vomicmh

import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ThemeResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.parseResult
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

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
    values = arrayOf("请先加载热门或最新，再重置筛选以显示主题"),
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

internal class VomicFilters(private val client: OkHttpClient) {
    private val loading = AtomicBoolean()

    @Volatile
    private var themes: List<Tag> = emptyList()

    suspend fun resetThemeFilter() {
        if (themes.isNotEmpty() || !loading.compareAndSet(false, true)) return
        try {
            val response = client.newCall(GET(ApiRepo.THEME_URL)).awaitSuccess()
            val tags = response.use { parseResult<ThemeResult>(it) }
            if (tags.isNotEmpty()) themes = listOf(Tag("全部", "0")) + tags.map { Tag(it.name, it.id.toString()) }
        } catch (_: IOException) {
            // Theme metadata is optional. The next catalogue load will retry.
        } finally {
            loading.set(false)
        }
    }

    fun getFilterList(): FilterList {
        val options = themes
        val theme = if (options.isEmpty()) RefreshThemeInfo() else ThemeFilter(options)
        return FilterList(
            Filter.Header("本插件唯一更新地址為Github(made by thenano)"),
            Filter.Separator(),
            Filter.Header("搜索時無效"),
            RankFilter(),
            Filter.Separator(),
            Filter.Header("搜索和查看排行榜時無效"),
            theme,
            SortFilter(),
            ProcessFilter(),
            CreativityFilter(),
        )
    }
}
