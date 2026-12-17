import { ArrowUpRight } from 'lucide-react'
import { Checkpoint, Code } from './Code'
import { Branch } from './Port'
import { repo } from '../ui'

export function PullRequest() {
    return (
        <>
            <p className="lead">Pull Request（PR）是把自己分支上的修改交給原專案審查。讓審查者能用同一部作品、相同設定重現問題，知道你改了什麼、如何驗證，還有哪些限制。</p>

            <h4>先確認你在哪個分支</h4>
            <Branch />
            <p>第一次貢獻可以從<a href={repo + '/issues'}>現有 Issue</a> 選一個能重現的問題。先記下修正前的操作和結果，改完再用相同方法重測。下方用 <code>copymanga</code> 示範路徑和指令，請換成你實際修改的書源和內容。</p>

            <h4>哪些檔案可以送審？</h4>
            <p>這個專案的社群 PR 只接受 <code>src/</code>、<code>core/</code>、<code>lib/</code>。可以跨模組，搬移或改名時新舊路徑都要符合。不要帶入根目錄設定、<code>example/</code> 練習、網站、Skill、測試或樣本，也不要為了測試新增 Gradle 相依或測試目錄設定。</p>
            <p>單站邏輯留在自己的模組。要抽共用庫，先找出真正需要它的書源。改到 <code>lib/</code> 或 <code>core/</code> 時按<a href={repo + '/blob/main/skills/tachiyomi-extension/references/libraries.md'}>共用庫審查流程</a>列出受影響的書源、相容性、授權和驗證結果。</p>
            <p>保留已發布的套件名、ID、語言、作品與章節識別、設定鍵及既有更新紀錄。新模組的 <code>extVersionCode</code> 從 1 起算。修現有來源時保留版號，維護者確認發布後才會調整。</p>

            <h4>先挑出要提交的修改</h4>
            <Code>{`git status --short --branch
git diff -- src/zh/copymanga
git add -p -- src/zh/copymanga
git diff --cached --stat
git diff --cached`}</Code>
            <p><code>git add -p</code> 逐段詢問，按 <code>y</code> 選取、<code>n</code> 略過。新檔要另外用 <code>git add -- 完整相對路徑</code> 逐一加入。若選錯，用 <code>git restore --staged -- 完整相對路徑</code> 取消暫存，工作區的修改會保留。檢查有沒有帳密、Cookie、簽章網址和無關檔案。</p>

            <h4>重現 GitHub 的檢查</h4>
            <Code>{`git fetch upstream main
git diff --name-status --no-renames upstream/main
git diff --check upstream/main
python .github/scripts/check_structure.py --base upstream/main
$env:CI = "true"
java -jar gradle/wrapper/gradle-wrapper.jar :src:zh:copymanga:lintKotlin :src:zh:copymanga:assembleDebug`}</Code>
            <p>若 main 已前進，先把最新變更整合到工作分支並解決衝突，再重跑檢查。<code>--base</code> 會檢查檔案範圍。省略它會漏掉這一項。每個改過的模組都要跑格式、建置和適用的既有測試。看到格式錯誤時，按檔名與行號修正，再檢查差異、重新暫存。</p>
            <details className="answer">
                <summary>執行所有書源與四個範例的建置檢查</summary>
                <Code>{`$env:CI = "true"
java -jar gradle/wrapper/gradle-wrapper.jar --console=plain --continue lintKotlin assembleDebug`}</Code>
                <p>這會花比較久。改共用程式時別漏掉其他呼叫端。若已安裝 actionlint，可再跑 <code>actionlint -oneline</code> 檢查工作流程。</p>
            </details>
            <h4>在 Mihon 重做一次原本失敗的動作</h4>
            <p>從 <code>src/zh/copymanga/build/outputs/apk/debug/</code> 安裝本次建置的 APK。使用獨立測試裝置或模擬器，核對語言、來源設定、登入狀態和版本，再和網站比較。</p>
            <ul>
                <li>熱門、最新、文字與篩選搜尋，包含翻頁、末頁和沒有結果。</li>
                <li>同一作品從不同入口進入時的詳情、章節順序、同名章節與原收藏。</li>
                <li>打開一話核對第一、中間與最後一張圖。改設定後重新開啟，確認有保存且請求也改變。</li>
            </ul>

            <h4>推到自己的 Fork</h4>
            <Code>{`git status --short --branch
git diff --cached --check
git diff --cached
git remote -v`}</Code>
            <p>確認暫存區只有這次要交的修改，工作分支正確，且 <code>origin</code> 是自己的 Fork。提交訊息寫出書源名稱與使用者能感受到的修正。</p>
            <Code>{`git commit -m "修正拷貝漫畫搜尋結果未顯示封面的問題"
git push -u origin HEAD`}</Code>
            <p>開啟<a href={repo + '/compare'}>比較分支頁面 <ArrowUpRight /></a>，選「compare across forks」。左邊 base repository 設為 <code>LittleSurvival/copymanga-copy20</code> 的 <code>main</code>，右邊 head repository 選自己的 Fork 和剛推上的分支。查看 Files changed，確認範圍後按 Create pull request。</p>
            <Code label="PR 說明範本" language="text">{`## 問題與重現方式
- 書源、版本、閱讀器與相關設定
- 作品及操作步驟
- 預期結果、實際結果、真站對照

## 修改
- 原因和修改的檔案
- 對舊收藏、設定與其他書源的影響

## 驗證
- 結構檢查、lintKotlin、assembleDebug 的結果
- 本機樣本與既有測試的結果
- 測試裝置、真站、修正前後的結果
- 未驗證的項目、原因和風險`}</Code>
            <p>請用實際結果填寫，若解決了現有 Issue，可以在說明加上 <code>Closes #編號</code>。附圖前遮掉個人資訊。</p>

            <h4>送出後看這三項結果</h4>
            <dl className="roles">
                <dt>Architecture and workflows</dt><dd>檢查目錄、ID、changelog 和工作流程。先修這一項，Android 檢查才會接著執行。</dd>
                <dt>Android build and Kotlin formatting</dt><dd>檢查正式書源和四個範例。從失敗任務的模組、檔案與行號開始查。</dd>
                <dt>PR file scope</dt><dd>另一個流程依 main 的規則核對所有檔案。若有路徑超出範圍，檢查整份 PR，包含改名前的檔案。</dd>
            </dl>
            <Checkpoint>若審查者要求修正，在原分支修改、重新驗證和提交，再執行 <code>git push</code>。原 PR 會自動更新。確認三項都通過，並在討論裡補上新的測試結果。合併後的正式發布由維護者處理。</Checkpoint>
        </>
    )
}
