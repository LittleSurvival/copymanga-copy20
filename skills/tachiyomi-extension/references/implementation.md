# 從入口寫到最後一頁

以下按實作順序寫。案例路徑以 `example/` 為起點，`src/` 以下省略 package 前綴。一般來源把程式放回[規定的檔案樹](file-tree.md)。建立模組和來源身分先讀[模組與多語](modules.md)。

## 1. Constants.kt、api/ApiRepo.kt

`Constants.kt` 放固定的公開站點、偏好鍵與列舉選項。示範值為 `internal const val SITE = "https://example.invalid"`。正式站有網頁和 API 兩個主機就分別宣告。使用者能更換的主機由偏好讀取，不把 session、cookie 或動態資料寫進常數。

`api/ApiRepo.kt` 接收語言。範例把語言放在路徑，`ApiRepo("en").baseUrl` 得到 `https://example.invalid/en`。若真站用 `language=en` 或 Accept-Language，只採用已驗證的方式。列表用 `HttpUrl.Builder` 加入查詢參數，逐個路徑片段用 `addPathSegment`，避免直接串接使用者輸入。範例的 `website(path)` 只接受作品與章節兩種站內路徑，避免從書庫或遠端資料任意切換主機。

HTML 範例直接讀網頁。REST 的 dataUrl 會多一段 `/api/v1`，例如 `/en/api/v1/comic/42`。兩者都用 `reader(path, quality)` 在閱讀請求加入畫質參數，回應圖片 URL 也保留 quality，避免兩種畫質誤用同一快取。

例：儲存 `/comic/42`，開啟英文來源時才組成 `https://example.invalid/en/comic/42`。詳情頁和閱讀頁都能重建。若真站的網頁 URL 與 API 路徑不同，分別寫 `website` 和 `detail`，前者供 Mihon 分享，後者用於資料請求。

## 2. HtmlExample.kt、RestExample.kt 與 Filter.kt

在入口繼承 `HttpSource()`，提供 id、name、lang、baseUrl、supportsLatest。單語要能無參數建立，多語將身分改成建構參數交給 Factory。由 `network.client.newBuilder()` 設 timeout，再依需求安裝攔截器。所有依賴偏好的物件排在偏好初始化之後。

- 四個本機範例的 `getPopularManga` 和 `getLatestUpdates` 分別傳入 `views`、`updated`。真站可能分別從 HTML 榜單和 JSON 章節動態取得資料，見[熱門和最新](catalogue.md)。
- `getSearchManga` 的文字搜尋先確認完整結果、查詢欄位和用詞。判斷是否與分類共用端點後，再決定要共用 `loadBooks` 或另建搜尋請求，見[搜尋教學](search.md)。
- `Filter.kt` 把 zh、en 標籤和 code 綁在一個 Option。`getFilterList()` 每次建立新的 GenreFilter(lang) 和 SortFilter(lang)。`getSearchManga` 讀傳入的實例，將值交給 ApiRepo。例：戀愛和 Romance 都送 `42`。詳見[篩選器](filters.md)。
- 將共同請求收在 `loadBooks`。`client.newCall(GET(url, headers)).awaitSuccess().use { ... }` 內只消耗一次 body。HTML 交給 HtmlParser，REST 交給 parseResult，由內部呼叫 parseAs。不要攔截取消例外後回傳空頁。
- `getMangaUpdate` 的兩個旗標都為 false 時直接還原資料。共用詳情與章節回應時只抓一次，各自決定是否更新。若真站分兩個端點，只呼叫被要求的端點。

```kotlin
if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
return client.newCall(GET(api.details(manga.url), headers)).awaitSuccess().use { response ->
    val detail = response.parseResult<ComicDetail>()
    SMangaUpdate(
        if (fetchDetails) detail.toSManga() else manga,
        if (fetchChapters) detail.toChapters() else chapters,
    )
}
```

`getMangaUrl` 和 `getChapterUrl` 分別將儲存的作品與章節路徑交給 `api.website`。`getPageList` 取得閱讀頁再解析圖片。先檢查同一部作品從熱門、搜尋進入時有相同 URL。

## 3. HTML 的 HtmlParser.kt

把 selector 放在解析器。傳入主類別已下載的 Document 或 HTML 及 base URI。真站有轉址時用最後請求的 URL 解析相對連結，再對照允許的主機。

