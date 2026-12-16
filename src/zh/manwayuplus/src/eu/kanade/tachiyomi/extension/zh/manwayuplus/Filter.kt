package eu.kanade.tachiyomi.extension.zh.manwayuplus

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

internal data class FilterOption(
    val label: String,
    val value: Int,
)

internal open class IntSelectFilter(
    name: String,
    private val options: Array<FilterOption>,
) : Filter.Select<String>(name, options.map { it.label }.toTypedArray()) {
    val selectedValue: Int
        get() = options[state].value
}

internal class LevelFilter : IntSelectFilter(
    "等級",
    arrayOf(
        FilterOption("全部", 0),
        FilterOption("普通", 1),
        FilterOption("VIP無碼", 2),
    ),
)

internal class TypeFilter : IntSelectFilter(
    "類型",
    arrayOf(
        FilterOption("全部", 0),
        FilterOption("一般向", 1),
        FilterOption("BL向", 2),
        FilterOption("TL向", 3),
        FilterOption("GL向", 5),
        FilterOption("禁漫", 4),
    ),
)

internal class ThemeFilter : Filter.Select<String>("主題", THEMES.map { it.label }.toTypedArray()) {
    val selectedSlug: String
        get() = THEMES[state].slug

    private data class Theme(
        val label: String,
        val slug: String,
    )

    private companion object {
        val THEMES = listOf(
            Theme("全部", ""),
            Theme("熱血", "hotblooded"),
            Theme("玄幻", "xuanhuan"),
            Theme("戀愛", "romance"),
            Theme("冒險", "adventure"),
            Theme("古風", "historical"),
            Theme("都市", "urban"),
            Theme("穿越", "transmigration"),
            Theme("奇幻", "fantasy"),
            Theme("搞笑", "comedy"),
            Theme("少男", "shounen"),
            Theme("戰鬥", "action"),
            Theme("重生", "rebirth"),
            Theme("逆襲", "counterattack"),
            Theme("爆笑", "hilarious"),
            Theme("少年", "youth"),
            Theme("後宮", "harem"),
            Theme("系統", "system"),
            Theme("BL", "bl"),
            Theme("韓漫", "manhwa"),
            Theme("完整版", "fullversion"),
            Theme("19r", "19plus"),
            Theme("台版", "taiwanver"),
        )
    }
}

internal class AreaFilter : IntSelectFilter(
    "地區",
    arrayOf(
        FilterOption("全部", 0),
        FilterOption("韓國", 2),
        FilterOption("日漫", 3),
        FilterOption("國漫", 4),
        FilterOption("台漫", 5),
        FilterOption("其他", 6),
        FilterOption("未分類", 1),
    ),
)

internal class StatusFilter : IntSelectFilter(
    "狀態",
    arrayOf(
        FilterOption("全部", -1),
        FilterOption("連載中", 0),
        FilterOption("已完結", 1),
    ),
)

internal class SortFilter : IntSelectFilter(
    "排序",
    arrayOf(
        FilterOption("更新", 0),
        FilterOption("新作", 1),
        FilterOption("熱門", 3),
    ),
)

internal fun manwaFilterList(): FilterList = FilterList(
    LevelFilter(),
    TypeFilter(),
    ThemeFilter(),
    AreaFilter(),
    StatusFilter(),
    SortFilter(),
)
