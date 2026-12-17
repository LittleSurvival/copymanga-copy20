import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { ArrowLeft, ArrowRight, ArrowUpRight, ChevronDown, CodeXml, List } from 'lucide-react'
import { CopyButton, repo } from './ui'
import { Setup, Structure } from './tutorial/Start'
import { Listing, Search } from './tutorial/Catalogue'
import { Details, Pages, Rest } from './tutorial/Reader'
import { Practice } from './tutorial/Practice'
import { Collaboration } from './tutorial/Collaboration'
import { Port } from './tutorial/Port'
import { PullRequest } from './tutorial/PullRequest'

const chapters = [
    ['', '跑起第一個範例', '從零開始寫 Mihon 書源', Setup],
    ['/structure', '認識 NanoSource', '一個書源需要哪些檔案？', Structure],
    ['/listing', '熱門、最新與分頁', '把網頁轉成第一份書單', Listing],
    ['/search', '搜尋與篩選', '讓關鍵字和題材一起生效', Search],
    ['/details', '作品詳情與章節', '一次請求，取得詳情和章節', Details],
    ['/pages', '圖片與畫質設定', '讓每一頁按順序出現', Pages],
    ['/rest', 'REST 與 JSON', '網站回傳 JSON 時怎麼寫？', Rest],
    ['/practice', '實作練習', '修好消失的封面', Practice],
    ['/ai', 'AI 協作與 Skill', '用 Skill 帶 AI 一起寫書源', Collaboration],
    ['/port', '接上真實網站', '從離線範例到正式書源', Port],
    ['/pr', '提交 PR', '送出第一個 Pull Request', PullRequest],
].map(([path, name, title, Lesson], i) => ({
    hash: '#contribute' + path, name, title, Lesson, number: String(i + 1).padStart(2, '0'),
}))

function currentChapter() {
    return chapters.findIndex(chapter => chapter.hash === location.hash)
}

function Contents({ index }) {
    return (
        <aside className="chapters" aria-label="書源開發教程">
            <div className="chapter-list">
                <div><List />教學目錄</div>
                {chapters.map(({ hash, name, number }, i) =>
                    <a key={hash} href={hash} aria-current={i === index ? 'page' : undefined}>
                        <span>{number}</span>{name}
                    </a>,
                )}
            </div>
            <label className="chapter-picker">
                <List />
                <select aria-label="選擇教學章節" value={chapters[index].hash} onChange={event => { location.hash = event.target.value }}>
                    {chapters.map(({ hash, name, number }) =>
                        <option key={hash} value={hash}>{number}　{name}</option>,
                    )}
                </select>
                <ChevronDown />
            </label>
        </aside>
    )
}

function ChapterLinks({ index }) {
    const prev = chapters[index - 1]
    const next = chapters[index + 1]
    return (
        <div className="chapter-links">
            {prev && <a href={prev.hash}><ArrowLeft /><span><small>上一章</small>{prev.name}</span></a>}
            {next && <a href={next.hash}><span><small>下一章</small>{next.name}</span><ArrowRight /></a>}
        </div>
    )
}

export default function Contribute() {
    const [index, setIndex] = useState(() => Math.max(currentChapter(), 0))
    const section = useRef(null)
    const heading = useRef(null)
    const { hash, number, title, Lesson } = chapters[index]

    useEffect(() => {
        function onHash() {
            const target = currentChapter()
            if (target >= 0) setIndex(target)
        }
        window.addEventListener('hashchange', onHash)
        return () => window.removeEventListener('hashchange', onHash)
    }, [])

    useLayoutEffect(() => {
        if (location.hash !== hash) return
        section.current.scrollIntoView({ behavior: 'instant' })
        heading.current.focus({ preventScroll: true })
    }, [hash])

    return (
        <section ref={section} id="contribute" className="wrap block" aria-labelledby="dev-title">
            <div className="section-head">
                <h2 id="dev-title"><CodeXml />參與貢獻</h2>
                <a href={repo + '/blob/main/skills/tachiyomi-extension/SKILL.md'}>開發 Skill <ArrowUpRight /></a>
            </div>
            <div className="dev">
                <Contents index={index} />
                <article key={hash} className="lesson" aria-labelledby="lesson-title">
                    <div className="chapter-meta">
                        書源開發教程　{number} / {chapters.length}
                        <CopyButton label="複製本章連結" value={new URL(hash, location.href).href} />
                    </div>
                    <h3 ref={heading} tabIndex={-1} id="lesson-title">{title}</h3>
                    <Lesson />
                    <ChapterLinks index={index} />
                </article>
            </div>
        </section>
    )
}