| 函式 | 範例輸入與處理 | 輸出 |
|---|---|---|
| listing | 定位 `main#books`，逐張 `a.book[href]` 呼叫 card，查 `a[rel=next][href]` | 去重後的 MangasPage |
| card | `absUrl("href")` 驗證後去除語言基底，取 h3 與 img 的 data-src | 尚未載入詳情的 SManga |
| details | 限定 article，讀 author、artist、genre、summary 與 data-status | 補齊資料才標記 initialized |
| chapters | `#chapters a[href]` 取穩定路徑、標題、data-number 和 data-time | 章節依序號降冪，非法日期回 0 |
| pages | `#reader img[data-src]` 依 DOM 順序取絕對網址 | 有效 URL 去重後從 0 編號 |

先確認列表容器存在，容器存在但沒有卡片才可能是空搜尋。詳情頁少了章節容器時應報結構異常。若有多組翻譯，唯一鍵要包含分組，不能用章名去重。範例只接受固定站內 PNG，真站要換成已確認的 CDN 及格式，含查詢字串時驗證解析後的 URL。

## 4. REST 的 api/dto

按回應功能建立檔案。先列真實 JSON 的必填和選填欄位，再寫 `@Serializable`。`@SerialName("total_pages")` 對應 totalPages。對缺少必要 ID 的資料報錯，不能給假 ID 讓解析通過。

- `Catalogue.kt` 寫 Book 和 Catalogue。`Book.toSManga()` 只從 id、title、cover 建立卡片。`Catalogue.toMangasPage()` 用 page、totalPages 判定末頁。完整片段見[列表教學](catalogue.md)。
- `ComicDetail.kt` 包含 book、作者、繪者、類型、簡介、狀態和 Chapter 清單。`book.toSManga().apply { author = this@ComicDetail.author }` 用明確 receiver 防止自己賦值給自己。將已確認的 finished、ongoing 映射到 Mihon，其他值回 UNKNOWN。章節用作品 ID 和章節 ID 組成 `/comic/42/chapter/2`，秒級時間戳乘 1000，毫秒不可再乘。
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

上方示範把 result 放在回應物件。範例檔案把相同檢查收在 Response.parseResult 擴充函式，主類別使用 `response.parseResult<Catalogue>().toMangasPage()`。登入失效或限流須依實際站點代碼給出操作提示。

## 5. interceptor/DemoInterceptor.kt 與正式攔截器

示範攔截器完全在本機回應。先建立帶中英文標題、題材、熱度和更新時間的資料，按請求語言與篩選條件排序、每兩筆分頁。catalogue 回列表，details 回作品與章節，reader 回圖片清單，render 用 Canvas 畫出帶頁碼的 PNG。以 `Response.Builder` 設 request、protocol、code、message、Content-Type 和 body。這讓網站行為和來源解析能分開閱讀。

真站移除 DemoInterceptor 和它的註冊。只有站點需要時才建立 `interceptor/<Concern>Interceptor.kt`。例如只為特定圖片主機加 Referer：

```kotlin
internal class CoverInterceptor(private val host: String, private val referer: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != host) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("Referer", referer).build())
    }
}
```

在 client 上 `addInterceptor(CoverInterceptor(coverHost, baseUrl))`。若讀取錯誤 body，關閉回應或重建 body。遇到 429 尊重 Retry-After，不做無限重試。

## 6. 有真實需求才加入的檔案

### Preferences.kt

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

主類別加 `ConfigurableSource`，先 `private val preferences = getPreferences()`，再建立 client。實作 `override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addQuality()`。載入章節時把 `preferences.quality` 傳給 API 組 URL。重開設定畫面確認值持久化。

### language/Translate.kt

四個範例在此提供 `String.localized(zh, en)`，Filter.kt 和 Preferences.kt 以語言選擇標籤。若需要繁簡轉換，將顯示轉換寫成純函式，例如 `fun String.translate(traditional: Boolean) = if (traditional) ChineseUtils.toTraditional(this) else ChineseUtils.toSimplified(this)`。使用前在模組 dependencies 加入 `implementation(project(':lib:chineseutils'))`。在主類別對標題或描述套用，保留 slug、URL、ID 與篩選代碼原值。多語內容切換由 Factory 和請求語言處理。

### special/TokenProvider.kt、special/RuntimePlatform.kt

若站點使用登入，TokenProvider 建構時接收該來源的偏好與授權客戶端。讀 token 時先檢查期限，過期時用 Mutex 保護更新，在鎖內重查有效期。用不含同一授權攔截器的 client 更新，防止遞迴。帳號失效清除過期狀態並提示重新登入。不要把私密值放入常數、例外或記錄。

若不同官方客戶端的協定真的不同，在 RuntimePlatform.kt 用 enum 表達站方接受的代碼，例如 `internal enum class RuntimePlatform(val code: String) { WEB("web"), ANDROID("android") }`。由選定平台傳給對應請求，不在各 DTO 猜測。範例只模擬公開內容，沒有登入或平台切換。
