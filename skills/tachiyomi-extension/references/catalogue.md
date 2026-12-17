# 人氣排行、最近更新與分頁

先問兩個問題。哪個畫面能讓讀者找到大家在看的作品？哪個畫面能讓讀者追到剛出的章節？同一站可能有好幾個合理入口。挑有差異的作品做對照，說明實際選了哪個入口及它的限制。關鍵字查詢另見[搜尋教學](search.md)。

**對照範例**　從 [HtmlExample.kt](../../../example/zh/htmlexample/src/eu/kanade/tachiyomi/extension/zh/htmlexample/HtmlExample.kt) 的 `popular` 和 `latest` 追到 [HtmlParser.listing](../../../example/zh/htmlexample/src/eu/kanade/tachiyomi/extension/zh/htmlexample/HtmlParser.kt)，看 HTML 如何判斷下一頁。JSON 版本可對照 [Catalogue.toMangasPage](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/api/dto/Catalogue.kt)。

## 1. 先找清單，再追資料

### 熱門藏在哪裡

| 網站呈現 | 下一個值得嘗試的操作 | 如何判斷 |
|---|---|---|
| 首頁有小榜、輪播或「看更多」 | 開完整榜，再切日、週、月、總榜 | 比較作品 ID、名次和統計期間。首頁只露出五本時，找完整榜的翻頁方式 |
| 沒有排行，只有作品庫、分類或進階搜尋 | 回到全部分類，切換人氣、瀏覽、收藏、評分 | 確認實際排序指標。高評分、上升最快、最常收藏代表不同讀者需求 |
| 榜單依語言、地區、讀者群或題材分開 | 固定語言，切一次分區，觀察整張榜有沒有換 | 有全站榜時可作預設。分榜可放進 `Filter.kt`，避免拼湊不同母體的名次 |
| 只有本週 Top 20 或編輯選書 | 確認是否有第二批、完整清單或另一種排序 | 固定榜只回一頁。只有推薦時，可用穩定的公開推薦或作品庫作瀏覽入口，向讀者說明實際依據 |

例如首頁第一張是廣告，後面十張才有名次。拿第 2、5、10 名的作品連結對照資料，找出真正的榜單陣列。若榜單只給 ID，另一個物件才有標題與封面，就按榜單 ID 的順序查表。保留站方名次，避免把單頁按瀏覽數重排成另一種榜。

### 「最新」指的是什麼

- **更新列表、追更、最近連載**。找一部連載多年的作品，對照詳情頁剛發布的章節和時間。再找一部剛入庫的舊書，比較兩者在「最近更新」與「最新上架」的位置。只改封面也會改動的時間欄位，需要更多證據。
- **章節動態、按日更新或連載日曆**。確認章節已發布，排除預告。若畫面按時間列出 `甲 第 12 話 → 甲 第 11 話 → 乙 第 8 話`，先映射成作品，再按穩定作品 URL 保留每部第一次出現的位置，結果是 `甲 → 乙`。翻頁仍按原始動態的下一頁資訊處理。
- **只有日期分區或時段**。比較跨日邊界、站方時區與空白日期。若有「上一天」連結或日期游標，按站方給的方向往舊資料走，避免把某一天沒更新當成整份清單結束。
- **找不到可驗證的更新順序**。新來源只有上架、推薦或未來排程時，設定 `supportsLatest = false`。可把新上架留在篩選器。維護既有來源時先查偏好設定，保留使用者已選的模式。

[NanoSource](../../../core/src/main/kotlin/nanosource/NanoSource.kt) 預設支援最新更新。若真站無法提供，在主類別關閉 `supportsLatest`，用下面的 `latest` 取代第 4 節的實作。保留熱門入口。

```kotlin
override val supportsLatest: Boolean = false

override suspend fun latest(page: Int): MangasPage =
    throw UnsupportedOperationException("此來源不支援最新更新")
```

### 網頁有資料，該去哪裡找請求

開啟瀏覽器 Network，保留跨頁記錄。記下幾部有辨識度的作品連結、ID 和順序。重載一次，接著只改一項排序或按「載入更多」。依看到的行為選路徑。

| 線索 | 追查方式 |
|---|---|
| 點連結或送表單後整頁刷新 | 查看 Document、表單 action、method、送出的欄位與轉址後的頁面。以原始 HTML 核對 selector |
| 畫面換了，網址沒變 | 比較 Fetch/XHR 的路徑、query、POST 本文。共用 GraphQL 入口時比對 operation、variables 和回應內的清單位置 |
| 第一屏沒有 XHR，往下才有 | 檢查首份 HTML 的卡片或內嵌 JSON，再看後續回的是 HTML 片段還是 JSON。分別驗證首批與續批的作品 ID |
| 切排序時完全沒有新請求 | 看初次載入是否一次帶回多個榜單，或前端只對已載入資料排序。只拿到局部資料時無法推定全站排名 |
| 同時跑了多個請求 | 用作品 ID 找到實際清單，排除曝光統計、封面請求及預取的下一頁。用第二次切換確認對應關係 |

