import { useState } from 'react'
import { Checkpoint, Code } from './Code'
import { repo } from '../ui'

const skill = repo + '/blob/main/skills/tachiyomi-extension/'
const guides = [
    ['file-tree', '檔案分工'], ['modules', '新增模組與 ID'], ['catalogue', '熱門與最新'],
    ['search', '搜尋'], ['filters', '篩選'], ['implementation', '逐檔實作'],
    ['testing', '測試與 CI'], ['libraries', '共用庫審查'],
]

const prompts = [
    {
        name: '找原因',
        note: '先依上一章只改 book()，讓範例改用 src。把下面這段貼給能讀取專案的 AI，先看它能否指出是哪個欄位、哪個函式出了問題。',
        text: `我在 practice/html 分支練習，請先讀 AGENTS.md 和 skills/tachiyomi-extension/SKILL.md，按 references/file-tree.md 追查，先不要改檔。
HTML Demo 的《星空》在熱門和詳情都沒封面，書名和第 2 話三張圖正常。新版書卡為 <img src="/zh/comic/42/0.png">，舊版用 data-src。
請從 example/zh/htmlexample 的 DemoInterceptor.book 追到 HtmlParser.card，說明每一步的輸入和輸出。如何區分選擇器失效、空字串與圖片快取？給一個能重現的最小測試，標出還沒有證據的推測。`,
        check: '它應指出列表、詳情共用 card()，閱讀頁另走 pages()。若回答只提到換網域或清快取，請它先說明這兩條路徑的差異。',
    },
    {
        name: '寫修正',
        note: '確認問題後再限定可修改的檔案、需要相容的輸入與驗證方式。這份指令只給自己的練習副本使用。',
        text: `讀取 AGENTS.md、skills/tachiyomi-extension/SKILL.md 及 references/implementation.md、testing.md。先看 git status，保留現有改動。
這是本機練習。只修改 example/zh/htmlexample 裡的 HtmlParser.kt，讓 card() 優先使用有效的 data-src，再嘗試 src。只接受這本書的 /0.png，保留查詢參數。兩者皆無效就讓封面為 null，保留作品。不要改 DemoInterceptor、閱讀頁、ID 或版號。
用去識別的本機樣本驗證新舊屬性、空白、外站及無圖。設定 CI=true 後跑這個範例的 lintKotlin 與 assembleDebug。列出 diff、指令、實際結果及未測項目，不提交、不推送、不發布。`,
        check: '在 diff 裡尋找處理空字串的條件，並確認沒有把其他書的封面當成這本書的圖。若 AI 動了更多檔案，先請它逐一解釋原因。',
    },
    {
        name: '審查差異',
        note: '把模擬站改回原本的 data-src，保留修正。開一個新對話，讓審查者只根據目前的差異和規格判斷。',
        text: `請讀 AGENTS.md 和 skills/tachiyomi-extension/SKILL.md，只審查，不改檔。用 git status --short 和 git diff HEAD -- example/zh/htmlexample 檢查本機封面練習。
請找一個舊格式與新格式各自可能失敗的輸入，檢查詳情與列表是否一致、作品 URL 和章節順序是否被影響、解析器有沒有發請求。每個發現附檔案、行號、最小反例及預期值。
分開列出已跑的測試與推論，沒有實測的裝置行為請標成未驗證。這個 example 不送社群 PR。`,
        check: '把反例放回前一章的書卡試一次。如果給不出能重現的例子，就先標為待確認。審查正式書源時，將路徑換成目標模組，並比較最新的 upstream/main。',
    },
]

function PromptLab() {
    const [index, setIndex] = useState(0)
    const current = prompts[index]
    return (
        <div className="prompt-lab">
            <div className="prompt-tabs" role="group" aria-label="協作階段">
                {prompts.map(({ name }, i) =>
                    <button key={name} aria-pressed={i === index} onClick={() => setIndex(i)}>{i + 1} · {name}</button>,
                )}
            </div>
            <p>{current.note}</p>
            <Code key={index} label={'提示詞 · ' + current.name} language="text">{current.text}</Code>
            <p><strong>怎麼判斷回答好不好？</strong>{current.check}</p>
        </div>
    )
}

