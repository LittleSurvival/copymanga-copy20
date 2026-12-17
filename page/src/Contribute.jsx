import { useState } from 'react'
import { ArrowUpRight, CodeXml } from 'lucide-react'
import { CopyButton, repo } from './ui'

const tree = repo + '/tree/main'
const blob = repo + '/blob/main'
const references = blob + '/skills/tachiyomi-extension/references'
const example = blob + '/example/zh'

function Commands({ children }) {
    return (
        <div className="commands">
            <div>PowerShell <CopyButton label="複製指令" value={children} /></div>
            <pre tabIndex={0}><code>{children}</code></pre>
        </div>
    )
}

function Setup() {
    return (
        <>
            <h3>用離線範例熟悉 Mihon</h3>
            <p>先 <a href={repo + '/fork'}>Fork 專案</a>，把自己的副本 clone 到電腦。安裝 JDK 17 和 Android SDK，在專案根目錄開啟 PowerShell，建置 <a href={tree + '/example/zh/htmlexample'}>HTML Demo</a>。</p>
            <Commands>{`$env:CI = "true"
java -jar gradle/wrapper/gradle-wrapper.jar :example:zh:htmlexample:lintKotlin :example:zh:htmlexample:assembleDebug`}</Commands>
            <p>在 <code>example/zh/htmlexample/</code> 的 <code>build/outputs/apk/debug/</code> 找到 APK，裝到測試裝置。開啟 Mihon 的「HTML Demo」，搜尋「星空」應看到兩本，再篩選「戀愛」就只剩《星空下的約定》。</p>
            <a href={references + '/testing.md'}>查看安裝步驟和預期結果 <ArrowUpRight /></a>
        </>
    )
}

function Architecture() {
    return (
        <>
            <h3>從「熱門」追一趟請求</h3>
            <p><a href={blob + '/core/src/main/kotlin/nanosource/NanoSource.kt'}>NanoSource</a> 把 Mihon 的請求交給書源。打開 <a href={example + '/htmlexample/src/eu/kanade/tachiyomi/extension/zh/htmlexample/HtmlExample.kt'}>HtmlExample.kt</a>，從 <code>popular()</code> 依序看這三個地方。</p>
            <ol>
                <li><code>api/ApiRepo.kt</code> 的 <code>books()</code> 組合頁碼和排序參數，產生網址。</li>
                <li><code>loadBooks()</code> 用 <code>getHtml()</code> 取得頁面，再交給 <code>HtmlParser.listing()</code> 解析書名、封面和下一頁。</li>
                <li>點開作品時，<code>details()</code> 和 <code>chapters()</code> 可以共用同一份 HTML。選擇章節後，<code>pages()</code> 回傳依閱讀順序排列的圖片。</li>
            </ol>
            <p>若網站回傳 JSON，對照 <a href={tree + '/example/zh/restexample'}>REST 範例</a>，看看 <code>api/dto/</code> 如何將資料轉成 Mihon 的作品、章節與頁面。</p>
            <a href={references + '/file-tree.md'}>對照檔案分工 <ArrowUpRight /></a>
        </>
    )
}

function Practice() {
    return (
        <>
            <h3>練習找出漫畫頁序錯亂的原因</h3>
            <p>試著建置中文 REST 範例，打開《星空》第 2 話。這個範例刻意讓伺服器倒序回傳圖片，閱讀時卻是正序，為什麼？</p>
            <Commands>{`$env:CI = "true"
java -jar gradle/wrapper/gradle-wrapper.jar :example:zh:restexample:lintKotlin :example:zh:restexample:assembleDebug`}</Commands>
            <p>打開 <a href={example + '/restexample/src/eu/kanade/tachiyomi/extension/zh/restexample/api/dto/ChapterContent.kt'}>ChapterContent.kt</a>。在本機拿掉 <code>sortedBy</code>，重建安裝後避開快取重讀。核對圖片上的頁碼，再還原範例。</p>
            <p>修改現有書源時，在 <a href={tree + '/src/zh'}>src/zh/</a> 找到對應模組，保留已發布的 ID、網址和設定鍵。若要新增書源，換上自己的 ID、圖示和網址，移除 <code>DemoInterceptor</code>，再到真站驗證。</p>
            <a href={references + '/modules.md'}>建立新模組 <ArrowUpRight /></a>
        </>
    )
}

function PullRequest() {
    return (
        <>
            <h3>讓審查者能重現你的修正</h3>
            <p>先同步原倉庫的 main，將改動加入暫存區。準備 Python 3.11 以上，在 PowerShell 執行下列指令。將 <code>upstream/main</code> 換成原倉庫的遠端分支，<code>copymanga</code> 換成實際修改的模組。</p>
            <Commands>{`$env:CI = "true"
python .github/scripts/check_structure.py --base upstream/main
java -jar gradle/wrapper/gradle-wrapper.jar :src:zh:copymanga:lintKotlin :src:zh:copymanga:assembleDebug`}</Commands>
            <p>PR 僅可改動 <code>src/</code>、<code>core/</code> 和 <code>lib/</code>。測試與樣本留在本機，請勿提交登入資料。把分支推到自己的 Fork，說明原本的問題、修正和已測試或尚未驗證的情境。</p>
            <a href={repo + '/compare'}>建立 Pull Request <ArrowUpRight /></a>
        </>
    )
}

const lessons = [
    ['跑起第一個範例', Setup],
    ['讀懂書源架構', Architecture],
    ['動手修改書源', Practice],
    ['送出 Pull Request', PullRequest],
]

export default function Contribute() {
    const [current, setCurrent] = useState(0)
    const Lesson = lessons[current][1]
    return (
        <section id="contribute" className="wrap block" aria-labelledby="dev-title">
            <div className="section-head">
                <h2 id="dev-title"><CodeXml />參與貢獻</h2>
                <a href={tree + '/skills/tachiyomi-extension'}>開發指南 <ArrowUpRight /></a>
            </div>
            <div className="dev">
                <div className="chapters" role="group" aria-label="貢獻教學">
                    {lessons.map(([name], index) =>
                        <button key={name} aria-controls="lesson" aria-pressed={current === index}
                            onClick={() => setCurrent(index)}>
                            <span>0{index + 1}</span>{name}
                        </button>
                    )}
                </div>
                <div key={current} className="lesson" id="lesson"><Lesson /></div>
            </div>
        </section>
    )
}
