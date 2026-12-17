import { lazy, Suspense, useState } from 'react'
import { ArrowUpRight, WrapText } from 'lucide-react'
import { CopyButton, repo } from '../ui'

const Highlight = lazy(() => import('./Highlight'))
const examples = import.meta.glob([
    '../../../example/zh/{htmlexample,restexample}/build.gradle',
    '../../../example/zh/{htmlexample,restexample}/src/**/*.kt',
], { query: '?raw', import: 'default', eager: true })

export function Code({ label = 'PowerShell', language = 'powershell', children, tools }) {
    const [wrap, setWrap] = useState(language === 'powershell')
    const prose = language === 'text'
    return (
        <div className="commands">
            <div>
                <span>{label}</span>
                {tools}
                {!prose &&
                    <button className="circle" aria-label="自動換行" title="自動換行"
                        aria-pressed={wrap} onClick={() => setWrap(!wrap)}><WrapText /></button>}
                <CopyButton label={'複製 ' + label} value={children} />
            </div>
            <pre className={prose ? 'prose' : wrap ? 'wrapped' : ''} tabIndex={0} aria-label={label}>
                {prose || language === 'plain' ? <code>{children}</code> :
                    <Suspense fallback={<code>{children}</code>}>
                        <Highlight language={language} text={children} />
                    </Suspense>}
            </pre>
        </div>
    )
}

// Use the same files that Gradle compiles. If a boundary moves, show the whole file.
function excerpt(source, from, until) {
    if (!from) return source
    const lines = source.split('\n')
    const start = lines.findIndex(line => line.trimStart().startsWith(from))
    const end = until ? lines.findIndex((line, index) => index > start &&
        (until === '}' ? line === '}' : line.trimStart().startsWith(until))) : lines.length
    if (start < 0 || end < 0) return source
    const selected = lines.slice(start, end)
    const indent = Math.min(...selected.filter(line => line.trim()).map(line => line.search(/\S/)))
    return selected.map(line => line.slice(indent)).join('\n').trimEnd()
}

export function Source({ file, rest = false, from, until }) {
    const [expanded, setExpanded] = useState(false)
    const module = rest ? 'restexample' : 'htmlexample'
    const path = 'example/zh/' + module + '/' +
        (file.endsWith('.kt') ? 'src/eu/kanade/tachiyomi/extension/zh/' + module + '/' : '') + file
    const source = examples['../../../' + path]?.replaceAll('\r\n', '\n').trimEnd()
    if (!source) return <p>這份範例已移動，請從 <a href={repo + '/tree/main/example/zh/' + module}>{module}</a> 查看目前的實作。</p>
    const part = excerpt(source, from, until)
    const tools = (
        <>
            {source !== part &&
                <button className="expand" aria-expanded={expanded} onClick={() => setExpanded(!expanded)}>
                    {expanded ? '只看片段' : '整份檔案'}
                </button>}
            <a className="circle" href={repo + '/blob/main/' + path} title={path} aria-label={'到 GitHub 看 ' + file}
                target="_blank" rel="noopener"><ArrowUpRight /></a>
        </>
    )
    return (
        <Code label={file} language={file.endsWith('.kt') ? 'kotlin' : 'groovy'} tools={tools}>
            {expanded ? source : part}
        </Code>
    )
}

export function Build({ module = 'htmlexample' }) {
    const task = ':example:zh:' + module
    return <Code>{'$env:CI = "true"\njava -jar gradle/wrapper/gradle-wrapper.jar ' + task + ':lintKotlin ' + task + ':assembleDebug'}</Code>
}

export function Checkpoint({ children }) {
    return <div className="checkpoint"><strong>動手驗證</strong>{children}</div>
}
