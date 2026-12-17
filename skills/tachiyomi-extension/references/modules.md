# 建立模組、入口與多語來源

## 選擇一個可執行範例

在倉庫根目錄的 [example/](../../../example/) 選一個接近目標網站的模組。同步 Gradle 後，四個範例會出現在 `:example:zh` 和 `:example:all` 下。建置指令、安裝與操作結果見[如何驗證書源](testing.md)。

| 目錄 | 先看哪個檔案 | 接著讀 |
|---|---|---|
| [example/zh/htmlexample](../../../example/zh/htmlexample/) | [HtmlExample.kt](../../../example/zh/htmlexample/src/eu/kanade/tachiyomi/extension/zh/htmlexample/HtmlExample.kt) | HtmlParser.kt，觀察 DOM 和下一頁 |
| [example/zh/restexample](../../../example/zh/restexample/) | [RestExample.kt](../../../example/zh/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/RestExample.kt) | api/dto 的 Catalogue、ComicDetail、ChapterContent |
| [example/all/htmlexample](../../../example/all/htmlexample/) | [HtmlExampleFactory.kt](../../../example/all/htmlexample/src/eu/kanade/tachiyomi/extension/all/htmlexample/HtmlExampleFactory.kt)、[sources.json](../../../example/all/htmlexample/sources.json) | 本模組的 HtmlExample 與解析器 |
| [example/all/restexample](../../../example/all/restexample/) | [RestExampleFactory.kt](../../../example/all/restexample/src/eu/kanade/tachiyomi/extension/all/restexample/RestExampleFactory.kt)、[sources.json](../../../example/all/restexample/sources.json) | 本模組的 RestExample 與 DTO |

各範例的 build.gradle 直接套用根目錄 common.gradle，停用 release variant。每個目錄都提供五種圖示和完整 Kotlin 程式。只需要讀自己選的模組。建置仍使用本倉庫的 Gradle、core 與版本目錄。

## 單語 build.gradle

以中文為例，正式模組放 `src/zh/<source>/`。以下示範如何把範例移植到正式建置。名稱、ID、網址和內容分級必須換成實際值。架構檢查會比對所有正式書源與範例的 ID，直接沿用示範 ID 會被拒絕。

```groovy
ext {
    extId = 2701297617106775339
    extAppName = 'REST Demo'
    extName = 'RestDemo'
    extClass = '.RestExample'
    extLang = 'zh'
    extVersionCode = 1
    extBaseUrl = 'https://example.invalid/zh'
    isNsfw = false
}

apply from: "$rootDir/common.gradle"
```

[中繼資料解析器](../../../.github/scripts/publish_extensions.py)直接讀取 `ext { ... }`。每個欄位單獨一行，字串使用引號，整數和布林值直接填寫，勿改用變數、運算式或行尾註解。`extName` 用羅馬字，`extAppName` 和 `extBaseUrl` 對照執行期名稱及預設公開網址。`extClass` 指到能以無參數建構的入口，`extLang` 等於目錄名。`extVersionCode` 是 APK 版號，新來源填 1。

移植到真站時，依實際目錄修正 package 與 imports，移除範例停用 release 的 `beforeVariants` 區塊與 `DemoInterceptor`，替換主機及協定，再按下方規則選擇來源 ID。

## 怎麼查 Gradle 的 libs

