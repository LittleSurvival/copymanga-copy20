import { useState } from 'react'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Checkpoint, Code, Source } from './Code'

export function Listing() {
    return (
        <>
            <p className="lead">先讓「熱門」顯示兩本書。接著共用同一個函式做「最新」，只換排序參數。這樣網站改版時，兩個入口只要修一次。</p>
            <h4>第一步，觀察相同的作品如何換位置</h4>
            <p>打開 <code>interceptor/DemoInterceptor.kt</code>。每本書最後兩個數字依序是瀏覽數和更新順序。數字越大，排名越前面。瀏覽數最高的是《星空》，最近更新的卻是《星空下的約定》。</p>
            <Source file="interceptor/DemoInterceptor.kt" from="private val entries" until="override fun intercept" />
            <p>範例一次傳兩本。比較下面三次請求，第二次只換頁，第三次回到第 1 頁並改用更新排序。Mihon 可能預先載入第二頁，因此一次看到四本也要比對順序。</p>
            <Code language="plain" label="GET · 範例中的相對網址">{`/zh/books?sort=views&page=1
/zh/books?sort=views&page=2
/zh/books?sort=updated&page=1`}</Code>
            <h4>第二步，讓 ApiRepo 組出網址</h4>
            <p>在 <code>api/ApiRepo.kt</code> 寫 <code>books()</code>。先用 <code>SITE</code> 和語言得到 <code>https://example.invalid/zh</code>，再加路徑與查詢參數。讓 OkHttp 編碼中文與特殊符號，避免書名中的 &amp; 被當成另一個參數。</p>
            <Source file="api/ApiRepo.kt" from="internal class ApiRepo" until="fun reader(" />
            <p>第一次只傳 <code>page</code> 和 <code>sort</code>。題材預設為 null，關鍵字預設是空字串，所以網址不會多出 <code>genre=</code> 或 <code>q=</code>。</p>

            <h4>第三步，從一張書卡取得三個值</h4>
            <p>第一頁回應的關鍵部分如下。先用眼睛找到作品連結、標題和封面，再寫選擇器。這裡的圖片網址放在 <code>data-src</code>。</p>
            <Code label="第 1 頁 HTML 節錄" language="xml">{`<main id="books">
  <a class="book" href="/zh/comic/42">
    <h3>星空</h3>
    <img data-src="/zh/comic/42/0.png">
  </a>
  <!-- 第二張書卡省略 -->
  <a rel="next" href="?page=2">Next</a>
</main>`}</Code>
            <p>在 <code>HtmlParser.kt</code> 的 <code>card()</code> 用 <code>SManga.create().apply</code> 建立作品。大括號裡可以直接設定這筆作品的欄位。</p>
            <Source file="HtmlParser.kt" from="private fun card(" until="}" />
            <p><code>absUrl</code> 依文件網址把相對連結補齊。先核對它屬於本站的作品路徑，再移除含語言的前綴，最後只存 <code>/comic/42</code>。封面則要完整網址。列表資料還沒有作者與簡介，所以保留 <code>initialized = false</code>。</p>
            <h4>第四步，組回整頁作品</h4>
            <Source file="HtmlParser.kt" from="fun listing(" until="fun details(" />
            <p><code>map</code> 讓每個連結經過一次 <code>card()</code>，<code>distinctBy</code> 保留每個作品網址的第一筆。第二個回傳值取決於「下一頁」連結，不能用「剛好有兩本」猜測。最後一頁也有兩本。</p>
            <p>有 <code>main#books</code> 且沒有書卡，可以代表搜尋沒有命中。連容器都消失時，可能收到登入頁或錯誤頁。這時應中止解析並說明原因，否則讀者會以為站上沒有書。</p>
            <h4>第五步，把兩個入口接起來</h4>
            <Source file="HtmlExample.kt" from="override suspend fun popular" until="override fun filters" />
            <p><code>getHtml()</code> 負責取回文件。把解析留在 <code>HtmlParser</code>，讓 <code>loadBooks()</code> 只做請求和傳遞結果。若真站沒有最新列表，覆寫 <code>supportsLatest = false</code> 並保留必要的 <code>latest()</code> 實作。</p>
            <Checkpoint>熱門第 1 頁是《星空》《海岸來信》，有下一頁。第 2 頁是《星空下的約定》《雲端之城》，到此停止。切到最新，第 1 本要換成《星空下的約定》。</Checkpoint>
        </>
    )
}

