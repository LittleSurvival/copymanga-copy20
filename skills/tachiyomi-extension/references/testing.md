# 如何驗證書源可用

## PR 必過檢查

提交到 `main` 的 PR 只能改 `core/`、`lib/`、`src/`，可以跨目錄、跨書源。新增、修改、刪除、搬移、改名都算，改名會檢查新舊兩條路徑。請將根目錄檔案及其他目錄的變更移出 PR。

[Git 忽略規則](../../../.gitignore)涵蓋根目錄 `tests/`、`src/<lang>/<source>/tests/` 和 `example/<lang>/<source>/tests/`。即使強制加入，PR 仍會被拒絕。測試程式與樣本留在本機，不在書源 `build.gradle` 新增測試依賴或測試目錄設定。保留既有設定。

| GitHub 必過項目 | 檢查內容 |
|---|---|
| [Architecture and workflows](../../../.github/workflows/pr-check.yml) | 檢查全部變更路徑、[模組結構](file-tree.md)、書源和範例的 ID 是否重複、正式書源的 `changelog.md`，並用 `actionlint` 驗證工作流程。 |
| [Android build and Kotlin formatting](../../../.github/workflows/pr-check.yml) | 上一項通過後，用 JDK 17 和 `CI=true` 執行 `lintKotlin assembleDebug`。正式書源與四個範例都要通過。改到 `core/` 或 `lib/` 會先列出[共用庫的引用](libraries.md)。 |
| [PR file scope](../../../.github/workflows/pr-scope.yml) | 前一個流程結束後，另用 `main` 上的[路徑規則](../../../.github/scripts/pr_scope.py)核對 GitHub 的 PR 檔案清單。它不執行 PR 裡的程式碼。 |

**送出前在本機重現**　先讓工作分支跟上目標倉庫最新的 `main`，將這次要提交的新檔逐一加入 Git。下例假設目標是 `origin/main`。若 `origin` 是自己的 fork，改用指向原倉庫的遠端，例如 `upstream/main`。省略 `--base` 會漏掉 PR 範圍檢查。

```sh
git status --short
git diff --name-status --no-renames origin/main
python .github/scripts/check_structure.py --base origin/main
```

結構檢查需要 Python 3.11 以上。已安裝 `actionlint` 時可用 `actionlint -oneline` 檢查工作流程。依下節設定 `CI=true` 後，執行 `java -jar gradle/wrapper/gradle-wrapper.jar --console=plain --continue lintKotlin assembleDebug` 重現完整建置。`PR file scope` 由 GitHub 在推送後回報。

未通過時，從 PR 的 Checks 打開失敗項目，依摘要中的「位置、原因、建議修正」處理，再推送到同一個 PR。若 Android 被跳過，先修正架構檢查。CI 不會代跑裝置或真站操作，也不會發布書源。

例如 `HipManga.kt` 出現 `import-ordering`，可用下列指令只整理該模組內同名的檔案。核對 `git diff` 後重跑 `lintKotlin` 和 `assembleDebug`。

```sh
java -jar gradle/wrapper/gradle-wrapper.jar :src:zh:hipmh:formatKotlin -PformatFiles=HipManga.kt
```

> **以下本機測試流程僅供參考，實際步驟視使用者的環境而定。** 若環境有限，先完成能執行的項目，並註明哪些功能尚未驗證。

第一次寫源，可以先跑一個 [example/](../../../example/) 熟悉流程，再用自己的書源對照真站。修現有來源時，先記下能重現問題的作品、操作和預期結果，修改後用同一組條件重做。

## 1. 建置一個模組

在倉庫根目錄執行。準備 JDK 17、Android SDK 和 Platform Tools，SDK 平台版本見 [AndroidConfig.kt](../../../buildSrc/src/main/kotlin/AndroidConfig.kt)。用 `java -version` 和 `adb devices -l` 確認環境。只建置時不需要裝置。

以下直接用 Java 執行專案的 Gradle Wrapper，也可以依環境使用 `./gradlew` 或 `gradlew.bat`。本專案預設在 lint 前自動格式化。若只想檢查，在專用的 PowerShell 視窗先執行 `$env:CI = "true"`，或在 Bash 指令前加 `CI=true`。完成後用 `git diff` 核對變更。

**單語 HTML 範例**

```sh
java -jar gradle/wrapper/gradle-wrapper.jar :example:zh:htmlexample:lintKotlin :example:zh:htmlexample:assembleDebug
```

**多語 REST 範例**

```sh
java -jar gradle/wrapper/gradle-wrapper.jar :example:all:restexample:lintKotlin :example:all:restexample:assembleDebug
```

**自己的書源**　把任務換成 `:src:<lang>:<source>:<task>`。以嬉皮漫畫為例，執行下列指令檢查格式並建置。

```sh
java -jar gradle/wrapper/gradle-wrapper.jar :src:zh:hipmh:lintKotlin :src:zh:hipmh:assembleDebug
```

看到 `BUILD SUCCESSFUL` 後，在模組的 `build/outputs/apk/debug/` 確認產生 APK，接著在閱讀器確認功能。

若本機已有測試及對應設定，可另外執行 `testDebugUnitTest`。任務顯示 `NO-SOURCE` 代表沒有測試可跑。PR 的建置不會執行這個任務。

## 2. 在測試裝置載入

使用支援本專案 extension API 1.6 的 Mihon。若要啟動模擬器，在 Android Studio 的 Device Manager 選現有的虛擬裝置，或用 `emulator -list-avds` 查詢本機的 AVD 名稱。啟動後，安裝前先列出目前連線的裝置。

```sh
adb devices -l
```

