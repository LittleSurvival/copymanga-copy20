import { useEffect, useState } from 'react'
import { ArrowUpRight, BookOpen, Moon, Sparkle, Star, Sun } from 'lucide-react'
import { CopyButton, repo, subscription } from './ui'
import Catalog from './Catalog'
import Guide from './Guide'
import Contribute from './Contribute'
import logo from '../logo.svg'
import sources from '../assets/step8.png'
import comics from '../assets/step10.png'

const sections = { start: '快速開始', sources: '書源一覽', contribute: '參與貢獻' }

function Header() {
    const [active, setActive] = useState('start')
    const [light, setLight] = useState(document.documentElement.dataset.theme === 'light')

    useEffect(() => {
        const blocks = Object.keys(sections).map(id => document.getElementById(id))
        function highlight() {
            const atEnd = window.scrollY + innerHeight >= document.documentElement.scrollHeight - 2
            const current = blocks.findLast(block => block.getBoundingClientRect().top < innerHeight * 0.35)
            setActive(atEnd ? blocks.at(-1).id : current?.id || 'start')
        }
        highlight()
        window.addEventListener('scroll', highlight, { passive: true })
        window.addEventListener('resize', highlight)
        return () => {
            window.removeEventListener('scroll', highlight)
            window.removeEventListener('resize', highlight)
        }
    }, [])

    function toggleTheme() {
        const next = light ? 'dark' : 'light'
        document.documentElement.dataset.theme = next
        setLight(!light)
        try {
            localStorage.setItem('thenano-theme', next)
        } catch {}
    }

    return (
        <header>
            <div className="wrap bar">
                <a className="brand" href="#start"><img src={logo} alt="" width="36" height="36" />TheNano</a>
                <nav aria-label="主要導覽">
                    {Object.entries(sections).map(([id, name]) =>
                        <a key={id} href={'#' + id} aria-current={active === id ? 'location' : undefined}>{name}</a>
                    )}
                </nav>
                <div className="tools">
                    <button className="circle" aria-label={light ? '切換深色主題' : '切換淺色主題'} onClick={toggleTheme}>
                        {light ? <Moon /> : <Sun />}
                    </button>
                    <a className="star button" href={repo} target="_blank" rel="noopener">
                        <svg aria-hidden="true" viewBox="0 0 24 24"><path stroke="none" fill="currentColor" d="M12 .8A11.5 11.5 0 0 0 8.36 23.2c.57.1.78-.25.78-.55v-2.16c-3.2.69-3.87-1.36-3.87-1.36-.53-1.33-1.28-1.69-1.28-1.69-1.05-.71.08-.7.08-.7 1.16.08 1.76 1.18 1.76 1.18 1.03 1.76 2.7 1.25 3.36.96.1-.74.4-1.25.73-1.53-2.55-.29-5.23-1.27-5.23-5.68 0-1.26.45-2.28 1.18-3.09-.12-.29-.51-1.46.11-3.04 0 0 .96-.31 3.16 1.18a11 11 0 0 1 5.76 0c2.2-1.49 3.16-1.18 3.16-1.18.62 1.58.23 2.75.11 3.04.73.81 1.18 1.83 1.18 3.09 0 4.42-2.69 5.38-5.25 5.66.42.36.78 1.06.78 2.14v3.18c0 .31.21.66.79.55A11.5 11.5 0 0 0 12 .8Z"/></svg>
                        拜託打顆星星吧<Star />
                    </a>
                </div>
            </div>
        </header>
    )
}

function Start() {
    const [guide, setGuide] = useState(location.hash === '#guide')
    useEffect(() => {
        function onHash() {
            setGuide(location.hash === '#guide')
        }
        window.addEventListener('hashchange', onHash)
        const target = location.hash.slice(1)
        if (Object.hasOwn(sections, target)) document.getElementById(target).scrollIntoView({ behavior: 'instant' })
        return () => window.removeEventListener('hashchange', onHash)
    }, [])

    function closeGuide() {
        history.replaceState(null, '', '#start')
        setGuide(false)
    }

    return (
        <section id="start" aria-labelledby="headline">
            <div className="wrap hero">
                <div className="intro">
                    <div className="eyebrow">MIHON EXTENSIONS</div>
                    <h1 id="headline">中文漫畫<span>書源</span></h1>
                    <p>將 TheNano 加入 Mihon，<span>從「探索」安裝喜歡的書源。</span></p>
                    <div className="actions">
                        <CopyButton className="button primary" label="複製書庫網址" value={subscription}>複製書庫網址</CopyButton>
                        <a className="button secondary" href="#guide" aria-haspopup="dialog"><BookOpen />點我看說明書</a>
                    </div>
                </div>
                <div className="preview" aria-hidden="true">
                    <div className="orbit" />
                    <Sparkle className="spark first" /><Sparkle className="spark second" /><Sparkle className="spark third" />
                    <div className="phone back"><img src={sources} alt="" /></div>
                    <div className="phone front"><img src={comics} alt="" fetchPriority="high" /></div>
                </div>
            </div>
            {guide && <Guide onClose={closeGuide} />}
        </section>
    )
}

function Footer() {
    return (
        <footer>
            <div className="wrap">
                <span>TheNano · 社群維護的第三方書源</span>
                <div>
                    <a href="https://t.me/+ZOWwLAnYYvhlYzA9">Telegram</a>
                    <a href="https://discord.gg/kE2VAZk2pd">Discord</a>
                    <a href="https://qm.qq.com/q/uPGMxTrBIe">QQ 群</a>
                    <a href={repo + '/issues'}>回報問題 <ArrowUpRight /></a>
                </div>
            </div>
        </footer>
    )
}

export default function App() {
    return (
        <>
            <Header />
            <main>
                <Start />
                <Catalog />
                <Contribute />
            </main>
            <Footer />
        </>
    )
}
