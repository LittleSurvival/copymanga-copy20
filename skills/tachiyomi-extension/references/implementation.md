# 從入口寫到最後一頁

以下按實作順序寫。案例路徑以 `example/` 為起點，`src/` 以下省略 package 前綴。一般來源把程式放回[規定的檔案樹](file-tree.md)。建立模組和來源身分先讀[模組與多語](modules.md)。

## 1. Constants.kt、api/ApiRepo.kt

`Constants.kt` 放固定的公開站點、偏好鍵與列舉選項。示範值為 `internal const val SITE = "https://example.invalid"`。正式站有網頁和 API 兩個主機就分別宣告。使用者能更換的主機由偏好讀取，不把 session、cookie 或動態資料寫進常數。

`api/ApiRepo.kt` 接收語言。範例把語言放在路徑，`ApiRepo("en").baseUrl` 得到 `https://example.invalid/en`。若真站用 `language=en` 或 Accept-Language，只採用已驗證的方式。列表用 `HttpUrl.Builder` 加入查詢參數，逐個路徑片段用 `addPathSegment`，避免直接串接使用者輸入。範例的 `website(path)` 只接受作品與章節兩種站內路徑，避免從書庫或遠端資料任意切換主機。

HTML 範例直接讀網頁。REST 的 dataUrl 會多一段 `/api/v1`，例如 `/en/api/v1/comic/42`。兩者都用 `reader(path, quality)` 在閱讀請求加入畫質參數，回應圖片 URL 也保留 quality，避免兩種畫質誤用同一快取。

例：儲存 `/comic/42`，開啟英文來源時才組成 `https://example.invalid/en/comic/42`。詳情頁和閱讀頁都能重建。若真站的網頁 URL 與 API 路徑不同，分別寫 `website` 和 `detail`，前者供 Mihon 分享，後者用於資料請求。

## 2. HtmlExample.kt、RestExample.kt 與 Filter.kt