// This tiny local simulation follows the four books in the HTML demo.
const books = [
    { id: 42, title: '星空', genre: '17', views: 900, updated: 2 },
    { id: 43, title: '海岸來信', genre: '42', views: 700, updated: 3 },
    { id: 44, title: '星空下的約定', genre: '42', views: 500, updated: 4 },
    { id: 45, title: '雲端之城', genre: '17', views: 300, updated: 1 },
]

function SearchDemo() {
    const [query, setQuery] = useState('星空')
    const [genre, setGenre] = useState('')
    const [sort, setSort] = useState('views')
    const [page, setPage] = useState(1)
    const params = new URLSearchParams({ sort, page })
    if (genre) params.set('genre', genre)
    if (query.trim()) params.set('q', query.trim())
    const matches = books.filter(book => book.title.includes(query.trim()) && (!genre || genre === book.genre))
        .sort((a, b) => b[sort] - a[sort])
    const items = matches.slice((page - 1) * 2, page * 2)
    const hasNext = page * 2 < matches.length

    return (
        <div className="lab">
            <div className="lab-inputs" onChange={() => setPage(1)}>
                <label>書名<input type="search" value={query} onChange={event => setQuery(event.target.value)} placeholder="留空看全部" /></label>
                <label>題材
                    <select value={genre} onChange={event => setGenre(event.target.value)}>
                        <option value="">全部</option>
                        <option value="17">奇幻</option>
                        <option value="42">戀愛</option>
                    </select>
                </label>
                <label>排序
                    <select value={sort} onChange={event => setSort(event.target.value)}>
                        <option value="views">熱門</option>
                        <option value="updated">最新更新</option>
                    </select>
                </label>
            </div>
            <div aria-live="polite">
                <code>GET /zh/books?{params.toString()}</code>
                {items.map(book =>
                    <div className="lab-book" key={book.id}>{book.title} <code>/comic/{book.id}</code></div>
                )}
                {!items.length && <div className="lab-book">沒有符合的作品</div>}
            </div>
            <div className="lab-pager">
                <code>hasNextPage = {String(hasNext)}</code>
                <button className="circle" aria-label="上一頁作品" disabled={page === 1} onClick={() => setPage(page - 1)}><ChevronLeft /></button>
                {page}
                <button className="circle" aria-label="下一頁作品" disabled={!hasNext} onClick={() => setPage(page + 1)}><ChevronRight /></button>
            </div>
        </div>
    )
}

export function Search() {
    return (
        <>
            <p className="lead">搜尋「星空」有兩本。為什麼選了「戀愛」就只剩一本？先在這裡試一次，再把相同規則寫進書源。</p>
            <h4>試著改一個條件</h4>
            <p>下方用四本範例書模擬一般文字搜尋，不會連線。將題材改成「戀愛」，找出新增的參數。再清空書名，切回「全部」，試著翻頁和更改排序。</p>
            <SearchDemo />
            <p>「戀愛」是畫面上的第三個選項，索引是 2，網站實際要的值卻是 <code>42</code>。這和《星空》的作品編號 42 剛好相同，兩個數字代表的東西不同。</p>
            <h4>把選項、文字和網站代碼寫在一起</h4>
            <Source file="Filter.kt" from="private data class Option" />
            <p><code>Filter.Select</code> 用 <code>state</code> 記住讀者選了哪一項。畫面標籤和讀取代碼都來自同一份清單。<code>getOrNull</code> 在舊索引超出範圍時回傳 null，選「全部」就省略題材參數。預設排序則取第一個選項。</p>
            <h4>接到主類別的 search()</h4>
            <Source file="HtmlExample.kt" from="override fun filters" until="override fun mangaPath" />
            <p><code>filters()</code> 建立選單。<code>search()</code> 用型別找選項，不靠它在畫面上的位置。這個範例的網站接受關鍵字、題材、排序和頁碼並用，空白查詢也能做分類瀏覽。真站若分成兩個入口，請分別驗證哪些篩選仍有效。</p>
            <h4>讓貼上的網址也能找到同一本書</h4>
            <p>NanoSource 先檢查網址的協定、主機、連接埠和帳密，再把符合的連結交給 <code>mangaPath()</code>。把它接到 ApiRepo，限制語言與作品路徑。預設只在第 1 頁查詢這本書的詳情。</p>
            <Source file="HtmlExample.kt" from="override fun mangaPath" until="override suspend fun details" />
            <Source file="api/ApiRepo.kt" from="fun mangaPath" until="fun website" />
            <Checkpoint>在 Mihon 搜尋框貼上 <code>https://example.invalid/zh/comic/42</code>，應只看到《星空》。改成 <code>/en/comic/42</code> 或章節網址應無結果。用不存在的書名搜尋也應得到空頁，不能回到熱門清單。</Checkpoint>
        </>
    )
}
