# 書源目錄規格

[架構檢查](../../../.github/scripts/check_structure.py)會掃描所有正式書源和範例。`<lang>` 是兩個小寫英文字母或 `all`，`<source>` 只用小寫英文字母和數字。標記 `?` 的項目按需建立，多語模組必須同時提供 Factory 和 `sources.json`。路徑與大小寫固定，不建立空檔、空目錄、符號連結或自訂分層。既有來源局部修復保留原有函式順序。

```text
src/<lang>/<source>/
├── build.gradle
├── changelog.md
├── sources.json                                     ?
├── AndroidManifest.xml                              ?
├── assets/                                          ?
├── UPSTREAM.md                                      ?
├── LICENSE                                          ?
├── NOTICE                                           ?
├── res/values/public.xml                            ?
├── res/mipmap-<density>/ic_launcher.png
└── src/eu/kanade/tachiyomi/extension/<lang>/<source>/
    ├── <SourceName>.kt
    ├── <SourceName>Factory.kt                       ?
    ├── Constants.kt
    ├── HtmlParser.kt                                ?
    ├── Filter.kt                                    ?
    ├── Preferences.kt                               ?
    ├── api/
    │   ├── ApiRepo.kt
    │   ├── ApiResponse.kt                           ?
    │   └── dto/<Feature>.kt                         ?
    ├── interceptor/<Concern>Interceptor.kt          ?
    ├── language/Translate.kt                        ?
    └── special/                                     ?
        ├── TokenProvider.kt                         ?
        └── RuntimePlatform.kt                       ?
```

- 以中文 htmlexample 為例，主類別 `HtmlExample.kt` 的 package 為 `eu.kanade.tachiyomi.extension.zh.htmlexample`，`api/ApiRepo.kt` 再加 `.api`。多語模組將 zh 換成 all。
- 單語 `extClass` 指向主類別，build.gradle 填 extId、extAppName、extBaseUrl。多語 `extClass` 指向自己的 Factory，另加 `sources.json` 宣告各實例的 ID、語言、名稱和網址。兩種寫法見[模組教學](modules.md)。
- 所有 Kotlin 檔案的 package 與模組 `src/` 下的目錄一致。`<SourceName>`、`<Feature>`、`<Concern>` 用大寫英文字母開頭，後面只用英文字母或數字。主類別與 Factory 的類別名必須和檔名相同。圖示採用 mdpi、hdpi、xhdpi、xxhdpi、xxxhdpi 五種密度。
- 每個 `src/` 書源的更新紀錄與 `build.gradle` 同層，檔名為 `changelog.md`。保留維護者的內容，格式見[發布紀錄](modules.md#更新紀錄)。`example/` 範例免附。
- 請按需要加入 [manifest、資產、public.xml 和授權檔](modules.md#圖示manifest-和歸屬)。[沿用其他書庫的來源 ID](modules.md#沿用其他書庫的-id) 時可在模組根目錄選填 `UPSTREAM.md`。
- `tests/` 只放在本機。PR 範圍與檢查方式見 [PR 必過檢查](testing.md#pr-必過檢查)。改動共用庫時另依[共用庫 PR 審查流程](libraries.md)檢查呼叫端。

## Kotlin 檔案分工

- `<SourceName>.kt` 繼承 [NanoSource](../../../core/src/main/kotlin/nanosource/NanoSource.kt)，實作[六個書源函式](../SKILL.md#nanosource-的六個書源函式)。有需要再加 `filters()`、`mangaPath`、`configureClient` 和 `configureHeaders`。
- `Constants.kt` 放固定 metadata、preference keys、enum options。不要放會變動的 response state。
- `api/ApiRepo.kt` 統一組裝網站、API、閱讀器與圖片端點，處理作品網址和站內 ID 的轉換。純 HTML 來源也使用此路徑。不得解析 response。
- `HtmlParser.kt` 集中 HTML selector、DOM 解析和內嵌資料擷取。傳入 Document 或 Element，不自行發送請求。
- `api/ApiResponse.kt` 僅處理多個端點共用的回應外層與錯誤語意。
- `api/dto/<Feature>.kt` 按功能放 wire models 與純 mapping，例如 `Catalogue.kt`、`ChapterList.kt`、`ChapterContent.kt`。同一功能的巢狀模型放一起，只有一組也使用此路徑。純 HTML 無結構化資料時省略 DTO。
- `Filter.kt` 負責篩選類型、選項清單和遠端選項解析。主類別的 `filters()` 用 [`filterData`](filters.md#同時載入多組遠端選項) 取得資料。
- [`Preferences.kt`](implementation.md#preferenceskt) 只放書源自己的選項、預設值、合法性驗證與型別安全的存取。只有「本插件資訊」時省略此檔。
- `interceptor/<Concern>Interceptor.kt` 每個檔案只處理一項職責，例如 `CoverInterceptor.kt`。
- `language/Translate.kt` 只負責簡繁轉換與介面文字在地化。人氣、評分、日期等格式化函式放在使用它的 DTO 或解析檔內，優先設為私有。
- `special/TokenProvider.kt` 管理登入與 token 生命週期，`special/RuntimePlatform.kt` 處理平台差異。不可用 `special/` 收納雜項。
