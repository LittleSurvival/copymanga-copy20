# 書源目錄規格

新來源及補完未實作骨架時，依下列檔案樹建立模組。標記 `?` 的項目只在對應功能存在時建立，路徑與大小寫固定。禁止空檔、空目錄、同義替代檔名及自訂分層。既有來源局部修復沿用原布局，不為套用規格搬檔。新需求確實無法歸類時，先說明原因並提議更新規格。

```text
src/<lang>/<source>/
├── build.gradle
├── changelog.md
├── sources.json                                     ?
├── AndroidManifest.xml                              ?
├── assets/                                          ?
├── UPSTREAM.md                                      ?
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
    ├── language/Translate.kt                         ?
    └── special/                                      ?
        ├── TokenProvider.kt                          ?
        └── RuntimePlatform.kt                        ?
```

- 以中文 htmlexample 為例，主類別 `HtmlExample.kt` 的 package 為 `eu.kanade.tachiyomi.extension.zh.htmlexample`，`api/ApiRepo.kt` 再加 `.api`。多語模組將 zh 換成 all。
- 單語 `extClass` 指向主類別，build.gradle 填 extId、extAppName、extBaseUrl。多語 `extClass` 指向自己的 Factory，另加 `sources.json` 宣告各實例的 ID、語言、名稱和網址。兩種寫法見[模組教學](modules.md)。
- 所有正式 Kotlin 檔案的 package 與模組 `src/` 下的目錄一致。圖示採用 mdpi、hdpi、xhdpi、xxhdpi、xxxhdpi 五種密度。
- 每個 `src/` 書源的更新紀錄與 `build.gradle` 同層，檔名為 `changelog.md`。保留維護者的內容，格式見[發布紀錄](modules.md#更新紀錄)。`example/` 範例免附。
- 自訂 manifest 和執行期資產按需加入。[沿用其他書庫的來源 ID](modules.md#沿用其他書庫的-id) 時可在模組根目錄選填 `UPSTREAM.md`。引入外部程式碼或資源時須保留[原授權要求的聲明](modules.md#圖示manifest-和歸屬)。
- 同一個 PR 可以同時修改 `core/`、`lib/` 和 `src/`，也可以修改多個書源。根目錄檔案與其他目錄禁止變更，包括刪除與改名。改動共用庫時請依[共用庫 PR 審查流程](libraries.md)檢查呼叫端。
- `src/<lang>/<source>/tests/` 只放本機測試，Git 會忽略它。強制加入測試檔、改名搬入或新增測試依賴與測試目錄設定都會被 PR 檢查拒絕。交付前核對 PR 差異，僅回報驗證結果。

- `<SourceName>.kt` 負責 Mihon 生命週期、請求與解析協調、client 組裝。
- `Constants.kt` 放固定 metadata、preference keys、enum options。不要放會變動的 response state。
- `api/ApiRepo.kt` 統一組裝網站、API、閱讀器與圖片端點。純 HTML 來源也使用此路徑。不得解析 response。
- `HtmlParser.kt` 集中 HTML selector、DOM 解析和內嵌資料擷取。傳入 Document 或 Element，不自行發送請求。
- `api/ApiResponse.kt` 僅處理多個端點共用的回應外層與錯誤語意。
- `api/dto/<Feature>.kt` 按功能放 wire models 與純 mapping，例如 `Catalogue.kt`、`ChapterList.kt`、`ChapterContent.kt`。同一功能的巢狀模型放一起，只有一組也使用此路徑。純 HTML 無結構化資料時省略 DTO。
- `Filter.kt` 負責篩選類型、選項清單與遠端選項更新。
- `Preferences.kt` 負責偏好設定、預設值、合法性驗證與型別安全的存取。
- `interceptor/*.kt` 下的每個 interceptor 只處理一項職責。
- `language/Translate.kt` 只負責簡繁轉換與介面文字在地化。人氣、評分、日期等格式化函式放在使用它的 DTO 或解析檔內，優先設為私有。
- `special/TokenProvider.kt` 管理登入與 token 生命週期，`special/RuntimePlatform.kt` 處理平台差異。不可用 `special/` 收納雜項。
