import { Build, Checkpoint, Code, Source } from './Code'
import { repo } from '../ui'

export function Setup() {
    return (
        <>
            <p className="lead">這次要讓 Mihon 搜到《星空》，點開第 2 話，讀完三張圖。你會親手寫出決定搜尋結果和閱讀順序的 Kotlin 函式，最後修好一個封面消失的問題。</p>
            <p>想請 AI 幫忙？直接看<a href="#contribute/ai">書源提示詞</a>。已經會寫書源，也可以跳到<a href="#contribute/port">接上真實網站</a>或<a href="#contribute/pr">提交 PR</a>。</p>

            <h4>準備一份能放心修改的副本</h4>
            <p>準備 Git、JDK 17、Python 3.11 以上，以及 Android Studio。用 SDK Manager 安裝 Android SDK Platform 34 和 Platform Tools。在 GitHub <a href={repo + '/fork'}>建立 Fork</a>，保留預設倉庫名稱。到你放專案的目錄開啟 PowerShell。</p>
            <Code>{`$owner = Read-Host "你的 GitHub 帳號"
git clone "https://github.com/$owner/copymanga-copy20.git"
Set-Location copymanga-copy20
git remote add upstream https://github.com/LittleSurvival/copymanga-copy20.git
git fetch upstream main
git switch -c practice/html upstream/main
git remote -v`}</Code>
            <p><code>origin</code> 應該指向你的 Fork，<code>upstream</code> 指向 LittleSurvival。以下指令都在專案根目錄執行。若已經有副本，先用 <code>git status</code> 確認工作區乾淨，核對遠端後再建練習分支。</p>

            <h4>先跑一次原版，再開始寫</h4>
            <p>用 Android Studio 開啟專案根目錄，等 Gradle 同步完成。在終端用 <code>java -version</code> 確認是 17。下方的 <code>CI</code> 設定只影響這個終端，讓檢查保留你寫下的格式。</p>
            <Build />
            <p>看到 <code>BUILD SUCCESSFUL</code> 後，將 <code>example/zh/htmlexample/build/outputs/apk/debug/</code> 裡的 APK 傳到測試手機安裝。若使用 ADB，先從清單確認測試裝置狀態是 <code>device</code>，再填序號和檔名。</p>
            <Code>{`adb devices -l
$serial = Read-Host "測試裝置序號"
$dir = "example/zh/htmlexample/build/outputs/apk/debug"
Get-ChildItem -LiteralPath $dir -Filter "*-debug.apk" -Name
$apk = Read-Host "這次建置的 APK 檔名"
adb -s "$serial" install -r "$dir/$apk"`}</Code>
            <p>請用支援擴充套件 API 1.6 的 Mihon。到「探索 → 擴充套件」確認並信任自己建置的套件，開啟中文來源裡的 <strong>HTML Demo</strong>。簽章衝突時請換乾淨的模擬器，保留日常使用的版本。</p>
            <Checkpoint>搜尋「星空」會得到兩本。選「題材 → 戀愛」後只剩《星空下的約定》。清空篩選，打開《星空》第 2 話，圖片上會依序印出 1、2、3。</Checkpoint>
            <h4>接下來怎麼練習</h4>
            <p>範例已經可以執行。每次選一個函式，保留它的簽名，先讀這章的輸入與預期結果，自己重寫函式內容，再對照答案。點程式碼上方的「整份檔案」可以看到 package、imports 與其他函式。練習改動只留在 <code>practice/html</code>。</p>
        </>
    )
}

