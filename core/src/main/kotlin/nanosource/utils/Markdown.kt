package nanosource.utils

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor

/** Escapes Markdown punctuation in plain text before adding it to a formatted description. */
fun String.escapeMarkdown(): String = buildString {
    for (char in this@escapeMarkdown) {
        if (char in "\\`*_{}[]<>#+!|~-.()") append('\\')
        append(char)
    }
}

/**
 * Converts this element to Markdown, keeping paragraphs, line breaks, bullet lists and emphasis.
 * Skips scripts, styles and `noscript` content.
 */
fun Element.toMarkdown(): String = buildString {
    fun marker(tag: String): String = when (tag) {
        "b", "strong" -> "**"
        "i", "em" -> "*"
        else -> ""
    }

    NodeTraversor.traverse(
        object : NodeVisitor {
            private var hidden = -1

            override fun head(node: Node, depth: Int) {
                if (hidden >= 0) return
                when (node) {
                    is TextNode -> append(node.text().escapeMarkdown())
                    is Element -> when (val tag = node.normalName()) {
                        "script", "style", "noscript" -> hidden = depth
                        "br" -> append('\n')
                        "li" -> append("- ")
                        else -> append(marker(tag))
                    }
                }
            }

            override fun tail(node: Node, depth: Int) {
                if (hidden == depth) hidden = -1
                if (hidden >= 0 || node !is Element) return
                when (val tag = node.normalName()) {
                    "li" -> append('\n')
                    "p", "div", "ul", "ol" -> append("\n\n")
                    else -> append(marker(tag))
                }
            }
        },
        this@toMarkdown,
    )
}.trim().replace(Regex("\n{3,}"), "\n\n")
