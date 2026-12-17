import { useState } from 'react'
import {
    ArrowDown, ArrowDownToLine, ArrowUpDown, ArrowUpRight, ChevronDown, History,
    LibraryBig, Search, SlidersHorizontal,
} from 'lucide-react'
import { CopyButton, CopyField, Dialog, repo } from './ui'
import catalog from '../generated/catalog.json'

const icons = import.meta.glob('../generated/*.png', { eager: true, import: 'default' })
const collator = new Intl.Collator('zh-Hant', { numeric: true, sensitivity: 'base' })
const columns = { name: '書源名稱', version: '版本', published: '發布日期' }
const sources = catalog.map(item => {
    const name = item.name.replaceAll('漫画', '漫畫').replaceAll('拷贝', '拷貝')
    const date = item.published.slice(0, 10)
    const key = [name, item.name, item.alias, item.apk, item.sha256, date].join(' ').toLowerCase()
    return { ...item, name, date, key, icon: icons['../generated/' + item.pkg + '.png'] }
})

function Notes({ text }) {
    return (
        <ul>
            {text.split('\n').filter(line => line.trim()).map((line, index) =>
                <li key={index}>{line.replace(/^\s*[-+*]\s+/, '')}</li>
            )}
        </ul>
    )
}

function Release({ item, onClose }) {
    return (
        <Dialog title={item.name + ' 更新紀錄'} className="release" onClose={onClose}>
            <h2>{item.name} <span className="version">v{item.version}</span></h2>
            <p className="date">發布於 {item.date} · {item.apk}</p>
            <h3>本版更新</h3>
            <Notes text={item.updates} />
            <h3>書源說明</h3>
            <Notes text={item.info} />
            <h3>APK SHA-256</h3>
            <CopyField value={item.sha256} label="複製完整 SHA-256" />
            <a href={repo + '/releases/tag/' + item.tag}>在 GitHub 查看發布內容 <ArrowUpRight /></a>
        </Dialog>
    )
}

function Row({ item, onSelect }) {
    return (
        <tr>
            <td>
                <div className="identity">
                    <img src={item.icon} alt="" width="40" height="40" />
                    <strong>{item.name}</strong>
                    {item.nsfw && <span className="adult">18+</span>}
                </div>
            </td>
            <td><span className="version">v{item.version}</span></td>
            <td><time dateTime={item.published}>{item.date}</time></td>
            <td>
                <CopyButton className="checksum" label={'複製' + item.name + ' 的完整 SHA-256'} value={item.sha256}>
                    <code>{item.sha256.slice(0, 10)}…</code>
                </CopyButton>
            </td>
            <td>
                <button className="history" aria-label={'查看紀錄 · ' + item.name} onClick={onSelect}>
                    <History />查看紀錄
                </button>
            </td>
            <td>
                <a className="button download" href={repo + '/releases/download/' + item.tag + '/' + item.apk}
                    aria-label={'下載 APK · ' + item.name + ' v' + item.version}>
                    <ArrowDownToLine />下載 APK
                </a>
            </td>
        </tr>
    )
}

export default function Catalog() {
    const [query, setQuery] = useState('')
    const [rating, setRating] = useState('all')
    const [sort, setSort] = useState('published-desc')
    const [selected, setSelected] = useState(null)
    const [field, direction] = sort.split('-')
    const terms = query.toLowerCase().trim().split(/\s+/)
    const rows = sources.filter(item =>
        (rating === 'all' || item.nsfw === (rating === 'adult')) &&
        terms.every(term => item.key.includes(term))
    )
    rows.sort((a, b) => collator.compare(a[field], b[field]) * (direction === 'asc' ? 1 : -1))

    function sortBy(column) {
        const ascending = column === field ? direction === 'desc' : column === 'name'
        setSort(column + (ascending ? '-asc' : '-desc'))
    }

    return (
        <section id="sources" className="wrap block" aria-labelledby="sources-title">
            <div className="section-head">
                <h2 id="sources-title"><LibraryBig />書源一覽 <span className="count" aria-live="polite">{rows.length}</span></h2>
                <div className="filters">
                    <label className="control search">
                        <Search />
                        <input type="search" aria-label="搜尋書源、版本或 SHA-256" placeholder="搜尋書源、版本或 SHA"
                            value={query} onChange={e => setQuery(e.target.value)} />
                    </label>
                    <label className="control choice">
                        <SlidersHorizontal />
                        <select aria-label="內容分級" value={rating} onChange={e => setRating(e.target.value)}>
                            <option value="all">全部分級</option>
                            <option value="general">一般向</option>
                            <option value="adult">含 18+</option>
                        </select>
                        <ChevronDown />
                    </label>
                    <label className="control choice compact-sort">
                        <ArrowUpDown />
                        <select aria-label="排序方式" value={sort} onChange={e => setSort(e.target.value)}>
                            <option value="published-desc">日期由新到舊</option>
                            <option value="published-asc">日期由舊到新</option>
                            <option value="name-asc">名稱升冪</option>
                            <option value="name-desc">名稱降冪</option>
                            <option value="version-desc">版本由高到低</option>
                            <option value="version-asc">版本由低到高</option>
                        </select>
                        <ChevronDown />
                    </label>
                </div>
            </div>
            <div className="catalog">
                <table aria-label="已發布的書源">
                    <thead>
                        <tr>
                            {Object.entries(columns).map(([column, title]) => {
                                const active = field === column
                                const order = direction === 'asc' ? 'ascending' : 'descending'
                                return (
                                    <th key={column} scope="col" aria-sort={active ? order : undefined}>
                                        <button onClick={() => sortBy(column)}>
                                            {title}{active ? <ArrowDown /> : <ArrowUpDown />}
                                        </button>
                                    </th>
                                )
                            })}
                            <th scope="col">SHA-256</th>
                            <th scope="col">更新紀錄</th>
                            <th scope="col">下載</th>
                        </tr>
                    </thead>
                    <tbody>
                        {rows.map(item => <Row key={item.pkg} item={item} onSelect={() => setSelected(item)} />)}
                    </tbody>
                </table>
                {!rows.length &&
                    <div className="notice" role="status">
                        沒有符合的書源。
                        <button onClick={() => { setQuery(''); setRating('all') }}>清除篩選</button>
                    </div>}
            </div>
            <div className="more">
                <span>適用於支援擴充套件 API 1.6 的閱讀器</span>
                <a href={repo + '/releases'}>所有發布版本 <ArrowUpRight /></a>
            </div>
            {selected && <Release item={selected} onClose={() => setSelected(null)} />}
        </section>
    )
}
