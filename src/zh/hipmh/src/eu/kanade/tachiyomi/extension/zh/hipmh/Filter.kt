package eu.kanade.tachiyomi.extension.zh.hipmh

import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

// Union of home/navigation/explore entries. Paths are resolved to current filter
// IDs from #manga-list-container, never inferred from a slug or display index.
val browseOptions: List<Pair<String, String>> = listOf(
    "人氣榜" to ApiRepo.POPULAR,
    "本週熱門" to "/weekly",
    "首頁推薦" to "/",
    "首頁近期更新" to ApiRepo.RECENT,
    "最新上架" to "/new-releases",
    "完結推薦" to "/completed",
    "隨機作品" to ApiRepo.RANDOM,
    "類型 · 國漫" to "/category/cn",
    "類型 · 韓漫" to "/category/ko",
    "類型 · 日漫" to "/category/jp",
    "題材 · 系統" to "/genre/xi-tong",
    "題材 · 玄幻" to "/genre/xuan-huan",
    "題材 · 穿越" to "/genre/chuan-yue",
    "題材 · 大女主" to "/genre/da-nv-zhu",
    "題材 · 逆襲" to "/genre/ni-xi",
    "題材 · 武俠" to "/genre/wu-xia",
    "題材 · 重生" to "/genre/chong-sheng",
    "題材 · 動作" to "/genre/dong-zuo",
    "題材 · 冒險" to "/genre/mao-xian",
    "題材 · 復仇" to "/genre/fu-chou",
    "題材 · 異能" to "/genre/yi-neng",
    "題材 · 劇情" to "/genre/ju-qing",
    "題材 · 宮鬥" to "/genre/gong-dou",
    "標籤 · 高分韓漫" to "/tag/gao-fen-han-man",
    "標籤 · 高分國漫" to "/tag/gao-fen-guo-man",
    "標籤 · 人氣榜新上榜" to "/tag/ren-qi-bang-xin-shang-bang",
    "標籤 · 完結榜新上榜" to "/tag/wan-jie-bang-xin-shang-bang",
    "狀態 · 連載中" to "/status/ongoing",
    "狀態 · 已完結" to "/status/completed",
)

class BrowseFilter : Filter.Select<String>("探索／榜單／分類", browseOptions.map { it.first }.toTypedArray()) {
    val path: String get() = browseOptions.getOrElse(state) { browseOptions.first() }.second
}

class SortFilter : Filter.Select<String>("分類排序", arrayOf("更新", "熱門", "最新")) {
    val value: String get() = sortOptions.getOrElse(state) { sortOptions.first() }

    companion object {
        val sortOptions = listOf("updated", "popular", "latest")
    }
}

internal fun isBrowsePath(path: String): Boolean =
    path.matches(Regex("/(category|genre|tag|status|author)/[^/]+")) || browseOptions.any { it.second == path }

fun hipFilters(): FilterList = FilterList(
    Filter.Header("輸入關鍵字時使用文字搜尋；留空才套用分類。"),
    BrowseFilter(),
    SortFilter(),
    Filter.Header("排序適用於類型、題材、標籤與狀態；榜單保留網站排名。"),
    Filter.Header("也可搜尋嬉皮作品、作者、題材或標籤頁網址。"),
)
