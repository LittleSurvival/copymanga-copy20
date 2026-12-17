# 共用庫 PR 審查流程

只有修改本專案的 [lib/](../../../lib/) 或 [core/](../../../core/) 才走這個流程。書源直接使用既有庫時，照一般書源流程驗證即可。

## 貢獻者先確認影響範圍

| 變更 | 要查什麼 |
|---|---|
| 新增 `lib/<name>/` | 列出至少兩個需要相同行為的正式書源和實際呼叫位置。介面穩定後才抽成庫。參照 [chineseutils](../../../lib/chineseutils/build.gradle.kts) 在庫根目錄建立 `build.gradle.kts` 並套用 `lib-android`，由 [settings.gradle.kts](../../../settings.gradle.kts) 自動載入。 |
| 修改既有庫 | 查直接及間接引用它的書源。依實際呼叫端驗證，現有庫只有一個使用者也可以修復。 |
| 刪除或改名 | 在變更前的版本查原有呼叫端，再核對 PR 是否都已遷移或移除引用。 |
| 修改 `core/` | [common.gradle](../../../common.gradle) 會讓所有書源都引入 `core`，需涵蓋所有正式書源及四個範例。修改 [NanoSource](../../../core/src/main/kotlin/nanosource/NanoSource.kt) 時，依[驗證教學](testing.md#3-用正式書源對照真站)核對單獨更新、共用回應、網址分流及遠端選單等受影響的行為。 |

在根目錄用下列指令查詢。把 `textinterceptor` 換成實際庫名。查詢結果也包含引用它的範例。

```sh
java -jar gradle/wrapper/gradle-wrapper.jar -q :lib:textinterceptor:printDependentExtensions
```

## 送出與審查

1. **作者**在 PR 自由說明原因、受影響的書源、相容性及實際驗證結果。若有破壞性變更，在同一個 PR 遷移受影響的 `core/`、`lib/`、`src/` 呼叫端。若範例也需改動，先告知維護者協調，勿將 `example/` 放進 PR。移植外部程式碼時，遵守[原授權要求](modules.md#圖示manifest-和歸屬)，可選填 `UPSTREAM.md`。測試與樣本只留在本機。
2. **[PR 必過檢查](testing.md#pr-必過檢查)** 列出目前各庫的引用關係，建置共用庫、正式書源和範例的 Debug 版本。`lintKotlin` 只涵蓋套用 `extension-lint` 的書源和範例。共用庫的程式風格與相容性仍需人工審查。
3. **維護者**核對舊呼叫方式、預設值、錯誤處理及各書源的實際行為。例如改動 `textinterceptor` 時，逐一核對使用它的書源能否顯示長文、保留換行，普通圖片是否仍能開啟。驗證方式依[使用者環境](testing.md)調整。
4. CI 失敗、遺漏呼叫端、授權不明或相容性仍有疑慮時，指出具體檔案、受影響的操作和需要補的證據，請作者修正後重審。確認通過再核准。發布時另行決定哪些書源需要更新版本與 `changelog.md`。

[CODEOWNERS](../../../.github/CODEOWNERS) 會在相關 PR 準備好審查時請維護者審閱。若要強制核准才能合併，需在目標分支另行啟用 [Code Owner 核准規則](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-code-owners)。
