import { Build, Checkpoint, Code, Source } from './Code'

export function Practice() {
    return (
        <>
            <p className="lead">假設讀者回報「書名和內頁都看得到，只有封面不見了」。在 <code>practice/html</code> 讓範例站改一次版，找出原因，再讓新舊兩種網頁都能顯示封面。</p>
            <h4>讓問題出現</h4>
            <p>在 HTML Demo 的 <code>DemoInterceptor.kt</code> 找到產生書卡的 <code>book()</code>，只把這裡的 <code>data-src</code> 換成 <code>src</code>。保留 <code>reader()</code>，它負責的是內頁。</p>
            <Source file="interceptor/DemoInterceptor.kt" from="private fun book(" until="private fun details(" />
            <Code label="改版後的書卡" language="xml">{`<a class="book" href="/zh/comic/42">
  <h3>星空</h3><img src="/zh/comic/42/0.png">
</a>`}</Code>
            <Build />
            <p>依<a href="#contribute">第一章</a>重新安裝，在沒快取過這本書的測試環境打開熱門。若使用可附加偵錯器的 Mihon 測試版，也能在 <code>card()</code> 裡設定中斷點，比較 <code>element.outerHtml()</code> 與解析後的 <code>thumbnail_url</code>。這樣就算畫面仍有舊圖，也能分辨問題。</p>

            <h4>沿著同一張書卡找原因</h4>
            <Source file="HtmlParser.kt" from="private fun card(" until="}" />
            <p><code>img</code> 還在，所以 <code>?.</code> 會繼續執行。缺少屬性時，Jsoup 的 <code>absUrl("data-src")</code> 會得到空字串。直接在後面接 <code>?:</code> 只會處理 null，仍然讀不到新欄位。</p>
            <p>試著改寫這一段。優先使用有效的 <code>data-src</code>，其次才是 <code>src</code>。在這個範例，每本書的封面路徑都等於該書的完整連結加上 <code>/0.png</code>。兩個值都不合格時保留作品，讓封面為 null。</p>

            <details className="answer">
                <summary>對照解法與 Kotlin 程式碼</summary>
                <p>在 <code>HtmlParser</code> 物件內，用下方兩個函式取代原本的 <code>card()</code>。保留物件最外層的右大括號。檔案已經匯入所需的 Element 和 SManga。</p>
                <Code label="HtmlParser.kt · 取代 card()" language="kotlin">{`    private fun card(element: Element, baseUrl: String): SManga = SManga.create().apply {
        val link = element.absUrl("href")
        require(link.startsWith("$baseUrl/comic/"))
        url = link.removePrefix(baseUrl)
        title = requireNotNull(element.selectFirst("h3")).text()
        thumbnail_url = cover(element, link)
        initialized = false
    }

    private fun cover(element: Element, link: String): String? {
        val image = element.selectFirst("img") ?: return null
        return listOf("data-src", "src").firstNotNullOfOrNull { key ->
            if (image.attr(key).isBlank()) return@firstNotNullOfOrNull null
            image.absUrl(key).takeIf { it.substringBefore('?') == "$link/0.png" }
        }
    }`}</Code>
                <p><code>firstNotNullOfOrNull</code> 依序嘗試兩個屬性，遇到第一個有效值就停止。先跳過空白，再用 <code>absUrl</code> 解析相對路徑。<code>takeIf</code> 只留下這本書的封面，檢查時忽略查詢參數，回傳時保留它們。真站若用不同圖床，請依實際資料決定驗證規則。</p>
            </details>

            <h4>再測一次舊版書卡</h4>
            <p>重新建置、安裝後，依序改動 <code>book()</code> 裡的圖片標籤。以下以《星空》為例。實際寫進 Kotlin 時保留 <code>$path</code>，這樣每本書都會指向自己的圖片。</p>
            <dl className="roles cases">
                <dt>只給 src</dt><dd>列表和詳情都得到 <code>https://example.invalid/zh/comic/42/0.png</code>。</dd>
                <dt>只給 data-src</dt><dd>原本的舊版書卡也能正確顯示。</dd>
                <dt>兩者都有</dt><dd>分別在圖址後加 <code>?old</code> 和 <code>?new</code>，檢查選到 data-src 的完整圖址。</dd>
                <dt>data-src 是空白或指向外站</dt><dd>跳過它，仍能使用有效的 src。</dd>
                <dt>沒有圖片或兩者都無效</dt><dd>封面為 null，書名和 <code>/comic/42</code> 都保留，其他作品照常顯示。</dd>
            </dl>
            <Checkpoint>把模擬站的 <code>book()</code> 改回原來的 data-src，保留解析器修正。檢查 <code>git diff -- example/zh/htmlexample</code>，確認沒有動到閱讀頁。重建後再開第 2 話，仍應看到三張圖。練習留在本機分支。</Checkpoint>
        </>
    )
}
