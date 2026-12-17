# 從選項到網站請求

沿用[列表教學](catalogue.md)的虛構網站、`ApiRepo.books` 與 `loadBooks`。NanoSource 在 Mihon 開啟選單時呼叫 `filters()`，使用者按下套用後，`search(page, query, filters)` 會收到選好的狀態。讀傳進來的 `filters`，重建一份選單會丟掉使用者的選擇。要找真正的關鍵字請求，先看[搜尋框與完整結果](search.md)。

**對照範例**　在多語 REST 的 [Filter.kt](../../../example/all/restexample/src/eu/kanade/tachiyomi/extension/all/restexample/Filter.kt) 找到「戀愛」和「Romance」共用的代碼 `42`，再看 [RestExample.kt](../../../example/all/restexample/src/eu/kanade/tachiyomi/extension/all/restexample/RestExample.kt) 的 `filters` 和 `search` 怎麼建立選單、送出選到的值。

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

範例站支援關鍵字與題材、排序一起查。依型別取出選項，加入說明文字或調整順序都不影響取值。引入 [`nanosource.utils.firstInstanceOrNull`](../../../core/src/main/kotlin/nanosource/utils/Collections.kt) 讀取可能缺少的選項。只在選單一定有該類型時用 `firstInstance`。

```kotlin
override fun filters(): FilterList = FilterList(
    GenreFilter(),
    SortFilter(),
)

override suspend fun search(
    page: Int,
    query: String,
    filters: FilterList,
): MangasPage {
    val genre = filters.firstInstanceOrNull<GenreFilter>()?.value
    val sort = filters.firstInstanceOrNull<SortFilter>()?.value ?: "views"
    return loadBooks(ApiRepo.books(page, sort, genre, query))
}
```

網站文字搜尋若有獨立端點，參考[關鍵字與分類分流的完整寫法](search.md#表單搜尋)。排行、作者或書櫃等選項若互斥，將優先順序寫在選單提示裡，並讓程式與提示一致。

## 同時載入多組遠端選項

假設題材和作者各有一個 GET 端點，題材回傳 `[{"code":"42","label":"戀愛"}]`，作者回傳 `[{"code":"9","label":"Lin"}]`。以下是替換上面固定題材的寫法。兩個請求獨立，作者載入失敗時仍能用題材搜尋。

在 `api/dto/Choice.kt` 宣告 `@Serializable internal data class Choice(val code: String, val label: String)`。`Filter.kt` 保留原本的 `SortFilter`，並為每張選單保存當時的選項清單。

```kotlin
internal class ChoiceFilter(
    title: String,
    val parameter: String,
    private val choices: List<Choice>,
) : Filter.Select<String>(title, (listOf("全部") + choices.map { it.label }).toTypedArray()) {
    val code: String? get() = choices.getOrNull(state - 1)?.code
}

internal fun FilterList.choice(parameter: String): String? =
    filterIsInstance<ChoiceFilter>().firstOrNull { it.parameter == parameter }?.code
```

在 `api/ApiRepo.kt` 的 `ApiRepo` 內加入 `fun genres(): String = "$SITE/genres"` 和 `fun authors(): String = "$SITE/authors"`。在[列表範例的 `books`](catalogue.md#2-把觀察到的參數組成請求) 最後加參數 `author: String? = null`，在 `apply` 裡加 `if (author != null) addQueryParameter("author", author)`。主類別即可各呼叫一次 `filterData`。

```kotlin
override fun filters(): FilterList {
    val genres = filterData<List<Choice>>(ApiRepo.genres())
    val authors = filterData<List<Choice>>(ApiRepo.authors())
    return FilterList(
        ChoiceFilter("題材", "genre", genres.orEmpty()),
        ChoiceFilter("作者", "author", authors.orEmpty()),
        SortFilter(),
    )
}

override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage {
    val sort = filters.firstInstanceOrNull<SortFilter>()?.value ?: "views"
    val genre = filters.choice("genre")
    val author = filters.choice("author")
    return loadBooks(ApiRepo.books(page, sort, genre, query, author))
}
```

- 熱門和最新第 1 頁會預先呼叫 `filters()`。`filterData` 立即回傳快照，尚未載入時為 `null`，背景更新完成後重新開啟選單。全域搜尋沒帶篩選時，NanoSource 只讀快照，避免替所有來源發起額外請求。
- [FilterCache](../../../core/src/main/kotlin/nanosource/FilterCache.kt) 每個書源實例最多保留 32 組，依方法、網址、標頭、解析型別與 `key` 區分。載入中重開選單不重複請求。成功後 6 小時才需更新，失敗保留舊選項，至少等 30 秒並遵守 `Retry-After` 才能重試。切換 `baseUrl` 會清掉舊快照。
- 自訂格式可看 [Vomic 的 `filters()`](../../../src/zh/vomicmh/src/eu/kanade/tachiyomi/extension/zh/vomicmh/VomicMHPlus.kt) 呼叫 `filterData(GET(ApiRepo.THEME_URL), parse = ::parseThemes)`。在 [Filter.kt](../../../src/zh/vomicmh/src/eu/kanade/tachiyomi/extension/zh/vomicmh/Filter.kt) 處理無效資料時回傳 `null` 才會保留舊快照，空陣列會當成成功。
- 非 GET 請求必須指定非空白的 `key`。同一 POST 網址若依本文載入不同語言的作者，可用 `filterData(request, key = "authors/$lang", parse = ::parseAuthors)`。同一請求有不同解析方式時也用 `key` 區分，別放憑證。

## 在 Mihon 重做一次

| 操作 | 預期請求或結果 |
|---|---|
| 留空關鍵字，選奇幻和最新更新 | `/books?sort=updated&page=1&genre=17` |
| 往下翻頁 | 只把 page 改為 2 |
| 搜尋 A&B，維持條件 | 新查詢從第 1 頁開始，附加 `&q=A%26B` |
| 題材改回全部 | 移除 genre，保留 q 和 sort |
| 清空所有條件 | `/books?sort=views&page=1` |

最後核對回傳作品是否符合題材、排序是否真的改變。請求帶了參數，伺服器仍可能忽略它。
