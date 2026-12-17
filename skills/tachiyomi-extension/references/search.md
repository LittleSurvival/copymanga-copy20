# 從搜尋框追到完整結果

Mihon 呼叫 `getSearchManga` 後，NanoSource 把文字搜尋和空詞篩選交給 `search(page, query, filters)`，把完整 HTTP 或 HTTPS 網址交給[網址分流](#搜尋框貼上網址)。`search` 回傳本頁作品和 `hasNextPage`。先弄清楚網站實際把這兩種操作送到哪裡。

**對照範例**　從 [RestExample.search](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/RestExample.kt) 追到 [ApiRepo.books](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/api/ApiRepo.kt)，看 `query` 何時變成 `q`。再看 [DemoInterceptor.catalogue](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/interceptor/DemoInterceptor.kt) 如何比對書名、排序和分頁。

## 先用一部已知作品追一次

從熱門挑一部作品，記下它的標題和詳情連結。以虛構作品「星空」和 `/comic/42` 為例，開啟 Network，保留跨頁記錄，用以下幾個動作拆開容易混在一起的結果。

| 操作 | 觀察什麼 | 可排除的誤判 |
|---|---|---|
| 輸入「星」，停一下，再補成「星空」 | 文字還沒送出就出現作者、標籤或幾筆書名嗎 | 提示詞、熱搜榜和最近搜尋紀錄未必是作品結果 |
| 按 Enter、點搜尋鍵或「查看全部」，再選「漫畫」分頁 | 找到畫面上 `/comic/42` 和另一部作品的 ID、相對順序、結果總數 | 綜合搜尋頁可能只放每種類型的前三筆 |
| 換成另一個已知書名，再清空重查 | 比較請求中變動的欄位，確認回傳的作品也跟著換 | 避免把固定的「猜你喜歡」當成搜尋結果 |
| 用常見字查到多頁，再按下一頁或捲到底 | 保持詞、語言、類型與排序不變，找出改變的頁碼、偏移量或游標 | 首頁有送關鍵字，續頁卻掉回全部作品 |
| 輸入一串確定不存在的詞 | 記下成功回應裡的空陣列、零筆計數或無結果區塊 | 結果為空時，頁面底下仍可能有熱門卡片 |

若網站一邊輸入就直接更新完整清單，沒有送出鍵，等畫面穩定後換詞、翻頁，確認最後一個詞對應的回應。若點精確書名會直接跳詳情，另試部分書名找清單。確定只有單筆結果時可回傳該作品與 `hasNextPage = false`。

## 看關鍵字如何傳遞

下列路徑和欄位都是示意。用兩個不同的詞比對實際請求，保留相同的網站語言、分區和登入狀態。

| 畫面或請求 | 從哪裡找 | 寫進書源時 |
|---|---|---|
| 網址變成 `/search?keyword=星空` | 檢查表單的 action、method、欄位 name，或 Network 的 Query String | `addQueryParameter("keyword", term)`，把原始文字交給 OkHttp 編碼一次 |
| 網址變成 `/find/星空/2` | 比較換詞和翻頁各改哪一段 | 用 `addPathSegment(term)` 組單一片段，再按站方規則加頁碼 |
| 表單送出後轉址 | 保留最初的 POST 和後續的 Document。檢查 Form Data、隱藏欄位和轉址目的地 | 確認續頁使用原詞還是本次查詢產生的識別值。表單使用 `FormBody` |
| 網址不變，結果整塊替換 | 檢查 Fetch/XHR 的 JSON 本文、回傳的 HTML 片段，或 GraphQL 的 operation、variables 與作品節點 | 按觀察到的結構序列化，保留字串、數字和陣列型別。搜尋詞放變數，避免拼接 JSON |
| 完全沒有新請求 | 檢查初次載入的公開作品索引，試搜首頁以外的已知作品 | 只有已取得完整、規模合理的資料時才在本機比對，再排序、分頁。別爬遍全站或只搜當前頁 |

也可以從桌面與手機版的搜尋表單、作品庫內的文字欄、作者連結或「更多搜尋結果」進入。注意區分「站內搜尋」與「在當前分類中搜尋」。如果只有標籤可選，將它做成篩選，對不支援的文字查詢給出明確說明，避免靜默顯示熱門。

## 選擇 `search` 的分流方式

固定一個同時命中不同題材的詞，實際比較「只輸入詞」「只選題材」「詞加題材」和「改排序」。若網址多了題材參數但結果完全沒變，換一個本來應排除部分作品的條件再確認。

- **共用作品庫**。關鍵字和題材、排序可並用時，按[篩選範例](filters.md)從傳入的 `FilterList` 讀值，交給 `ApiRepo.books(page, sort, genre, query)`。空白詞省略 `q`。保留網站的預設相關度排序，除非已確認要送排序值。
- **獨立搜尋端點**。非空詞只送文字端點接受的欄位，空白詞才瀏覽分類。若文字搜尋只支援書名、作者等類型，保留該選項並提示哪些條件會被忽略。不要在單頁搜尋結果上自行套用全站分類。

## 搜尋框貼上網址

先試本機 [HTML](../../../example/zh/htmlexample/src/eu/kanade/tachiyomi/extension/zh/htmlexample/HtmlExample.kt) 或 [REST](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/RestExample.kt) 範例。把 `https://example.invalid/zh/comic/42` 貼到中文書源的搜尋框。NanoSource 先拒絕含帳密的連結，再由 `accepts(url)` 核對協定、主機和連接埠。通過後，[`ApiRepo.mangaPath`](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/api/ApiRepo.kt) 核對語言和作品路徑，交回 `/comic/42`。

```kotlin
override fun mangaPath(url: HttpUrl): String? = api.mangaPath(url)
```

- **單本作品**回傳和列表相同的 `SManga.url`。預設只在第 1 頁呼叫 `details` 並回傳一筆，無法識別的路徑回傳 `null`。用站內 ID 重建詳情請求，勿將貼入的完整網址直接交給帶登入資訊的 client。
- **多網域**可覆寫 `accepts(url)`，用[鏡像清單](implementation.md#鏡像站)核對站方允許的來源。若網址還需要查一次站內 ID，可覆寫 `mangaByUrl(url)`。
- **分類或作者頁**可能有多筆且需要續頁。參考 [HipManga](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/HipManga.kt) 的 `mangasByUrl(url, page, filters)`。核對分類路徑和排序，單本作品交回 `super.mangasByUrl(url, page, filters)`。
- **從瀏覽器開啟**還需[註冊 Android 連結](modules.md#從其他-app-開啟作品)。先驗證在書源內貼上同一網址能查到正確作品。

## 表單搜尋

假設這個示範站用 GET 瀏覽分類，搜尋時送出 `POST /find`。第 1、2 頁的表單解碼後分別是 `keyword=星空&start=0` 和 `keyword=星空&start=20`。伺服器固定每頁 20 筆，回傳和[列表範例](catalogue.md)相同的 `items`、`page`、`total_pages`。以下沿用該例的 `SITE`、`ApiRepo.books`、`Catalogue` 與 `loadBooks`，以及[篩選範例](filters.md)的兩個選單類別。

在 `api/ApiRepo.kt` 引入 `okhttp3.FormBody`，將以下程式放在 `ApiRepo` 內。`FormBody` 會處理表單編碼。

```kotlin
const val SEARCH_URL = "$SITE/find"

fun searchBody(page: Int, term: String): FormBody = FormBody.Builder()
    .add("keyword", term)
    .add("start", ((page - 1) * 20).toString())
    .build()
```

在 `Example.kt` 引入 `nanosource.utils.parseAs`，用以下兩個函式取代共用 GET 的版本。`execute` 會隨協程取消請求並關閉回應。

```kotlin
override fun filters(): FilterList = FilterList(
    Filter.Header("輸入關鍵字時不套用題材與排序"),
    GenreFilter(),
    SortFilter(),
)

override suspend fun search(
    page: Int,
    query: String,
    filters: FilterList,
): MangasPage {
    val term = query.trim()
    if (term.isNotEmpty()) {
        val request = post(ApiRepo.SEARCH_URL, ApiRepo.searchBody(page, term))
        return execute(request) { it.parseAs<Catalogue>().toMangasPage() }
    }
    val genre = filters.filterIsInstance<GenreFilter>().firstOrNull()?.value
    val sort = filters.filterIsInstance<SortFilter>().firstOrNull()?.value ?: "views"
    return loadBooks(ApiRepo.books(page, sort, genre))
}
```

若搜尋回傳 HTML，將最終回應網址和 HTML 交給 `HtmlParser.kt`，只選作品結果區內的卡片。若 JSON 的搜尋結構和作品庫不同，在 `api/dto/Search.kt` 按實際欄位建模。兩條路都要把同一部作品映射成相同的 `SManga.url`，例如 `/comic/42`。保留搜尋排序，用穩定 URL 去重，別用標題合併同名作品。

成功且確定沒命中時回傳 `MangasPage(emptyList(), false)`。登入、限流、驗證頁、錯誤代碼或缺少必要容器要明確報錯。若命中筆數大於零，卻解析不到任何作品，檢查選擇器和回應結構。

## 用本專案的不同做法對照

以下是現有程式選擇的分流方式，依實際網站決定是否適用。

| 來源 | 可追的函式與行為 |
|---|---|
| [包子漫畫](../../../src/zh/baozimanhuaplus/src/eu/kanade/tachiyomi/extension/zh/baozimanhuaplus/BaoziManhuaPlus.kt) | `search` 將回應交給 `searchMangaParse`，分開處理文字搜尋的 HTML 和分類的 JSON |
| [拷貝漫畫](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/CopyManga.kt) | `search` 有詞時送 `q` 和 `q_type`，空詞才判斷書櫃、排行榜或分類 |
| [嬉皮漫畫](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/HipManga.kt) | `mangasByUrl` 分流本站作品和分類網址，`search` 處理文字與選單 |
| [漫蛙](../../../src/zh/manwayuplus/src/eu/kanade/tachiyomi/extension/zh/manwayuplus/ManwaYuPlus.kt) | `search` 用 GET 搜尋文字，分類另送 POST 本文 |
| [Vomic](../../../src/zh/vomicmh/src/eu/kanade/tachiyomi/extension/zh/vomicmh/VomicMHPlus.kt) | `search` 只在文字分支轉換搜尋詞。是否需要繁簡轉換，先用已知作品的原文和異體字比較 |

## 不連真站也能重做的搜尋

根目錄四個 `example/` 模組都用 `DemoInterceptor` 在本機回應，採用共用 GET 的做法。從中文實例開始，每次更換條件都回到第 1 頁。

| 操作 | 預期作品 ID，依回傳順序 |
|---|---|
| 搜尋「星空」，全部題材、熱門排序 | 42、44 |
| 保留「星空」，改為最新更新 | 44、42 |
| 再選戀愛 | 44 |
| 清空文字，保留戀愛與最新更新 | 44、43 |
| 搜尋「不存在的書名」 | 空清單，沒有下一頁 |
| 多語範例切到英文實例，重設條件，搜尋 `Starry` | 42、44 |
| 英文實例改搜 `a`，維持熱門排序 | 第 1 頁為 42、43，第 2 頁只剩 44，且沒有下一頁 |

在 `DemoInterceptor.catalogue` 查看 `url.queryParameter("q")`。翻到第 2 頁時應仍是 `a`。再搜 `A&B +?#`，即使沒有命中，解碼後也應是完整的一個搜尋詞。若真站用游標，檢查新查詢沒有沿用舊游標，見[分頁教學](catalogue.md#6-翻頁跟著網站的續頁方式走)。
