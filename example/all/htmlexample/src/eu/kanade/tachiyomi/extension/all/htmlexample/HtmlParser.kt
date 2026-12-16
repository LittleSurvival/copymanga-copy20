package eu.kanade.tachiyomi.extension.all.htmlexample

import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

internal object HtmlParser {
    fun listing(html: String, baseUrl: String): MangasPage {
        val list = requireNotNull(Jsoup.parse(html, baseUrl).selectFirst("main#books"))
        val books = list.select("a.book[href]").map { card(it, baseUrl) }.distinctBy { it.url }
        return MangasPage(books, list.selectFirst("a[rel=next][href]") != null)
    }

    fun details(document: Document, baseUrl: String): SManga {
        val article = requireNotNull(document.selectFirst("article"))
        return card(requireNotNull(article.selectFirst("a.book[href]")), baseUrl).apply {
            author = article.selectFirst(".author")?.text()
            artist = article.selectFirst(".artist")?.text()
            genre = article.select(".genre").joinToString(", ") { it.text() }
            description = article.selectFirst(".summary")?.text()
            status = when (article.attr("data-status")) {
                "finished" -> SManga.COMPLETED
                "ongoing" -> SManga.ONGOING
                else -> SManga.UNKNOWN
            }
            initialized = true
        }
    }

    fun chapters(document: Document, baseUrl: String): List<SChapter> =
        requireNotNull(document.getElementById("chapters")).select("a[href]").map { link ->
            SChapter.create().apply {
                val href = link.absUrl("href")
                require(href.startsWith("$baseUrl/comic/"))
                url = href.removePrefix(baseUrl)
                name = link.text()
                chapter_number = link.attr("data-number").toFloatOrNull() ?: -1f
                date_upload = (link.attr("data-time").toLongOrNull() ?: 0L) * 1000L
            }
        }.distinctBy { it.url }.sortedByDescending { it.chapter_number }

    fun pages(document: Document, baseUrl: String): List<Page> =
        document.select("#reader img[data-src]")
            .map { it.absUrl("data-src") }
            .filter { it.startsWith("$baseUrl/comic/") && it.substringBefore('?').endsWith(".png") }
            .distinct()
            .also { require(it.isNotEmpty()) { "找不到閱讀圖片" } }
            .mapIndexed { index, url -> Page(index, imageUrl = url) }

    private fun card(element: Element, baseUrl: String): SManga = SManga.create().apply {
        val link = element.absUrl("href")
        require(link.startsWith("$baseUrl/comic/"))
        url = link.removePrefix(baseUrl)
        title = requireNotNull(element.selectFirst("h3")).text()
        thumbnail_url = element.selectFirst("img")?.absUrl("data-src")
        initialized = false
    }
}