參考其他書源時，先到 [Keiyoushi 的 gradle/libs.versions.toml](https://github.com/keiyoushi/extensions-source/blob/main/gradle/libs.versions.toml) 查 `libs.*` 對應的 Maven 座標，再用[本專案的版本目錄](../../../gradle/libs.versions.toml)找同一個模組。例如 `com.squareup.okhttp3:okhttp` 在上游叫 `libs.okhttp.core`，在這裡叫 `libs.okhttp`。它和 [keiyoushi/extensions-lib](https://github.com/keiyoushi/extensions-lib) 都已包含在本專案的 `libs.bundles.common`，由 [common.gradle](../../../common.gradle) 統一引入。

## 選擇來源 ID

| 情況 | 怎麼決定 ID |
|---|---|
| 全新書源 | 用 [exId_calculator.py](../../../.github/scripts/exId_calculator.py) 計算預設值。 |
| 從其他書源倉庫移植同一個來源 | 可沿用對方已發布的 ID，也可在 `UPSTREAM.md` 選填來源說明。 |
| 本倉庫已發布的書源 | 保留現有 ID。改名、換網域或重新計算得到不同數字，都不構成換 ID 的理由。 |

### 沿用其他書庫的 ID

先在上游發布的 `index.min.json` 找到對應套件，再核對 `sources[]` 的 `name`、`lang`、`baseUrl` 和 `id`。確認是同站、同語言，舊作品與章節網址仍能使用。核對本倉庫是否已有其他來源使用這個 ID，若有衝突先交由維護者確認。

本倉庫發布既有單語來源時會保留訂閱索引的舊顯示名稱。例如 `包子漫画+` 對應程式中的 `包子漫画Plus`。請按套件名查索引，核對 ID 和語言，避免只按顯示名稱比對。

以下數字和站名只供示範。把上游 ID 原樣傳入 `--published-id`，讀取輸出的 `Source ID`。即使它與 `Default ID` 不同，仍採用前者。

```sh
python .github/scripts/exId_calculator.py --name "Example Reader" --lang zh --published-id 712345678901234567
```

- 單語書源在 `build.gradle` 寫 `extId = 712345678901234567`，Kotlin 寫 `override val id: Long = 712345678901234567L`。
- 多語書源每種語言分開核對。將每個 ID 以十進位字串寫入 `sources.json`，Factory 建立的各個 Source 也須回傳對應數值。不要拿 `all` 當成來源語言。

如需留下移植紀錄，可在 `build.gradle` 旁建立 `UPSTREAM.md`。以下是選填範例，使用時換成實際的固定版本連結。

```md
## 沿用的來源 ID

- 上游為 https://github.com/<owner>/<repo>/blob/<commit>/index.min.json
- 原書源 Example Reader（zh），ID 為 712345678901234567
- 保留 ID 以延續原書庫的收藏。已核對原有作品和章節網址。
- 僅沿用 ID，沒有引入上游程式碼。
```

有做相容性驗證才寫驗證結果。若也採用程式碼或資源，可在這裡補充採用的檔案和修改摘要。

## ID 寫在哪裡

APK 套件由語言目錄和模組名決定。每個 `NanoSource` 實例都繼承 `HttpSource`，各自有一個 Long ID。Mihon 預設取 `name.lowercase()/lang/versionId` 的 UTF-8 MD5 前八個位元組，按大端序合成整數並清除最高位。只將名稱轉小寫，空白仍有意義。`versionId` 預設 1，更新 APK 不改它。參見 [HttpSource](https://github.com/mihonapp/mihon/blob/e432937015fd6a8ba91f9cfec4e1692e6a265c3c/source-api/src/main/kotlin/eu/kanade/tachiyomi/source/online/HttpSource.kt#L94-L98)。

```text
python .github/scripts/exId_calculator.py --name "REST Demo" --lang zh
python .github/scripts/exId_calculator.py --name "vomic漫+" --lang zh --published-id 3001986353
python .github/scripts/exId_calculator.py --name "Multi REST Demo" --lang zh --lang en --base-url "https://example.invalid/{lang}"
```

計算器只輸出結果，不會改檔。第一行用 `Source ID` 的數字填入 Gradle `extId` 和 Kotlin `override val id: Long`，Kotlin 加 `L`。第二行同時列出預設值與應保留的歷史 ID。舊源先核對正式索引、程式與原設定，絕不只因重算結果不同就換 ID。第三行輸出可貼入下方 `sources.json` 的陣列。若各語言名稱不同，逐筆用實際名稱計算。

## 多語 build.gradle、Factory.kt、sources.json

正式多語來源放 `src/all/<source>/`。build.gradle 保留 extName、extVersionCode、isNsfw 及 common.gradle，把 extLang 設成 `'all'`，extClass 改成 `'.RestExampleFactory'`。單筆 extId、extAppName、extBaseUrl 由模組根目錄的 `sources.json` 取代。

在 `RestExampleFactory.kt` 引入 `eu.kanade.tachiyomi.source.Source` 與 `SourceFactory`。每種語言建立獨立的 `NanoSource` 實例。主類別建構子接收 lang、name、id，交給 ApiRepo 選主機或路徑。偏好、登入和游標依來源 ID 隔離，遠端篩選快照也會分開。

```kotlin
class RestExampleFactory : SourceFactory {
    override fun createSources(): List<Source> = listOf(
        RestExample("zh", "Multi REST Demo", 2399373382620492197L),
        RestExample("en", "Multi REST Demo", 5875166274756559673L),
    )
}
```

```json
[
  {"id":"2399373382620492197","lang":"zh","name":"Multi REST Demo","baseUrl":"https://example.invalid/zh"},
  {"id":"5875166274756559673","lang":"en","name":"Multi REST Demo","baseUrl":"https://example.invalid/en"}
]
```

`sources.json` 至少要有兩種不同語言。每筆只填 `id`、`lang`、`name`、`baseUrl` 四個非空字串，ID 為不含前導零的正數 `Long`，網址使用 HTTP 或 HTTPS。`all` 是 APK 的語言標記，實例用實際語言，例如 `zh` 和 `en`。只切換簡繁顯示時保留單一中文來源。

逐筆核對 Factory 建立的實例與 `sources.json`。CI 會檢查格式和 ID 唯一性，仍須確認執行期回傳的 ID、語言、名稱和預設網址都相符。

發布流程會自動辨識 `src/<lang>/<source>/build.gradle`。多語模組放在 `src/all/<source>/`，不必登記清單。不可直接將已發布的 `zh` 模組移到 `all`，這會改變套件名。

## 圖示、manifest 和歸屬

- `res/mipmap-<density>/ic_launcher.png` 使用有權使用的方形圖示，mdpi 到 xxxhdpi 分別輸出 48、72、96、144、192 px，檔名相同。
- `res/values/public.xml` 用於保留既有的公開資源 ID。維護舊源時沿用原本的 `type`、`name` 和 `id`，可對照[拷貝漫畫的宣告](../../../src/zh/copymanga/res/values/public.xml)。新源無此需求可省略。
- `AndroidManifest.xml` 只有額外需求才建立。基本形式為 `<manifest xmlns:android="http://schemas.android.com/apk/res/android" />`。共用 manifest 已宣告入口及 API 版本。建置後檢查合併結果。
- `assets/` 放執行時真的會讀取的靜態檔或授權聲明。移植程式碼或資源前，先確認原授權允許再散布。

### 從其他 App 開啟作品

先讓[搜尋框貼上網址](search.md#搜尋框貼上網址)能找到同一作品。若站方提供可分享的 HTTPS 作品網址，再對照[嬉皮的 AndroidManifest.xml](../../../src/zh/hipmh/AndroidManifest.xml) 註冊 [`nanosource.source.UrlActivity`](../../../core/src/main/java/nanosource/source/UrlActivity.java)。

- 只在 `intent-filter` 列出已驗證的 `android:host` 和作品 `android:pathPrefix`，保留 `VIEW`、`DEFAULT` 和 `BROWSABLE`。每個主機與前綴組合都要適用。
- 在 activity 的 `nanosource.mangaPath` metadata 填完整路徑正規表示式，和 `ApiRepo.mangaPath` 一致。例如 `/comic/[1-9][0-9]*/?` 能比對 `/comic/42`，不會把 `/comic/42/9` 當成作品。
- 接收器只轉送標準連接埠、不帶帳密的 HTTPS 網址，並移除 query 和 fragment。作品 ID 若只在 query 裡，先保留書源內的貼網址功能。建置後同時驗證正常作品、非本站主機和章節頁。

### 授權和來源說明

模組根目錄可放 `LICENSE` 和 `NOTICE`，也接受 `.txt` 或 `.md` 副檔名。前者放授權全文，後者保留適用的原始聲明。若 APK 也要隨附聲明，放入 `assets/` 並核對建置產物。

`UPSTREAM.md` 和額外的來源連結可選填。散布採用 [Apache License 2.0 第 4 條](https://www.apache.org/licenses/LICENSE-2.0) 的程式碼或 APK 時，須隨附授權全文，在修改過的檔案顯著標示變更，並在散布的原始碼中保留適用的著作權、專利、商標與歸屬聲明。若上游附有 `NOTICE`，衍生作品須以可讀形式保留其中適用的歸屬內容。其他授權依各自條款處理。

## 更新紀錄

每個正式書源都要在 `build.gradle` 旁提供 `changelog.md`，例如 `src/zh/hipmh/changelog.md`。保留既有站點說明，按下列順序各寫一個非空區段，使用 UTF-8 和 LF。

```text
> Info
+ 支援的功能或使用限制

> Update
+ 這一版使用者能感受到的變化
```

## 版號與手動發布

新書源的 `extVersionCode` 從 `1` 開始。既有書源開 PR 時保留原值，維護者授權發布後才手動設為 `repo` 分支 `index.min.json` 中相同套件的 `code + 1`。PR 通過不代表版號已符合發布條件。

[發布流程](../../../.github/workflows/publish-extensions.yml)只從主倉庫的 `main` 手動執行。`plan` 和 `publish` 可選 `all` 或單一模組，例如 `copymanga` 或 `zh/copymanga`。同名時用完整的 `<lang>/<source>`。流程不會代改版號，任何同版、降版或跳版都會列出原因並停止整批操作。

- `plan` 檢查訂閱資料、版號與來源身分，列出預計發布的項目。
- `check-key` 核對現有 APK 與簽章金鑰，略過版號檢查，不會建置或發布。
- `publish` 才會建置、簽章、更新 `repo` 並建立 GitHub Release。`example/` 不參與發布。