**專案裡的不同做法**　下表連到目前的實作，真站仍要重新觀察。

| 來源 | 可參考的差異 |
|---|---|
| [拷貝漫畫](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/CopyManga.kt) | 熱門載入推薦，排行榜另由篩選進入。偏好可區分新上架與最近更新 |
| [嬉皮漫畫](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/HipManga.kt)與 [ApiRepo](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/api/ApiRepo.kt) | 熱門解析 `/popularity` 的 HTML，最新走 `/v1/mangas` 的 `updated` 排序 |
| [包子漫畫](../../../src/zh/baozimanhuaplus/src/eu/kanade/tachiyomi/extension/zh/baozimanhuaplus/BaoziManhuaPlus.kt) | 熱門依 JSON 的 `next` 判斷續頁，最新讀一頁 HTML |
| [漫蛙的 `category`](../../../src/zh/manwayuplus/src/eu/kanade/tachiyomi/extension/zh/manwayuplus/ManwaYuPlus.kt) | 熱門與最新共用 POST，改變 JSON 本文內的排序，文字搜尋另走 GET |
| [Vomic 的 ApiRepo](../../../src/zh/vomicmh/src/eu/kanade/tachiyomi/extension/zh/vomicmh/api/ApiRepo.kt) | 一般熱門用 `hot_value` 排序，指定榜單另帶 `rank_id`，兩者每頁大小不同 |

## 2. 把觀察到的參數組成請求

以下只示範一種情況。虛構站 `example.org` 的熱門和最新共用 GET，回應是扁平 JSON。完整 REST 範例另有語言路徑、API 版本和 code/data 外層，詳見[逐檔實作](implementation.md)。程式片段採用 Mihon API 1.6，省略 imports 和其他入口。

| 網站操作 | 假設觀察到的 GET | 可以推斷什麼 |
|---|---|---|
| 熱門第 1 頁 | `/books?sort=views&page=1` | 先記下作品順序 |
| 熱門第 2 頁 | `/books?sort=views&page=2` | 只改 page，確認作品 ID 有換 |
| 最新更新 | `/books?sort=updated&page=1` | 找一部舊作剛新增章節，確認它會往前排 |
| 最新上架 | `/books?sort=created&page=1` | 比較作品首次上架日期，避免誤用 |

`Constants.kt` 定義 `internal const val SITE = "https://example.org"`。以下放 `api/ApiRepo.kt`。使用 OkHttp 的 `toHttpUrl()` 和 `addQueryParameter` 處理中文、空格及 & 字元。

```kotlin
internal object ApiRepo {
    fun books(
        page: Int,
        sort: String,
        genre: String? = null,
        query: String = "",
    ): String = SITE.toHttpUrl().newBuilder()
        .addPathSegment("books")
        .addQueryParameter("sort", sort)
        .addQueryParameter("page", page.toString())
        .apply {
            if (genre != null) addQueryParameter("genre", genre)
            if (query.isNotBlank()) addQueryParameter("q", query.trim())
        }
        .build()
        .toString()
}
```

## 3. 將回應轉成 Mihon 作品

假設 Response 為以下 JSON。

```json
{"items":[{"id":42,"title":"星空","cover":"https://example.org/42.jpg"}],"page":1,"total_pages":3}
```

在 `api/dto/Catalogue.kt` 寫入資料模型。讓 `items` 保持必填，這樣錯誤回應缺少清單時會暴露問題。若站方用 HTTP 200 回傳錯誤，先檢查業務錯誤欄位。

```kotlin
@Serializable
internal data class Catalogue(
    val items: List<Book>,
    val page: Int,
    @SerialName("total_pages") val totalPages: Int,
) {
    fun toMangasPage(): MangasPage = MangasPage(
        items.map { it.toSManga() }.distinctBy { it.url },
        items.isNotEmpty() && page < totalPages,
    )
}

@Serializable
internal data class Book(val id: Long, val title: String, val cover: String? = null) {
    fun toSManga(): SManga = SManga.create().apply {
        url = "/comic/$id"
        title = this@Book.title
        thumbnail_url = cover
        initialized = false
    }
}
```

列表只拿到封面、名稱和識別值，詳情尚未載入。這筆資料的結果是 `/comic/42`、`星空`、`hasNextPage = true`。

