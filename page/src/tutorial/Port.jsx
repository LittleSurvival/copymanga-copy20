import { Checkpoint, Code } from './Code'
import { repo } from '../ui'

const tree = repo + '/tree/main/'

export function Branch() {
    return (
        <>
            <p>沿用<a href="#contribute">第一章</a>的遠端名稱。若還在練習分支，先檢查差異，將想保留的練習留在該分支的本機 commit。工作區乾淨後，從原倉庫最新的 main 開新分支。已經在正式工作分支的人跳過這一步。</p>
            <Code>{`git status --short --branch
git fetch upstream main
git switch --no-track -c fix/source-cover upstream/main`}</Code>
            <p><code>fix/source-cover</code> 是示意名稱。新增書源時可以改成 <code>feat/</code> 加上模組名。</p>
        </>
    )
}

export function Port() {
    return (
        <>
            <p className="lead">先在瀏覽器找到能解釋畫面的資料，再決定要改哪些檔案。要修現有書源，從 <a href={tree + 'src/zh'}>src/zh/</a> 找到對應模組，保留原有身分與檔案順序。新增書源才需要建立目錄和選擇 ID。</p>
            <h4>把練習和正式修改分開</h4>
            <Branch />
            <h4>每次只改一個條件</h4>
            <p>在有權使用的網站打開瀏覽器開發者工具的「網路」分頁，清空舊請求，重新整理。先看文件回應，再看 Fetch／XHR。用一個已知書名或作品 ID 在回應裡找，看它的順序能不能解釋畫面。</p>
            <ol>
                <li>記下熱門的前兩本，翻到下一頁。比較網址、方法、查詢或表單欄位，找出頁碼或游標。末頁要找到停止條件。</li>
                <li>回到第 1 頁切換「最新」。找一本剛更新的舊作，判斷這個列表按章節更新還是按上架時間排序。</li>
                <li>輸入關鍵字，分開觀察輸入提示和按下送出後的清單。再改一個題材，試一次查無結果與空詞搜尋。</li>
                <li>從兩個入口打開同一部作品，核對作品 ID、章節組別和閱讀順序。記錄哪些欄位會失效、是否需要合法登入、哪些圖片來自不同網域。</li>
            </ol>
            <p>例如網站把頁碼從 <code>page=2</code> 改為從 0 起算的 <code>offset=20</code>。先確認前三次請求的值是 0、20、40，每批確實取 20 本，再改 <code>ApiRepo</code>。傳回的 <code>hasNextPage</code> 仍依回應判斷。</p>
            <Code language="kotlin" label="ApiRepo.kt · 假設每批固定 20 本">{`fun popular(page: Int): String {
    require(page > 0)
    val limit = 20
    return baseUrl.toHttpUrl().newBuilder()
        .addPathSegment("popular")
        .addQueryParameter("offset", ((page - 1) * limit).toString())
        .addQueryParameter("limit", limit.toString())
        .build()
        .toString()
}`}</Code>
            <p>沿用<a href="#contribute/listing">書單那一章</a>的 <code>toHttpUrl</code> 匯入和 <code>loadBooks</code>，將主類別熱門入口改成下方一行。若回傳 JSON，就把 <code>loadBooks</code> 換成<a href="#contribute/rest">REST 寫法</a>。同一站可以同時有兩種格式，實例見<a href={tree + 'src/zh/hipmh'}>嬉皮漫畫</a>。</p>
            <Code label="主類別 · 使用新的熱門網址" language="kotlin">{'override suspend fun popular(page: Int): MangasPage = loadBooks(api.popular(page))'}</Code>

            <h4>新增來源才做的設定</h4>
            <p>下面用虛構的「露瑪漫畫」示範。站名、網址、ID、分級和端點都要換成你核實的資料。模組名只用小寫英文字母與數字。建立這些檔案，將需要的範例函式移過去，省略沒用到的功能。</p>
            <Code language="plain" label="單語 HTML 來源">{`src/zh/lumacomic/
├── build.gradle
├── changelog.md
├── res/mipmap-*/ic_launcher.png
└── src/eu/kanade/tachiyomi/extension/zh/lumacomic/
    ├── LumaComic.kt
    ├── Constants.kt
    ├── HtmlParser.kt
    └── api/ApiRepo.kt`}</Code>
            <p>全新來源用下方指令取得 Source ID。從其他書庫移植同一個站和語言時，先核對舊 ID、網址相容性與授權，再決定是否沿用。已發布的書源要保留原 ID，即使改名或搬站也一樣。</p>
            <Code>{'python .github/scripts/exId_calculator.py --name "露瑪漫畫" --lang zh'}</Code>
            <Code label="build.gradle" language="groovy">{`ext {
    extId = 643680742759777438
    extAppName = '露瑪漫畫'
    extName = 'LumaComic'
    extClass = '.LumaComic'
    extLang = 'zh'
    extVersionCode = 1
    extBaseUrl = 'https://reader.example/zh'
    isNsfw = false
}

apply from: "$rootDir/common.gradle"`}</Code>
            <p>每個欄位單獨一行，填固定值。將主類別命名為 <code>class LumaComic : NanoSource()</code>，放進 <code>eu.kanade.tachiyomi.extension.zh.lumacomic</code>，同步修正子目錄的 package、imports 和檔名。</p>
            <Code label="LumaComic.kt · 類別內的身分欄位" language="kotlin">{`override val lang: String = "zh"
override val name: String = "露瑪漫畫"
override val id: Long = 643680742759777438L

private val api = ApiRepo(lang)
override val baseUrl: String = api.baseUrl`}</Code>
            <p>若沿用範例的 <code>ApiRepo(lang)</code>，就在 <code>Constants.kt</code> 把 <code>SITE</code> 改成 <code>"https://reader.example"</code>，讓組合後的網址與 Gradle 一致。移除 <code>DemoInterceptor</code>、它的註冊和 imports，以及範例停用 release 的 <code>beforeVariants</code> 設定。逐一換掉示範用的端點、選項、選擇器和路徑檢查。</p>
            <h4>依網站需要擴充</h4>
            <dl className="roles">
                <dt>回傳 JSON</dt><dd>把外層錯誤放在 <code>api/ApiResponse.kt</code>，各功能資料類別與純轉換放在 <code>api/dto/</code>。不要在 DTO 裡發請求。</dd>
                <dt>有額外選項</dt><dd>搜尋選項放 Filter.kt。長期保存的設定用 Preferences.kt，記得用 <code>sourcePreferences()</code> 加入畫面。翻譯集中在 language/Translate.kt。</dd>
                <dt>需要登入</dt><dd>登入狀態放在 special/TokenProvider.kt。每個 interceptor 只處理一件事。區分限流、登入過期與無權存取，尊重網站限制，避免無限重試。不要將憑證寫進程式或紀錄。</dd>
                <dt>有多個語言書庫</dt><dd>參考<a href={tree + 'example/all/restexample'}>多語 REST 範例</a>，使用 src/all/、Factory 和 sources.json。每個實例都要有對應的 id、lang、name、baseUrl，ID 寫成十進位字串。只切換繁簡顯示時，保留單一書源即可。</dd>
            </dl>
            <h4>補上圖示和更新紀錄</h4>
            <p>用有授權的方形圖示，依 mdpi、hdpi、xhdpi、xxhdpi、xxxhdpi 輸出 48、72、96、144、192 px，放到各自的 <code>res/mipmap-密度/ic_launcher.png</code>。網站書源表會沿用發布流程產生的圖示。若引用他人程式碼或資源，保留相應授權與聲明。</p>
            <Code label="changelog.md · 與 build.gradle 同層" language="plain">{`> Info
+ 露瑪漫畫中文來源，支援熱門、最新與作品搜尋

> Update
+ 首次提供中文書源，可依題材搜尋與閱讀章節`}</Code>
            <Checkpoint>搜尋模組中殘留的 <code>example.invalid</code> 和 <code>DemoInterceptor</code>。同步 Gradle，確認能找到新模組。用測試裝置對照真站的分頁、搜尋、詳情、章節、圖片與設定，再準備 PR。</Checkpoint>
        </>
    )
}
