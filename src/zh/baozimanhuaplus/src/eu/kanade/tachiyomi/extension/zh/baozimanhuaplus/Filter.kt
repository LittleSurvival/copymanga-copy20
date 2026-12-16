package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

private data class Tag(val name: String, val value: String)

private val typeOptions: Array<Tag> = arrayOf(
    Tag("全部", "all"),
    Tag("戀愛", "lianai"),
    Tag("純愛", "chunai"),
    Tag("古風", "gufeng"),
    Tag("異能", "yineng"),
    Tag("懸疑", "xuanyi"),
    Tag("劇情", "juqing"),
    Tag("科幻", "kehuan"),
    Tag("奇幻", "qihuan"),
    Tag("玄幻", "xuanhuan"),
    Tag("穿越", "chuanyue"),
    Tag("冒險", "mouxian"),
    Tag("推理", "tuili"),
    Tag("武俠", "wuxia"),
    Tag("格鬥", "gedou"),
    Tag("戰爭", "zhanzheng"),
    Tag("熱血", "rexie"),
    Tag("搞笑", "gaoxiao"),
    Tag("大女主", "danuzhu"),
    Tag("都市", "dushi"),
    Tag("總裁", "zongcai"),
    Tag("後宮", "hougong"),
    Tag("日常", "richang"),
    Tag("韓漫", "hanman"),
    Tag("少年", "shaonian"),
    Tag("其它", "qita"),
)

private val regionOptions: Array<Tag> = arrayOf(
    Tag("全部", "all"),
    Tag("國漫", "cn"),
    Tag("日本", "jp"),
    Tag("韓國", "kr"),
    Tag("歐美", "en"),
)

private val stateOptions: Array<Tag> = arrayOf(
    Tag("全部", "all"),
    Tag("連載中", "serial"),
    Tag("已完結", "pub"),
)

private val initialOptions: Array<Tag> = arrayOf(
    Tag("全部", "*"),
    Tag("ABCD", "ABCD"),
    Tag("EFGH", "EFGH"),
    Tag("IJKL", "IJKL"),
    Tag("MNOP", "MNOP"),
    Tag("QRST", "QRST"),
    Tag("UVW", "UVW"),
    Tag("XYZ", "XYZ"),
    Tag("0-9", "0-9"),
)

internal class TypeFilter : Filter.Select<String>(
    "主題",
    typeOptions.map { it.name }.toTypedArray(),
) {
    val value: String get() = typeOptions.getOrElse(state) { typeOptions.first() }.value
}

internal class RegionFilter : Filter.Select<String>(
    "地區",
    regionOptions.map { it.name }.toTypedArray(),
) {
    val value: String get() = regionOptions.getOrElse(state) { regionOptions.first() }.value
}

internal class StateFilter : Filter.Select<String>(
    "連載狀態",
    stateOptions.map { it.name }.toTypedArray(),
) {
    val value: String get() = stateOptions.getOrElse(state) { stateOptions.first() }.value
}

internal class InitialFilter : Filter.Select<String>(
    "作品名開頭",
    initialOptions.map { it.name }.toTypedArray(),
) {
    val value: String get() = initialOptions.getOrElse(state) { initialOptions.first() }.value
}

internal fun baoziFilters(): FilterList = FilterList(
    Filter.Header("本插件唯一更新地址為Github(made by thenano)"),
    Filter.Separator(),
    Filter.Header("搜索作者/標題時無效"),
    TypeFilter(),
    RegionFilter(),
    StateFilter(),
    InitialFilter(),
)