## 4. 接上主類別

把以下程式放進 `Example.kt` 的 `NanoSource` 子類別。`loadBooks` 是此站共用的列表解析函式，回應格式不同時可各自解析。只有一個入口會用到的幾行程式可以直接寫在該函式裡。

```kotlin
override suspend fun popular(page: Int): MangasPage =
    loadBooks(ApiRepo.books(page, sort = "views"))

override suspend fun latest(page: Int): MangasPage =
    loadBooks(ApiRepo.books(page, sort = "updated"))

private suspend fun loadBooks(url: String): MangasPage =
    getJson<Catalogue>(url).toMangasPage()
```

這裡的 JSON 頂層就是 `Catalogue`。若回應包在 `code` 和 `data` 裡，對照 [REST 範例](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/RestExample.kt) 的 `getJson<ApiResponse<Catalogue>>(url).result()`。若站方使用 GraphQL 或將資料放進 Next.js 網頁，參考[其他資料格式](implementation.md#其他資料格式)。

## 5. 網站只有 HTML 時

例如原始 HTML 有 `<a class="book" href="/comic/42"><h3>星空</h3><img data-src="/42.jpg"></a>`。主類別呼叫 `HtmlParser.listing(getHtml(url), baseUrl)`。`getHtml` 會把最終回應 URL 設為 Jsoup 的 base URI，`HtmlParser.kt` 接收 `Document`。先確認是有效列表頁，再用 `a.book[href]` 逐卡取資料。

| 欄位 | 讀取方式 |
|---|---|
| 作品 URL | `card.absUrl("href")` 後驗證主機，透過 `setUrlWithoutDomain` 保留穩定路徑 |
| 名稱 | `card.selectFirst("h3")?.text()`，確認不為空 |
| 封面 | `card.selectFirst("img")?.absUrl("data-src")`，按實際站點判斷是否使用 src 或 amp-img |
| 下一頁 | 查找有效的 `a[rel=next][href]`，確認未停用且不指向目前頁 |

## 6. 翻頁跟著網站的續頁方式走

Mihon 的 `page` 從 1 開始。熱門、最新和搜尋分別觀察，逐一確定「如何取下一批」和「何時停止」。同站三個入口的每頁筆數也可能不同。

| 站方如何續頁 | 書源怎麼做 |
|---|---|
| 頁碼、路徑或 offset | 站方從 0 算才送 `page - 1`。固定每頁 24 筆時 offset 依序為 0、24、48。用原始分頁資訊判斷末頁，別用去重後的作品數推算 |
| HTML 的下一頁、載入更多 | 檢查下一頁連結、按鈕上的資料和實際請求，沿用語言、排序、詞和篩選。連結停用、指向自己或已無後續時停止 |
| `next`、`cursor`、`pageInfo` | 把上批回應給的值交回同一條查詢，別自行遞增。按入口、語言、排序、搜尋詞和有效篩選分開保存，重刷第 1 頁時重設。缺少前頁游標時提示重新整理，避免退回第一頁造成循環 |
| 固定榜或完整單頁 | 一次交回全部作品，`hasNextPage = false`。剛好滿一頁也可能已是末頁 |

例如週榜首頁的 HTML 內嵌了作品 `42、43` 與 `endCursor = "wk-A"`。點「更多」後，網站往同一個 GraphQL 入口送 `period = WEEK` 和 `after = "wk-A"`，回傳 `44、45` 與 `hasNextPage = false`。這時 `page = 2` 應使用 `wk-A`。若切到月榜，先取得月榜自己的第一批資料。不要把頁碼 2 或週榜的游標塞進月榜。

比對第 1、2 頁與末頁的作品 ID。整頁相同時檢查分頁參數是否被忽略、是否重送舊游標或誤拿置頂區。若網站回的下一個游標沒有前進，立即停止重複請求。登入頁、驗證頁、HTTP 200 的錯誤頁和解析失敗要明確報錯。

**真站對照**　同樣叫 `total`，邊界也可能不同。拷貝的 [`/recs`](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/api/dto/RecommendResult.kt) 用 `offset + limit < total`，但 [`/comics`](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/api/dto/ComicsListResult.kt) 在 `offset == total` 還可能回最後一本，所以用 `<=`。兩者碰到空頁都會停止。新站先核對剛好滿頁和下一批的實際結果。

**本機對照**　四個 `example/` 模組每頁兩部，熱門應依次看到 `42、43` 和 `44、45`，最新應為 `44、43` 和 `42、45`。兩種列表第 1 頁都可續翻，第 2 頁都應結束。接著用[同一批作品驗證搜尋](search.md#不連真站也能重做的搜尋)。
