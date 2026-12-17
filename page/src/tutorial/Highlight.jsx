import { memo } from 'react'
import hljs from 'highlight.js/lib/core'
import groovy from 'highlight.js/lib/languages/groovy'
import kotlin from 'highlight.js/lib/languages/kotlin'
import powershell from 'highlight.js/lib/languages/powershell'
import xml from 'highlight.js/lib/languages/xml'
import json from 'highlight.js/lib/languages/json'

for (const [name, grammar] of Object.entries({ groovy, kotlin, powershell, xml, json })) {
    hljs.registerLanguage(name, grammar)
}

export default memo(function Highlight({ language, text }) {
    // Only highlight local tutorial snippets. The highlighter escapes their source text.
    const { value } = hljs.highlight(text, { language })
    return <code dangerouslySetInnerHTML={{ __html: value }} />
})