第一欄是這次連線的 ADB 序號，可能隨模擬器啟動而改變。`adb -s` 使用這個序號。只選狀態為 `device` 的目標。若沒有可用裝置，先等模擬器開機完成或在手機上確認偵錯授權，再重新列出。

**注意安裝衝突**　[common.gradle](../../../common.gradle) 的 `installDebug` 會先執行 `uninstallDebug`。測正式書源請優先用獨立模擬器。若 `adb install -r` 回報簽章不相容，改用乾淨的測試裝置，避免移除日常使用的正式版。

**只有一台裝置**　確認它就是測試目標，選要試的範例執行。APK 檔名以本次建置結果為準。

```sh
adb install -r example/zh/htmlexample/build/outputs/apk/debug/tachiyomi-zh.htmlexample-v1.6.1-debug.apk
adb install -r example/all/restexample/build/outputs/apk/debug/tachiyomi-all.restexample-v1.6.1-debug.apk
```

**同時連接多台裝置**　在 PowerShell 執行 `$serial = Read-Host "輸入測試裝置的 ADB 序號"`，或在 Bash 執行 `read -r serial`，貼上目標那一列的第一欄。後續指令都指定同一個序號。若無法辨別哪台是測試機，先確認，別自動取第一台。

```sh
adb -s "$serial" get-state
adb -s "$serial" install -r example/zh/htmlexample/build/outputs/apk/debug/tachiyomi-zh.htmlexample-v1.6.1-debug.apk
```

用自己的模組時，將路徑換成 `src/<lang>/<source>/build/outputs/apk/debug/` 下的實際 APK。也可以把 APK 傳到測試手機，從檔案管理員開啟安裝。

1. 安裝成功後開啟 Mihon，進入「瀏覽 → 擴充套件」（Browse → Extensions）。只信任自己建置並確認過的 APK。
2. 回到「瀏覽 → 來源」（Browse → Sources），開啟相應的語言。單語範例找 `HTML Demo`，多語範例應在中文和英文各看到一個 `Multi REST Demo`。
3. 裝了卻找不到時，先重開 Mihon，查信任狀態和語言篩選，再核對套件名、`extClass`、API 版本與多語 Factory 的 `createSources()`。多語實例的 ID、語言和名稱應對得上 [sources.json](../../../example/all/restexample/sources.json)。

## 3. 離線跑範例

四個模組都由 `DemoInterceptor` 在裝置內回應。安裝完成後可以離線操作，`example.invalid` 無法在外部瀏覽器開啟。每批兩本，Mihon 可能預先載入下一批，直接看到四本時核對順序與是否重複即可。

| 在 Mihon 做什麼 | 應該看到什麼 |
|---|---|
| 中文 `HTML Demo` 開熱門 | 星空、海岸來信、星空下的約定、雲端之城，最後一筆後停止 |
| 切最新 | 星空下的約定、海岸來信、星空、雲端之城 |
| 搜尋「星空」，再選「題材 → 戀愛」並套用 | 原本有兩筆，套用後只剩「星空下的約定」 |
| 改搜「不存在的書名」 | 沒有命中，不顯示熱門或連線錯誤 |
| 清除篩選，從熱門打開《星空》 | 作者 Lin、繪者 Yu，章節由第 2 話排到第 1 話。第 2 話有 3 頁，第 1 話有 4 頁 |
| 在英文 `Multi REST Demo` 搜尋 `Starry`，選 `Genre → Romance` 並套用 | 先有 Starry Sky 和 Starry Promise，套用後只剩 Starry Promise |
| 打開 Starry Promise 的 Chapter 2 | 比對圖片上印的頁碼，應依序為 1、2、3。REST 範例故意倒序回傳，能用來抓出圖片順序錯誤 |
| 回到 Extensions，點 Multi REST Demo 的齒輪，再點 English 旁的齒輪。把 Image quality 改成 High | 重開設定仍顯示 High。重新載入章節，避開已快取的圖片。若檢查原圖尺寸，標準為 600 × 900，高畫質為 1200 × 1800 |

## 4. 換成真站驗證

新書源逐項走一遍。局部修正聚焦原問題和共用同一個請求或解析器的功能。若從範例移植，先確認已移除 `DemoInterceptor`、示範網址和範例 ID。

| 要驗證的功能 | 對照方式 |
|---|---|
| [熱門、最新與分頁](catalogue.md) | 同一時間、相同語言和條件下，比對網站前幾本與續頁作品連結。用剛出新章的舊作確認最新。末頁不能不斷重複，固定榜單只有一頁也合理 |
| [搜尋](search.md)與[篩選](filters.md) | 試已知作品、無結果、空詞加分類、文字加條件。換詞或改條件後從第 1 頁開始，續頁仍保留條件。忽略的篩選要與畫面提示一致 |
| 詳情與章節 | 同一作品從列表和搜尋進入時 `SManga.url` 相同。核對標題、封面、作者、章節數與順序。單獨更新詳情或章節時，另一項應保留 |
| 閱讀圖片 | 選一話和網站對照第一、中間、最後一頁的實際畫面。再開另一話，確認圖片沒有空白、重複、倒序或串到上一話 |
| 選用功能與錯誤 | 有多語、設定或登入功能才測對應情境。重開來源確認設定生效。遇到登入限制、限流或解析異常應能辨識原因，不能顯示成零筆 |

## 5. 如何回報結果

用一兩句說明跑了什麼、預期和實際結果，分清建置、離線範例、裝置與真站。沒有裝置或無法登入時，直接說明哪段未驗證。附錯誤訊息前遮蔽帳號、Cookie、權杖和帶簽名的網址。

> 多語 REST Debug 建置成功。在 Mihon 英文來源搜尋 Starry 有兩本，套用 Romance 後只剩 Starry Promise。第 2 話三張圖片順序正常。這次使用離線範例，未驗證真站。