export function Structure() {
    return (
        <>
            <p className="lead">一個書源把網站的資料轉成 Mihon 認得的作品、章節和圖片。拿「熱門」來說，先找出要請求的網址，再取回網頁，最後把每張書卡變成作品。</p>
            <h4>先找到你要編輯的檔案</h4>
            <p>在 Android Studio 用 Project 檢視展開 <a href={repo + '/tree/main/example/zh/htmlexample'}>example/zh/htmlexample</a>。教學中的 Kotlin 檔名都從下方最深的套件目錄算起。</p>
            <Code label="HTML Demo 的目錄" language="plain">{`example/zh/htmlexample/
├── build.gradle
├── res/mipmap-*/ic_launcher.png
└── src/eu/kanade/tachiyomi/extension/zh/htmlexample/
    ├── HtmlExample.kt
    ├── Constants.kt
    ├── api/ApiRepo.kt
    ├── HtmlParser.kt
    ├── Filter.kt
    ├── Preferences.kt
    ├── language/Translate.kt
    └── interceptor/DemoInterceptor.kt`}</Code>
            <dl className="roles">
                <dt>HtmlExample.kt</dt><dd>接收讀者操作，決定何時發請求、呼叫哪個解析函式。改「熱門」用哪一種排序，就從這裡開始。</dd>
                <dt>api/ApiRepo.kt</dt><dd>把頁碼、排序和書名組成網址。網域或參數名稱改了，先看這裡和 Constants.kt。</dd>
                <dt>HtmlParser.kt</dt><dd>只讀取已取得的網頁。若書卡的標題從 h3 變成 h2，改這裡的選擇器。</dd>
                <dt>Filter.kt</dt><dd>把「戀愛」等可見選項對應到網站代碼。介面翻譯集中在 language/Translate.kt。</dd>
                <dt>Preferences.kt</dt><dd>保存跨次開啟仍有效的選項，例如畫質，並驗證讀回來的值。</dd>
                <dt>DemoInterceptor.kt</dt><dd>在裝置內扮演網站，收到請求後直接產生回應。範例的 example.invalid 無法在瀏覽器打開。</dd>
            </dl>

            <h4>讓 Mihon 找到入口</h4>
            <p>打開 <code>build.gradle</code>。<code>extClass</code> 的開頭有一個點，代表套件下面的 <code>HtmlExample</code> 類別。<code>extLang</code> 對應目錄的 zh。最下方停用 release 的設定只用在教學模組。</p>
            <Source file="build.gradle" />
            <p>切到 <code>HtmlExample.kt</code>，把名稱、語言、ID 和預設網址逐項對照。Gradle 用十進位整數，Kotlin 的 Long 字面值加 <code>L</code>。設定物件先建立，需要時再從中讀取畫質。</p>
            <Source file="HtmlExample.kt" from="class HtmlExample" until="override suspend fun popular" />
            <Source file="Constants.kt" />
            <p><code>configureClient()</code> 在共用客戶端加上離線回應。<code>sourcePreferences()</code> 在「本插件資訊」下加入畫質選單。沒有額外選項的正式書源可以省略後者。</p>

            <details className="answer">
                <summary>第一次看 Kotlin？拆開讀一個函式</summary>
                <Source file="HtmlExample.kt" from="override suspend fun popular" until="override suspend fun latest" />
                <p>把這一行想成「給我頁碼，還你一頁作品」。<code>fun</code> 後面是函式名稱。括號裡的 <code>page: Int</code> 要你傳一個整數，括號後的 <code>MangasPage</code> 是回傳型別。等號右側就是要回傳的結果。</p>
                <p>讀巢狀呼叫時，先從最裡面的 <code>api.books</code> 開始。若想看到中間產生的網址，可以在練習分支把上面那一行換成下面的版本。<code>val</code> 保存一個不會被重新指定的值。</p>
                <Code label="HtmlExample.kt · 展開 popular()" language="kotlin">{`    override suspend fun popular(page: Int): MangasPage {
        val url = api.books(page, sort = "views")
        return loadBooks(url)
    }`}</Code>
                <p>代入 <code>page = 1</code>，第 1 頁的 url 應以 <code>/zh/books?sort=views&amp;page=1</code> 結尾。如果你有可附加偵錯器的 Mihon 測試版，也可以在 <code>return</code> 那一行設中斷點，打開熱門檢查 url。下一章就從這個網址開始寫。</p>
            </details>

            <h4>要覆寫哪個函式？</h4>
            <p><a href={repo + '/blob/main/core/src/main/kotlin/nanosource/NanoSource.kt'}>NanoSource</a> 已經處理 Mihon API 1.6 的入口。<code>override</code> 表示提供這個站的實作，<code>suspend</code> 允許等待網路回應時暫停協程。照讀者動作選擇下列函式。</p>
            <dl className="roles">
                <dt>popular / latest</dt><dd>輸入頁碼，回傳 MangasPage，裡面有作品清單和是否還有下一頁。</dd>
                <dt>search</dt><dd>多接收關鍵字和 FilterList，回傳相同格式。作品網址另由 mangaPath 辨識。</dd>
                <dt>details</dt><dd>輸入列表中的 SManga，回傳補齊作者、簡介和狀態的 SManga。</dd>
                <dt>chapters</dt><dd>輸入作品，回傳一組 SChapter，每一筆都要能重新開啟。</dd>
                <dt>pages</dt><dd>輸入章節，回傳依閱讀順序排列的 Page，索引從 0 開始。</dd>
            </dl>
            <Checkpoint>用 IDE 的「前往定義」從 <code>popular()</code> 追到父類別，再搜尋 <code>getPopularManga()</code>。第 1 頁會先準備篩選選項，接著才交給你實作的 <code>popular(page)</code>。</Checkpoint>
        </>
    )
}