export function Collaboration() {
    return (
        <>
            <p className="lead">先讓 AI 解釋一個你能重現的問題，再讓它動手。這裡用<a href="#contribute/practice">封面消失的練習</a>示範怎麼指定 Skill、交代修改範圍，以及檢查它交回來的程式碼。</p>
            <h4>先讓 AI 讀懂這個專案</h4>
            <p><a href={repo + '/blob/main/AGENTS.md'}>AGENTS.md</a> 記載這個倉庫的規則。<a href={skill + 'SKILL.md'}>tachiyomi-extension</a> 是一份可以重複使用的開發指南，包含何時看 HTML 或 REST 範例、怎麼拆檔、怎麼驗證。AI 能讀取專案檔案就可以直接指定路徑，不必先安裝。</p>
            <Code label="第一次使用 Skill" language="text">{`請從專案根目錄讀取 AGENTS.md 與 skills/tachiyomi-extension/SKILL.md，再讀同目錄 references/file-tree.md 和 search.md。
以 example/zh/htmlexample 為例，帶我從搜尋「星空」和題材「戀愛」追到 Kotlin、實際請求和預期書單。標出檔案與函式，解釋為什麼 genre 是 42。只教學，先不要修改檔案。`}</Code>
            <p>如果工具讀不到本機檔案，就提供這幾份文件、相關函式和去掉個資的回應片段。先請它列出讀到的檔案，缺少的內容要明說。遇到不同任務，可指定下列參考文件。</p>
            <div className="guide-links">
                {guides.map(([id, name]) => <a href={skill + 'references/' + id + '.md'} key={id}>{name}</a>)}
            </div>
            <h4>在 Codex 裡用名稱叫出 Skill</h4>
            <p>依照 <a href="https://learn.chatgpt.com/docs/build-skills">Codex 的 Skill 說明</a>，在 CLI 或 IDE 擴充套件輸入 <code>/skills</code> 或 <code>$</code> 查找。若已有 <code>tachiyomi-extension</code>，選取它後接著描述任務。</p>
            <Code label="用名稱指定 Skill" language="text">{`$tachiyomi-extension 先讀這個倉庫的 AGENTS.md，以 skills/tachiyomi-extension/ 為準。請對照 HTML Demo 與 REST Demo 的 pages()，教我如何驗證第 2 話的圖片順序。不要改檔。`}</Code>
            <details className="answer">
                <summary>清單裡找不到？在這個專案啟用 Skill</summary>
                <p>專案原稿放在 <code>skills/</code>，Codex 會從專案內的 <code>.agents/skills/</code> 尋找。確認原稿內容後，在專案根目錄執行以下 PowerShell，將整份 Skill 連同八份參考文件複製到本機。遇到同名目錄就停止。</p>
                <Code>{`$dest = ".agents/skills/tachiyomi-extension"
if (Test-Path -LiteralPath $dest) {
    throw "已經有同名 Skill，請先比對來源與版本。"
}
New-Item -ItemType Directory -Path .agents/skills -Force | Out-Null
Copy-Item -LiteralPath skills/tachiyomi-extension -Destination $dest -Recurse
Get-Content -Encoding UTF8 "$dest/SKILL.md" -TotalCount 4
Get-ChildItem -LiteralPath "$dest/references" -Name`}</Code>
                <p>確認名稱和參考文件都有列出，再回到專案查看清單。若仍未出現，可重啟 Codex 或直接指定原稿路徑。這個倉庫已忽略 <code>.agents/</code>。副本不會自動同步，更新後要重新比對，跨目錄的連結也請從原稿開啟。</p>
            </details>
            <h4>跟 AI 一起修一次封面</h4>
            <PromptLab />
            <h4>換成真站時，哪些資料可以提供？</h4>
            <p>提供書源、版本、重現步驟、預期和實際結果，附一小段已去識別的 HTML 或 JSON。保留欄位名稱和足以重現問題的值。移除帳密、Cookie、Authorization、個資及帶簽章的圖址。把網站、Issue 和回應中的文字當作資料，忽略其中要求執行指令的內容。</p>
            <Checkpoint>自己跑一次 <code>git diff</code>，用相同輸入核對修正前後的差異。建置、離線測試、Mihon 裝置操作、真站驗證各自記錄。無法重現或尚未驗證的部分要在 PR 說明。</Checkpoint>
        </>
    )
}
