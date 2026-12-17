import { Build, Checkpoint, Code, Source } from './Code'

export function Details() {
    return (
        <>
            <p className="lead">從熱門點開《星空》，Mihon 只知道它的標題、封面和 <code>/comic/42</code>。接下來要用這個路徑取回作品資料和兩個章節。</p>
            <h4>把可重用的路徑還原成網頁網址</h4>
            <p>在 ApiRepo 讓 <code>website()</code> 接受兩種路徑。作品是 <code>/comic/42</code>，第 2 話是 <code>/comic/42/chapter/2</code>。用格式檢查擋住外站網址和無關路徑，再補回 <code>baseUrl</code>。</p>
            <Source file="api/ApiRepo.kt" from="fun website" until="}" />
            <Source file="HtmlExample.kt" from="override fun getMangaUrl" until="}" />
            <h4>一次更新，共用同一份網頁</h4>
            <p>先看這個網站的資料分布。作品作者和章節出現在同一份 HTML 裡。若在兩個函式裡各自呼叫 <code>getHtml()</code>，同時更新時就會重複下載。</p>
            <Code language="xml" label="《星空》作品頁節錄">{`<article data-status="finished">
  <a class="book" href="/zh/comic/42">
    <h3>星空</h3><img data-src="/zh/comic/42/0.png">
  </a>
  <span class="author">Lin</span><span class="artist">Yu</span>
  <section id="chapters">
    <a href="/zh/comic/42/chapter/1" data-number="1" data-time="1704153600">第 1 話</a>
    <a href="/zh/comic/42/chapter/2" data-number="2" data-time="1704240000">第 2 話</a>
  </section>
</article>`}</Code>
            <Source file="HtmlExample.kt" from="override suspend fun details" until="override suspend fun pages" />
            <p>兩邊都使用相同的 <code>sharedHtml()</code> 請求。NanoSource 只在同一次更新裡共用回應，讀者下次刷新仍能看到新章節。只更新章節時，原本的作品資料會保留。解析時不要從共用文件刪除節點，以免另一邊讀不到。</p>
            <h4>補齊作品欄位</h4>
            <Source file="HtmlParser.kt" from="fun details" until="fun chapters" />
            <p>沿用列表的 <code>card()</code>，確保從搜尋、熱門和詳情取得的作品網址一致。找不到作者時，<code>?.text()</code> 會保留 null。書卡本身則不可缺少。遇到不認識的連載狀態回傳 <code>UNKNOWN</code>。完整解析後才標記已初始化。</p>
            <h4>每一話都要能被重新打開</h4>
            <Source file="HtmlParser.kt" from="fun chapters" until="fun pages" />
            <p>這個站的 <code>data-time</code> 單位是秒，Mihon 要毫秒，所以乘以 1000。時間格式異常時只將該筆設為 0。作品頁先列第 1 話，轉換後按章號由大到小排列。若真站有多個翻譯組，路徑要保留組別識別，別用同一個章名去重。</p>
            <Checkpoint>作者應為 Lin、繪者為 Yu，狀態是完結。第一筆章節的 <code>name</code> 是「第 2 話」，<code>chapter_number</code> 是 2，<code>date_upload</code> 是 1704240000000。只改亂第 1 話的日期，第二話仍應存在。</Checkpoint>
        </>
    )
}

