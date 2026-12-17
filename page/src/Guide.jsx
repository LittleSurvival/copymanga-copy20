import { useState } from 'react'
import { ArrowLeft, ArrowRight, Check, ZoomIn } from 'lucide-react'
import { CopyField, Dialog, subscription } from './ui'

const images = import.meta.glob('../assets/step*.png', { eager: true, import: 'default' })

const chapters = [
    {
        title: '找到擴充套件儲存庫',
        steps: [
            ['0', '在 Mihon 底部點「探索」。'],
            ['1.1', '切換到上方的「擴充套件」。'],
            ['2', '點「擴充套件儲存庫」。已有其他儲存庫時，請從右上角 ⋮ 開啟。'],
        ],
        tip: '已有 TheNano 的讀者可點上方的 3，直接檢查語言設定。',
    },
    {
        title: '新增 TheNano 書庫',
        steps: [
            ['3', '點右下角的「＋ 新增」。'],
            ['4', '複製下方書庫網址，貼到「儲存庫網址」欄位，再點「新增」。'],
            ['5', '看到 TheNano 後，返回擴充套件清單。'],
        ],
        tip: '只加入你信任的第三方書庫。',
    },
    {
        title: '顯示中文書源',
        steps: [
            ['6.1', '在「擴充套件」下拉重新整理。若已看到中文書源，可點上方的 4。'],
            ['6.2', '若看不到中文，點右上角 ⋮。'],
            ['6.3', '選「篩選」。'],
            ['6.4', '開啟「中文」後返回清單。'],
        ],
        tip: '截圖中的版本僅供示範，實際版本請以書源一覽為準。',
    },
    {
        title: '搜尋並安裝擴充套件',
        steps: [
            ['6.5', '點右上角的放大鏡。'],
            ['6.6', '輸入書源名稱，例如「拷貝」。'],
            ['7', '點書源旁的下載箭頭，依 Android 提示安裝。確認來源後，再於 Mihon 信任該套件。'],
        ],
        tip: '也可以從下方書源一覽直接下載 APK。安裝完成後，回到 Mihon 繼續下一步。',
    },
    {
        title: '開啟已安裝的書源',
        steps: [
            ['8', '回到「探索」，切換至「來源」。'],
            ['8.1', '找不到剛安裝的書源時，點右上角的篩選圖示。'],
            ['8.2', '開啟「中文」，並勾選想顯示的書源。'],
            ['9', '回到來源清單，點書源名稱開啟。'],
        ],
        tip: '「擴充套件」負責安裝與更新，「來源」用來找漫畫。',
    },
    {
        title: '設定書源，開始閱讀',
        steps: [
            ['10.1', '如果書源需要登入，從右上角 ⋮ 開啟書源設定。'],
            ['10.2', '例如使用 vomic漫+ 前要先登入。也可以在這裡調整解析度或繁簡轉換。'],
            ['10', '返回書源，從「熱門」、「最新」或放大鏡尋找作品。'],
            ['10.4', '用「篩選」縮小範圍，再點作品選擇章節閱讀。'],
        ],
        tip: '喜歡的作品可以加入書櫃，下次直接從「書櫃」繼續閱讀。',
    },
]

const slides = chapters.flatMap(({ steps }, chapter) =>
    steps.map(([image, caption], step) => ({ chapter, step, image, caption })),
)

export default function Guide({ onClose }) {
    const [position, setPosition] = useState(0)
    const [zoom, setZoom] = useState(false)
    const { chapter, step, image, caption } = slides[position]
    const { title, steps, tip } = chapters[chapter]
    const src = images['../assets/step' + image + '.png']
    const last = position === slides.length - 1

    return (
        <Dialog title="安裝說明書" className="guide" onClose={onClose}>
            <div className="instructions">
                <div className="step-count">
                    {chapters.map((part, index) =>
                        <button key={part.title} aria-label={'第 ' + (index + 1) + ' 章 ' + part.title}
                            aria-current={chapter === index ? 'step' : undefined}
                            onClick={() => setPosition(slides.findIndex(slide => slide.chapter === index))}>
                            {index + 1}
                        </button>
                    )}
                </div>
                <h2 aria-live="polite">{title}</h2>
                <p className="compact-caption" aria-live="polite">{caption}</p>
                <div className="steps" aria-label="點選說明切換截圖">
                    {steps.map(([id, text], index) =>
                        <button key={id} aria-pressed={step === index} onClick={() => setPosition(position - step + index)}>
                            <span>{text}</span>
                        </button>
                    )}
                </div>
                {chapter === 1 && <CopyField value={subscription} label="複製書庫網址" />}
                <p className="tip">{tip}</p>
            </div>
            <button className="screen" aria-label={'放大截圖 · ' + caption} onClick={() => setZoom(true)}>
                <img key={image} src={src} alt={caption} />
                <span><ZoomIn />點圖放大 · 本章 {step + 1} / {steps.length}</span>
            </button>
            {zoom &&
                <Dialog className="zoom" title="放大截圖" onClose={() => setZoom(false)}>
                    <button onClick={() => setZoom(false)} aria-label="縮小截圖"><img src={src} alt={caption} /></button>
                    <p>{caption}</p>
                </Dialog>}
            <div className="pager">
                <button className="button secondary" disabled={position === 0} onClick={() => setPosition(position - 1)}>
                    <ArrowLeft />上一步
                </button>
                <span aria-live="polite">{position + 1} / {slides.length}</span>
                <button className="button primary" onClick={() => last ? onClose() : setPosition(position + 1)}>
                    {last ? <>完成 <Check /></> : <>下一步 <ArrowRight /></>}
                </button>
            </div>
        </Dialog>
    )
}
