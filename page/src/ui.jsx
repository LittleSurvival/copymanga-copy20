import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Check, Copy, X } from 'lucide-react'

export const repo = 'https://github.com/LittleSurvival/copymanga-copy20'
export const subscription = 'https://raw.githubusercontent.com/LittleSurvival/copymanga-copy20/repo/index.min.json'

export function Dialog({ title, className, onClose, children }) {
    const ref = useRef(null)
    useLayoutEffect(() => {
        const dialog = ref.current
        dialog.showModal()
        return () => dialog.close()
    }, [])

    return createPortal(
        <dialog ref={ref} className={className} aria-label={title}
            onCancel={event => { event.stopPropagation(); onClose() }}
            onClick={event => {
                if (event.target === ref.current) onClose()
            }}>
            <div className="dialog-body">
                <button className="circle close" aria-label="關閉" onClick={onClose}><X /></button>
                {children}
            </div>
        </dialog>,
        document.body,
    )
}

export function CopyButton({ value, label, className = 'circle', children }) {
    const [status, setStatus] = useState('')
    useEffect(() => {
        if (status !== 'copied') return
        const timer = setTimeout(() => setStatus(''), 2000)
        return () => clearTimeout(timer)
    }, [status])

    async function copy() {
        try {
            await navigator.clipboard.writeText(value)
            setStatus('copied')
        } catch {
            setStatus('manual')
        }
    }

    return (
        <>
            <button className={className} aria-label={label} title={value.includes('\n') ? label : value} onClick={copy}>
                {status === 'copied' ? <Check /> : <Copy />}
                {children}
                {status === 'copied' && <span className="copied" role="status">已複製</span>}
            </button>
            {status === 'manual' &&
                <Dialog title="請手動複製" className="manual" onClose={() => setStatus('')}>
                    <h2>請手動複製</h2>
                    <textarea aria-label={label} readOnly autoFocus onFocus={event => event.target.select()}
                        rows={5} value={value} />
                </Dialog>}
        </>
    )
}

export function CopyField({ value, label }) {
    return <div className="address"><code>{value}</code><CopyButton value={value} label={label} /></div>
}
