# 從選項到網站請求

沿用[列表教學](catalogue.md)的虛構網站、`ApiRepo.books` 與 `loadBooks`。Mihon 用 `getFilterList()` 建立畫面，使用者按下套用後，書源在 `getSearchManga` 收到選好的狀態。讀傳進來的 `filters`，重建一份選單會丟掉使用者的選擇。要找真正的關鍵字請求，先看[搜尋框與完整結果](search.md)。

**對照範例**　在多語 REST 的 [Filter.kt](../../../example/all/restexample/src/eu/kanade/tachiyomi/extension/all/restexample/Filter.kt) 找到「戀愛」和「Romance」共用的代碼 `42`，再看 [RestExample.kt](../../../example/all/restexample/src/eu/kanade/tachiyomi/extension/all/restexample/RestExample.kt) 的 `getFilterList` 和 `getSearchManga` 怎麼建立選單、送出選到的值。

## 先在網站一次改一項

下拉選單、分類連結、標籤、排行榜分頁、升降箭頭或進階搜尋裡的勾選框都可能是篩選入口。先找到會改變作品集合或順序的動作。開啟 Network，在同一個分類頁依序切換「全部 → 奇幻 → 戀愛」。觀察路徑、網址參數、表單或 JSON 本文，確認結果確實改變。

| 畫面 | 選項索引 | 範例站收到的值 |
|---|---:|---|
| 全部 | 0 | 省略 genre |
| 奇幻 | 1 | genre=17 |
| 戀愛 | 2 | genre=42 |

這裡選到奇幻時 `state` 是 1，網站需要的值是 17。把文字與網站值放在同一張表，畫面與請求都從它取值。

再試「奇幻＋完結」「奇幻＋關鍵字」與「換到週榜」。如果點週榜後題材被清空，檢查是否切到另一個端點。若網站只在當前分類內搜尋，續頁也要保留分類路徑。選回全部時，確認網站要省略欄位、傳空字串，還是送固定代碼。

## Filter.kt

```kotlin
private val genres = listOf("全部" to null, "奇幻" to "17", "戀愛" to "42")
private val sorts = listOf("熱門" to "views", "最新更新" to "updated")

internal class GenreFilter : Filter.Select<String>(
    "題材",
    genres.map { it.first }.toTypedArray(),
) {
    val value: String? get() = genres.getOrNull(state)?.second
}

internal class SortFilter : Filter.Select<String>(
    "排序",
    sorts.map { it.first }.toTypedArray(),
) {
    val value: String get() = sorts.getOrNull(state)?.second ?: sorts.first().second
}
```

`Filter` 和 `FilterList` 來自 `eu.kanade.tachiyomi.source.model`。單選用 `Select`，獨立開關用 `CheckBox`，可多選題材用 `Group` 包多個 `CheckBox`。多選的編碼方式依請求決定，例如重複的 genre 欄位或逗號分隔。只有網站支援正反排序時才提供方向選項。

## Example.kt

範例站支援關鍵字與題材、排序一起查。依型別取出選項，這樣加入說明文字或調整選單順序都不影響取值。

```kotlin
override fun getFilterList(): FilterList = FilterList(
    GenreFilter(),
    SortFilter(),
)

override suspend fun getSearchManga(
    page: Int,
    query: String,
    filters: FilterList,
): MangasPage {
    val genre = filters.filterIsInstance<GenreFilter>().firstOrNull()?.value
    val sort = filters.filterIsInstance<SortFilter>().firstOrNull()?.value ?: "views"
    return loadBooks(ApiRepo.books(page, sort, genre, query))
}
```

網站文字搜尋若有獨立端點，參考[關鍵字與分類分流的完整寫法](search.md#表單搜尋)。排行、作者或書櫃等選項若互斥，將優先順序寫在選單提示裡，並讓程式與提示一致。

若分類來自遠端，在正常的 suspend 請求中更新快取，避免在 `getFilterList()` 阻塞網路。每個選單實例保存建立時的選項快照，讀取 state 時使用同一份快照。首次沒有資料時仍可提供全部，刷新失敗保留上次有效選項。

## 在 Mihon 重做一次

| 操作 | 預期請求或結果 |
|---|---|
| 留空關鍵字，選奇幻和最新更新 | `/books?sort=updated&page=1&genre=17` |
| 往下翻頁 | 只把 page 改為 2 |
| 搜尋 A&B，維持條件 | 新查詢從第 1 頁開始，附加 `&q=A%26B` |
| 題材改回全部 | 移除 genre，保留 q 和 sort |
| 清空所有條件 | `/books?sort=views&page=1` |

最後核對回傳作品是否符合題材、排序是否真的改變。請求帶了參數，伺服器仍可能忽略它。