在主類別 `import nanosource.NanoSource`，繼承 `NanoSource()`，提供 `id`、`name`、`lang`、`baseUrl`。單語能無參數建立，多語將身分改成建構參數交給 Factory。要提供書源專屬選項時，依[設定頁教學](#preferenceskt)覆寫 `PreferenceScreen.sourcePreferences()`。

- `popular(page)`、`latest(page)` 先查[榜單、最近更新與分頁](catalogue.md)。四個範例都把排序傳給 `api.books`，同站的熱門和最新也可以分別走 HTML 和 JSON。
- `search(page, query, filters)` 先看[文字搜尋和分類是否共用端點](search.md)。`filters()` 每次建立新選單，`Filter.kt` 將標籤和網站代碼配對，例如戀愛與 Romance 都送 `42`。遠端題材和作者按[篩選教學](filters.md)分開載入。
- `loadBooks(url)` 是範例作者寫的私有函式，負責把該站列表轉成 `MangasPage`。HTML 呼叫 `HtmlParser.listing(getHtml(url), baseUrl)`，REST 呼叫 `getJson<ApiResponse<Catalogue>>(url).result().toMangasPage()`。

### 詳情和章節

NanoSource 依 `fetchDetails` 和 `fetchChapters` 呼叫需要的函式，保留其餘資料。兩項皆未要求時直接回傳原資料。同一 `manga.url` 尚在更新時，重複更新會被拒絕。

`details` 和 `chapters` 可並行，請將輸入視為唯讀。貼網址進入 `details` 時只有 `manga.url` 可依賴。用相同 URL 建立完整的新 `SManga`，NanoSource 會標記 `initialized = true`。

**同一份 HTML**。參考 [HtmlExample](../../../example/zh/htmlexample/src/eu/kanade/tachiyomi/extension/zh/htmlexample/HtmlExample.kt)，兩個解析器只讀同一份 `Document`，避免在其中移除節點或改動屬性。

```kotlin
override suspend fun details(manga: SManga): SManga =
    HtmlParser.details(sharedHtml(getMangaUrl(manga)), baseUrl)

override suspend fun chapters(manga: SManga): List<SChapter> =
    HtmlParser.chapters(sharedHtml(getMangaUrl(manga)), baseUrl)
```

**同一份 JSON**。參考 [RestExample](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/RestExample.kt)。包裝成私有函式，避免兩邊寫出不同的請求或解碼方式。

```kotlin
private suspend fun comic(manga: SManga): ComicDetail =
    sharedJson<ApiResponse<ComicDetail>>(api.details(manga.url)).result()

override suspend fun details(manga: SManga): SManga = comic(manga).toSManga()

override suspend fun chapters(manga: SManga): List<SChapter> = comic(manga).toChapters()
```

**不同端點**。參考[漫蛙](../../../src/zh/manwayuplus/src/eu/kanade/tachiyomi/extension/zh/manwayuplus/ManwaYuPlus.kt)，在 `details` 和 `chapters` 各自發出必要請求。若章節先要作品頁中的 ID，參考[嬉皮](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/HipManga.kt)，用 `sharedHtml` 讀出 ID 後再逐頁取章節。

`sharedHtml`、`sharedJson` 和 [`shared(request) { response -> ... }`](../../../core/src/main/kotlin/nanosource/UpdateCache.kt) 只在**同一次作品更新**內合併相同請求。方法、網址、標頭、解析型別和 `key` 必須相同，兩邊使用同一個解析器。非 GET 請求另給能識別本文的 `key`。下一次更新不沿用這次的結果。自訂回應格式可看 [Vomic 的 `comicInfo`](../../../src/zh/vomicmh/src/eu/kanade/tachiyomi/extension/zh/vomicmh/VomicMHPlus.kt)，整份回應只解析一次。

### 網址和圖片

`getMangaUrl`、`getChapterUrl` 應還原讀者可以開啟的網站連結。預設將相對路徑搭配 `baseUrl`，並以 `accepts` 核對網域。Mihon 儲存 `/comic/42`，英文範例要組成 `https://example.invalid/en/comic/42`，因此兩個範例都用 `api.website` 保留語言前綴。逆向對照[貼上網址](search.md#搜尋框貼上網址)的 `mangaPath`。

`pages(chapter)` 回傳閱讀順序的 `List<Page>`。直接取圖時設定 `imageUrl`，需要二次解析才覆寫 `getImageUrl`。若站方只要求一般圖片標頭，主類別可用 `override val imageFetch = Fetch.IMAGE`。圖片需專用 Referer 或請求標記時，參考嬉皮和[包子](../../../src/zh/baozimanhuaplus/src/eu/kanade/tachiyomi/extension/zh/baozimanhuaplus/BaoziManhuaPlus.kt) 的 `imageRequest`。

## 3. HTML 的 HtmlParser.kt

把 selector 放在解析器。傳入主類別已下載的 Document 或 HTML 及 base URI。[`response.asJsoup()`](../../../core/src/main/kotlin/nanosource/utils/Jsoup.kt) 用轉址後的 URL 解析相對連結，書源仍需核對主機。選填欄位可用 `textOrNull()` 或 `attrOrNull("data-src")` 將空白視為缺值。

| 函式 | 範例輸入與處理 | 輸出 |
|---|---|---|
| listing | 定位 `main#books`，逐張 `a.book[href]` 呼叫 card，查 `a[rel=next][href]` | 去重後的 MangasPage |
| card | `absUrl("href")` 驗證後去除語言基底，取 h3 與 img 的 data-src | 尚未載入詳情的 SManga |
| details | 限定 article，讀 author、artist、genre、summary 與 data-status | 補齊資料才標記 initialized |
| chapters | `#chapters a[href]` 取穩定路徑、標題、data-number 和 data-time | 章節依序號降冪，非法日期回 0 |
| pages | `#reader img[data-src]` 依 DOM 順序取絕對網址 | 有效 URL 去重後從 0 編號 |

先確認列表容器存在，容器存在但沒有卡片才可能是空搜尋。詳情頁少了章節容器時應報結構異常。若有多組翻譯，唯一鍵要包含分組，不能用章名去重。範例只接受固定站內 PNG，真站要換成已確認的 CDN 及格式，含查詢字串時驗證解析後的 URL。

## 4. REST 的 api/dto

按回應功能建立檔案。先列真實 JSON 的必填和選填欄位，再寫 `@Serializable`。用 [`parseAs<T>()`](../../../core/src/main/kotlin/nanosource/utils/Json.kt) 解析 `Response` 或 JSON 字串，`toJsonString()` 可將請求物件轉為 JSON。`@SerialName("total_pages")` 對應 totalPages。對缺少必要 ID 的資料報錯，不能給假 ID 讓解析通過。

- `Catalogue.kt` 寫 Book 和 Catalogue。`Book.toSManga()` 只從 id、title、cover 建立卡片。`Catalogue.toMangasPage()` 用 page、totalPages 判定末頁。完整片段見[列表教學](catalogue.md)。
- `ComicDetail.kt` 包含 book、作者、繪者、類型、簡介、狀態和 Chapter 清單。`book.toSManga().apply { author = this@ComicDetail.author }` 用明確 receiver 防止自己賦值給自己。將已確認的 finished、ongoing 映射到 Mihon，其他值回 UNKNOWN。章節用作品 ID 和章節 ID 組成 `/comic/42/chapter/2`，秒級時間戳乘 1000，毫秒不可再乘。文字日期可參考[拷貝的 `parseDate`](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/api/dto/ChapterListResult.kt)，用 [`SimpleDateFormat.tryParse`](../../../core/src/main/kotlin/nanosource/utils/Date.kt) 取得毫秒值，解析失敗回 0。
- `ChapterContent.kt` 將 images 定義為 `List<ChapterImage>`，每筆含 position 和 url。範例伺服器故意回傳 3、2、1。先依 position 排序，過濾無效與重複位址，再 `mapIndexed { index, url -> Page(index, imageUrl = url) }`。圖片全失效要報錯。
- `api/ApiResponse.kt` 只在多個端點共用外層時建立。例如站方約定 code 0 為成功，寫下列泛型，讓錯誤出現在拆封時。兩個 REST 範例都使用這種回應，HTML 範例則省略。

```kotlin
@Serializable
internal data class ApiResponse<T>(val code: Int, val data: T? = null) {
    fun result(): T {
        check(code == 0) { "站點回報錯誤，代碼 $code" }
        return requireNotNull(data) { "站點沒有回傳資料" }
    }
}
```

[REST 範例](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/api/ApiResponse.kt)也把 `result()` 放在回應物件。處理 HTTP 200 的業務錯誤時，依實際站點代碼提示讀者登入或稍後重試。

### 其他資料格式

- **GraphQL** 先確認 query、operationName 與 variables。`graphQL<SearchData>(apiUrl, query, variables, operationName)` 會送出 JSON POST，`variables` 用 `buildJsonObject` 建立。`SearchData` 對應回應內的 `data` 物件。若 `errors` 非空，即使有部分資料也會失敗。要讓詳情與章節共用同一筆 POST，可用 [`graphQLBody` 和 `parseGraphQLAs`](../../../core/src/main/kotlin/nanosource/utils/GraphQL.kt) 搭配 `shared`。
- **Next.js** 先檢查 HTML 的 `__NEXT_DATA__` 或 `self.__next_f.push`。在 `HtmlParser.kt` 引入 [`nanosource.utils.extractNextJs`](../../../core/src/main/kotlin/nanosource/utils/NextJs.kt)，用 `document.extractNextJs<ChapterContent> { "images" in it }` 尋找第一個可解碼的物件。目標為非空清單時，條件套用在第一筆物件。遇到 `null` 時先核對原始網頁，別把缺資料當成空章節。
- **HTML 簡介**可用 [`Element.toMarkdown()`](../../../core/src/main/kotlin/nanosource/utils/Markdown.kt) 保留段落、清單與粗體。拼入自訂 Markdown 的純文字用 `escapeMarkdown()` 跳脫，僅需純文字時直接用 `text()`。
- **必須執行 JavaScript 的頁面**可用 [`runWebView`](../../../core/src/main/kotlin/nanosource/utils/WebView.kt)。它在主執行緒執行，預設 15 秒逾時，結束或取消時釋放 WebView。只載入可信任站點，由書源等待頁面就緒並讀取指定值，參考[拷貝的 TokenProvider](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/special/TokenProvider.kt)。
- **站方協定需要摘要、簽章或解碼**時，可按實際格式使用 [`ByteArray.sha256`、`hmacSha256`、`aesCbcDecrypt`](../../../core/src/main/kotlin/nanosource/utils/Crypto.kt)。[漫蛙的圖片攔截器](../../../src/zh/manwayuplus/src/eu/kanade/tachiyomi/extension/zh/manwayuplus/interceptor/ImageCDNInterceptor.kt)示範將站點格式留在來源內。只處理有權讀取的資料，不繞過登入、付費或 DRM，不記錄密鑰。

## 5. interceptor/DemoInterceptor.kt 與正式攔截器

示範攔截器完全在本機回應。先建立帶中英文標題、題材、熱度和更新時間的資料，按請求語言與篩選條件排序、每兩筆分頁。catalogue 回列表，details 回作品與章節，reader 回圖片清單，render 用 Canvas 畫出帶頁碼的 PNG。以 `Response.Builder` 設 request、protocol、code、message、Content-Type 和 body。這讓網站行為和來源解析能分開閱讀。

### 網路設定

真站移除 `DemoInterceptor` 和它的註冊。NanoSource 預設從 `network.client.newBuilder()` 建立延遲初始化的 client，整次呼叫的逾時為 30 秒。以下示範主類別如何改讀取逾時，並將 API 和圖片分開限流。數值需按站方限制調整。

```kotlin
override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this
    .readTimeout(20, TimeUnit.SECONDS)
    .rateLimit(5) { it.host == "api.example.org" }
    .rateLimit(15) { it.host == "img.example.org" }

override fun Headers.Builder.configureHeaders(): Headers.Builder =
    set("Referer", "$baseUrl/")
```

- 在主類別引入 [`nanosource.network.rateLimit`](../../../core/src/main/kotlin/nanosource/network/RateLimit.kt)。上例分兩條規則，各自每秒均勻放行 5、15 次。[拷貝](../../../src/zh/copymanga/src/eu/kanade/tachiyomi/extension/zh/copymanga/CopyManga.kt)的 `.rateLimit(10) { it.host in ApiDomainOption.ENTRY_KEYS }` 讓一組 API 主機共用每秒 10 次。依賴偏好的攔截器應等偏好初始化後建立。要完全接管 client 才覆寫 `override val client: OkHttpClient by lazy { ... }`，此時需自行套用逾時和攔截器。需要 WebView 共用登入狀態時保留宿主 cookie jar。
- [嬉皮](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/HipManga.kt)用 `configureHeaders` 設定 User-Agent 和 Referer。`get(url)`、`post(url, body)`、`put(url, body)`、`head(url)` 會帶入這些標頭，交給 `execute(request) { ... }` 發送。區塊結束會關閉回應。用 Mihon 的大寫 `GET` 或 `POST` 時，需自行傳入適用的 `headers`。
- 純 GET 可直接用 `getHtml` 或 `getJson<T>`。JSON 預設沿用宿主設定，整個書源有其他解碼需求時才覆寫 `json`。
- 只想為一次請求加上來源頁資訊，可用 [`get(url).fromPage(baseUrl, Fetch.XHR)`](../../../core/src/main/kotlin/nanosource/network/Http.kt)。`fromPage` 只補缺少的標頭，依資源選 `DOCUMENT`、`XHR`、`IMAGE` 或 `MEDIA`。跨來源會省略 Referer 的路徑和查詢，HTTPS 降到 HTTP 時不補 Referer 或 Origin。
- 額外 Cookie 可用 [`addCookie`](../../../core/src/main/kotlin/nanosource/network/Cookie.kt)，只在請求符合有效範圍且沒有同名值時加入。要從 Cookie 字串取單一值，用 `cookieValue(name)`。
- **HTTP 快取**隨請求設定。例如引入 [`nanosource.network.allowStale`](../../../core/src/main/kotlin/nanosource/network/Cache.kt)，使用 `get(url).newBuilder().cacheControl(allowStale(60)).build()`，表示可接受已過期最多 60 秒的回應。是否有快取仍取決於伺服器與 client。Vomic 的 `comicInfo` 用 `allowStale(10)`，拷貝的 `latest` 用 `allowStale(300)`。這和[單次更新共用](#詳情和章節)、[遠端選單快照](filters.md#同時載入多組遠端選項)的生命週期不同。

### 自訂攔截器

只有站點需要時才建立 `interceptor/<Concern>Interceptor.kt`。以下只為特定圖片主機加 Referer。

```kotlin
internal class CoverInterceptor(private val host: String, private val referer: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != host) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("Referer", referer).build())
    }
}
```

在 `configureClient()` 內呼叫 `addInterceptor(CoverInterceptor(coverHost, baseUrl))`。若讀取錯誤 body，關閉回應或重建 body。遇到 429 尊重 Retry-After，不做無限重試。

## 6. 有真實需求才加入的檔案

### Preferences.kt

繼承 `NanoSource()` 後，打開來源設定就會看到「本插件資訊」。沒有其他選項時，省略 `Preferences.kt` 和 `sourcePreferences()`。新書源不用宣告 `ConfigurableSource`、複製社群連結或自行建立資訊列。

[`NanoSource.setupPreferenceScreen`](../../../core/src/main/kotlin/nanosource/NanoSource.kt) 是 `final`。它先加上[共用資訊列](../../../core/src/main/kotlin/nanosource/utils/Preferences.kt)，再呼叫 `screen.sourcePreferences()`。書源只覆寫後者。這是 Kotlin 成員擴充函式，裡面的 `this` 是 `PreferenceScreen`，可以直接使用 `context` 和 `addPreference(...)`，不用呼叫 `super`。

以圖片品質為例，在 Constants.kt 宣告 `internal const val QUALITY = "quality"`。在 Preferences.kt 提供合法值、預設值、讀取器與畫面。先確認站方真的支援這兩個值。

```kotlin
private val qualities = arrayOf("normal", "high")

internal val SharedPreferences.quality: String
    get() = getString(QUALITY, null)?.takeIf { it in qualities } ?: qualities.first()

internal fun PreferenceScreen.addQuality() {
    addPreference(
        ListPreference(context).apply {
            key = QUALITY
            title = "圖片品質"
            entries = arrayOf("標準", "高畫質")
            entryValues = qualities
            setDefaultValue(qualities.first())
            summary = "%s（重新載入章節後生效）"
            setOnPreferenceChangeListener { _, value -> value is String && value in qualities }
        },
    )
}
```

在主類別匯入 `androidx.preference.PreferenceScreen` 和 `nanosource.utils.getPreferences`，把下面兩段放在類別裡。若 client 會讀取設定，先初始化 `preferences`。

```kotlin
private val preferences = getPreferences()

override fun PreferenceScreen.sourcePreferences() = addQuality()
```

載入章節時把 `preferences.quality` 傳給 API 組 URL。需要延後讀取時可用 [`private val preferences by getPreferencesLazy()`](../../../core/src/main/kotlin/nanosource/utils/Preferences.kt)。多個選項放在同一個函式中，參考[嬉皮漫畫](../../../src/zh/hipmh/src/eu/kanade/tachiyomi/extension/zh/hipmh/HipManga.kt)。多語來源可像 [RestExample](../../../example/all/restexample/src/eu/kanade/tachiyomi/extension/all/restexample/RestExample.kt) 一樣呼叫 `addReaderSettings(lang)`，依當前實例的語言顯示選項。

**遷移舊書源**時移除手寫的資訊列、對應的 key 與重複文案。資訊列的 key 由 core 用 `private const val EXTENSION_INFO_KEY` 統一定義。這一列只供閱讀和複製，舊值無需遷移。將其餘設定按原順序接到 `sourcePreferences()`，保留登入、線路和畫質等既有偏好 key 與儲存格式。

### 鏡像站

若網站有多個固定入口，用 [`nanosource.source.Mirrors`](../../../core/src/main/kotlin/nanosource/source/Mirrors.kt) 核對使用者選擇和貼入的網址。參考[包子的 Preferences.kt](../../../src/zh/baozimanhuaplus/src/eu/kanade/tachiyomi/extension/zh/baozimanhuaplus/Preferences.kt) 與[漫蛙的 Preferences.kt](../../../src/zh/manwayuplus/src/eu/kanade/tachiyomi/extension/zh/manwayuplus/Preferences.kt)。

- `val siteMirrors = Mirrors(sites, default)` 接受純主機名或 HTTPS 來源網址。`default` 要出現在清單中。用 `siteMirrors.current(saved)` 取得目前選擇或預設的 HTTPS 網址，保留舊版的偏好 key 和儲存格式。
- `Preferences.kt` 用 `siteMirrors.preference(context, key, title, labels)` 建立網站選單。顯示標籤和站點一一對應，省略 `labels` 時顯示站點原值。
- 主類別用 `override fun accepts(url: HttpUrl): Boolean = siteMirrors.accepts(url)` 比對 HTTPS 主機及連接埠，排除含帳密的網址。`mangaPath` 仍要驗證站內路徑。

### language/Translate.kt

四個範例在此提供 `String.localized(zh, en)`，Filter.kt 和 Preferences.kt 以語言選擇標籤。若需要繁簡轉換，將顯示轉換寫成純函式，例如 `fun String.translate(traditional: Boolean) = if (traditional) ChineseUtils.toTraditional(this) else ChineseUtils.toSimplified(this)`。使用前在模組 dependencies 加入 `implementation(project(':lib:chineseutils'))`。在主類別對標題或描述套用，保留 slug、URL、ID 與篩選代碼原值。多語內容切換由 Factory 和請求語言處理。

### special/TokenProvider.kt、special/RuntimePlatform.kt

若站點使用登入，TokenProvider 建構時接收該來源的偏好與授權客戶端。讀 token 時先檢查期限，過期時用 Mutex 保護更新，在鎖內重查有效期。用不含同一授權攔截器的 client 更新，防止遞迴。帳號失效清除過期狀態並提示重新登入。不要把私密值放入常數、例外或記錄。

若不同官方客戶端的協定真的不同，在 RuntimePlatform.kt 用 enum 表達站方接受的代碼，例如 `internal enum class RuntimePlatform(val code: String) { WEB("web"), ANDROID("android") }`。由選定平台傳給對應請求，不在各 DTO 猜測。範例只模擬公開內容，沒有登入或平台切換。
