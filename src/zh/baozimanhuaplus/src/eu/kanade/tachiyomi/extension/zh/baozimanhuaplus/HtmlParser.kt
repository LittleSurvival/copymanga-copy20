package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.language.convertCC
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import nanosource.utils.attrOrNull
import nanosource.utils.textOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.SimpleDateFormat
import java.util.Locale

internal object HtmlParser {
    fun latestUpdatesFromElement(element: Element, option: CCOption): SManga = SManga.create().apply {
        url = element.attr("href").trim()
        title = element.attr("title").trim()
        author = element.closest(".comics-card")?.cardAuthor(option)
        thumbnail_url = element.select("> amp-img").attr("src").trim()
    }

    fun latestUpdatesSelector(document: Document): List<Element> =
        document.select("div.pure-g div a.comics-card__poster")

    fun mangaDetailsParse(document: Document, option: CCOption): SManga = SManga.create().apply {
        title = document.select("h1.comics-detail__title").text().convertCC(option)
        thumbnail_url = document.select("div.pure-g div > amp-img").attr("src").trim()
        val authorName = document.selectFirst(".comics-detail__author")?.textOrNull()
            ?: document.selectFirst("meta[property=og:novel:author]")?.attrOrNull("content")?.trim()
        author = authorName?.convertCC(option)
        genre = document.select("div.tag-list span.tag").joinToString(", ") { it.text().trim() }
        description = document.select("p.comics-detail__desc").text().convertCC(option)
        status = when (document.selectFirst("div.tag-list > span.tag")?.text()) {
            "连载中", "連載中" -> SManga.ONGOING
            "已完结", "已完結" -> SManga.COMPLETED
            else -> SManga.UNKNOWN
        }

        initialized = true
    }

    fun chapterListParse(document: Document): List<SChapter> {
        var epoch = System.currentTimeMillis()
        val updateText = document.select("em").text()
        if (updateText.contains("年") && updateText.contains("更新")) {
            val dateString = updateText
                .replace("(", "")
                .replace(" 更新)", "")
                .trim()
            val formatter = SimpleDateFormat("yyyy年MM月dd日", Locale.TAIWAN)
            epoch = runCatching { formatter.parse(dateString)?.time }.getOrNull() ?: 0L
        }

        val chapters = document.select(".comics-chapters a[href]").map { link ->
            SChapter.create().apply {
                name = link.text().trim()
                url = ApiRepo.formatToQuickHttpPage(link.attr("href").trim())
                date_upload = epoch
            }
        }.distinctBy { it.name to it.url }
            .sortedBy { it.url.substringAfterLast("_").substringBefore(".html").toInt() }

        chapters.lastOrNull()?.let { it.url += PluginMetaData.LAST_CHAPTER_MARK }
        return chapters.asReversed()
    }

    fun pageListParse(document: Document): List<Page> = document
        .select("div.chapter-img img.comic-contain__item[data-src]")
        .map { it.absUrl("data-src") }
        .filter { it.isNotBlank() }
        .mapIndexed { index, url -> Page(index, url, url) }
        .also { check(it.isNotEmpty()) { "此章節的閱讀頁沒有提供圖片，請重新整理" } }

    fun searchMangaParse(document: Document, option: CCOption): MangasPage {
        val mangas = document.select("div.comics-card").mapNotNull { element ->
            val poster = element.selectFirst("a.comics-card__poster") ?: return@mapNotNull null
            val info = element.selectFirst("a.comics-card__info") ?: return@mapNotNull null
            val name = requireNotNull(info.selectFirst(".comics-card__title h3")) { "搜尋結果缺少標題" }
            SManga.create().apply {
                url = poster.attr("href").trim()
                title = name.text().trim().convertCC(option)
                author = info.cardAuthor(option)
                thumbnail_url = poster.selectFirst("amp-img")?.attr("src")?.trim()
                status = SManga.UNKNOWN
                initialized = false
            }
        }
        return MangasPage(mangas, hasNextPage = false)
    }

    private fun Element.cardAuthor(option: CCOption): String? =
        selectFirst("small.tags")?.textOrNull()?.convertCC(option)
}