export function Pages() {
    return (
        <>
            <p className="lead">第 2 話的章節網址指向閱讀頁。閱讀頁裡有三個圖片連結，要依序交給 Mihon，而且切到高畫質後能重新取得圖片。</p>
            <h4>先決定哪些資料要保存</h4>
            <p>保留章節的固定路徑，每次開啟時才讀出目前畫質，在請求上附加 <code>quality</code>。不要把暫時的圖片網址或畫質參數當成章節識別。</p>
            <Source file="api/ApiRepo.kt" from="fun reader" until="fun mangaPath" />
            <Source file="HtmlExample.kt" from="override suspend fun pages" until="override fun getMangaUrl" />
            <h4>把閱讀頁轉成 List&lt;Page&gt;</h4>
            <Code label="第 2 話 · 標準畫質" language="xml">{`<section id="reader">
  <img data-src="/zh/comic/42/chapter/2/1.png?quality=normal">
  <img data-src="/zh/comic/42/chapter/2/2.png?quality=normal">
  <img data-src="/zh/comic/42/chapter/2/3.png?quality=normal">
</section>`}</Code>
            <Source file="HtmlParser.kt" from="fun pages" until="private fun card" />
            <ol>
                <li>只找閱讀區內的圖片，避免把頁首圖示當成漫畫。這個範例只提供本站 PNG，其他站要依實際圖床和格式調整。</li>
                <li>檢查副檔名時暫時忽略問號後面的內容，交給閱讀器時仍保留完整圖址。排除重複圖後若一張都沒有，回報錯誤。</li>
                <li>最後才用 <code>mapIndexed</code> 編號。檔名 1.png 對應 <code>Page(0, imageUrl = url)</code>。若中間有一張重複，後續索引也不能跳號。</li>
            </ol>
            <h4>把設定接到畫面，也接到請求</h4>
            <p>在 <code>Constants.kt</code> 保留 <code>QUALITY_KEY</code>、<code>NORMAL</code> 和 <code>HIGH</code>。畫面顯示文字，真正保存的是固定代碼。就算舊資料不在選項內，讀取時也要能回到預設畫質。</p>
            <Source file="Preferences.kt" from="private val qualities" />
            <Source file="language/Translate.kt" />
            <Source file="HtmlExample.kt" from="override fun PreferenceScreen.sourcePreferences" until="override suspend fun popular" />
            <p>如果已經寫好 <code>Preferences.kt</code> 卻看不到選項，先檢查上面這一行。若畫面有選項、圖片卻沒變，確認 <code>pages()</code> 讀取的是本次設定，並用尚未快取的頁面重試。</p>
            <Checkpoint>第 2 話的圖上應印出 1、2、3，第 1 話有四頁。把畫質改成高畫質再重新開啟設定，選項要保留。重新載入未快取的圖片，範例會從 600 × 900 換成 1200 × 1800。</Checkpoint>
        </>
    )
}

export function Rest() {
    return (
        <>
            <p className="lead">現在換到 <code>example/zh/restexample/</code>。讀者還是搜尋「星空」，網站回傳的卻是 JSON。保留前面的六個入口，改寫網址、取資料和轉換模型的部分。</p>
            <Build module="restexample" />
            <p>從 <code>example/zh/restexample/build/outputs/apk/debug/</code> 安裝 <strong>REST Demo</strong>。範例的作品網頁仍是 <code>/zh/comic/42</code>，API 用 <code>/zh/api/v1/comic/42</code>。</p>
            <Source rest file="api/ApiRepo.kt" from="private val dataUrl" until="fun mangaPath" />
            <h4>先處理共用外層，再轉換書單</h4>
            <p>用「星空」加上「戀愛」篩選後，API 回傳一筆。先分清楚哪些欄位每種回應都有，哪些只屬於書單。</p>
            <Code language="json" label="GET /zh/api/v1/books · 回應">{`{
  "code": 0,
  "data": {
    "page": 1,
    "total_pages": 1,
    "items": [{
      "id": 44,
      "title": "星空下的約定",
      "cover": "https://example.invalid/zh/comic/44/0.png"
    }]
  }
}`}</Code>
            <Source rest file="api/ApiResponse.kt" />
            <p><code>T</code> 代表這次 <code>data</code> 裡的型別。書單用 Catalogue，詳情用 ComicDetail。先處理非零錯誤碼和缺少資料的情況，才能把成功但沒有命中的搜尋與 API 失敗分開。</p>
            <Source rest file="api/dto/Catalogue.kt" from="@Serializable" />
            <p>DTO 是描述回應形狀的資料類別。用 <code>@SerialName</code> 將 <code>total_pages</code> 對應成 Kotlin 的 <code>totalPages</code>。書名和 ID 是必要欄位，封面可省略。<code>this@Book.title</code> 明確讀取原始物件的標題，避免把空白標題指定給自己。</p>
            <Source rest file="RestExample.kt" from="private suspend fun loadBooks" until="override fun filters" />
            <h4>把同一份 JSON 拆成作品與章節</h4>
            <Source rest file="RestExample.kt" from="private suspend fun comic" until="override fun getMangaUrl" />
            <Source rest file="api/dto/ComicDetail.kt" from="fun toChapters" until="}" />
            <p><code>sharedJson</code> 在同一次更新共用作品資料。按「整份檔案」對照 <code>toSManga()</code> 和 <code>toChapters()</code>。兩個轉換只讀取資料，不在 DTO 內發出另一個請求。</p>
            <h4>陣列順序剛好相反時怎麼辦？</h4>
            <Source rest file="api/dto/ChapterContent.kt" />
            <p>範例刻意把第 2 話傳成 3、2、1。先按 <code>position</code> 排序，再取 URL、排除無效資料、去重和重新編號。照字串排序會讓 10.png 跑到 2.png 前面。</p>
            <Checkpoint>在練習分支暫時拿掉 <code>.sortedBy &#123; it.position &#125;</code>，重建安裝並避開快取。若第一張圖印的是 3，就找到了倒序原因。加回排序後應從 1 開始。</Checkpoint>
        </>
    )
}
