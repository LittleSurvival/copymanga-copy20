package eu.kanade.tachiyomi.extension.zh.hipmh

import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.ReaderConfig
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

object HtmlParser {
    fun listing(document: Document, recent: Boolean = false, home: Boolean = false): MangasPage {
        val selector = when {
            recent -> ".recent-updates-list a[href^=/works/]"
            home -> ".banner-slide a[href^=/works/], .featured-card-link, .manga-card-link"
            else -> ".manga-card-link"
        }
        val mangas = document.select(selector).map(::card).distinctBy { it.url }
        require(mangas.isNotEmpty() || document.text().contains("暫無內容")) { "網站列表格式已變更，請更新擴充套件" }
        val next = document.selectFirst("a.pagination-next[href]:not([aria-disabled=true])")
        return MangasPage(mangas, !recent && !home && next != null)
    }

    private fun card(element: Element): SManga {
        val path = element.attr("href")
        require(path.startsWith("/works/") && path.length > 7) { "作品連結無效" }
        val image = element.selectFirst("img")
        val title = element.attr("aria-label").ifBlank {
            element.selectFirst(".manga-card-title, h3, h2")?.text().orEmpty()
        }.ifBlank { image?.attr("alt").orEmpty() }
        require(title.isNotBlank() && title != "COVER IMAGE") { "作品缺少名稱" }
        return SManga.create().apply {
            url = path
            this.title = title
            thumbnail_url = ApiRepo.cover(image?.attr("src"))
            initialized = false
        }
    }

    fun randomCount(document: Document): Int {
        val count = document.body().attr("data-total-count").toIntOrNull()
        require(count != null && count > 0) { "網站沒有提供隨機作品清單" }
        return count
    }

    fun randomDetails(document: Document): SManga {
        val canonical = document.selectFirst("link[rel=canonical]")?.attr("href")?.toHttpUrlOrNull()
            ?: error("隨機作品缺少連結")
        require(canonical.host == ApiRepo.siteHost && canonical.encodedPath.startsWith("/works/")) { "隨機作品連結無效" }
        return details(document).apply { url = canonical.encodedPath }
    }

    fun catalogueFilters(document: Document): Map<String, String>? {
        val config = document.getElementById("manga-list-container") ?: return null
        return listOf("genre", "tag", "category", "author", "status").mapNotNull { name ->
            val attr = if (name == "status") "data-status" else "data-$name-id"
            config.attr(attr).takeIf { it.isNotBlank() }?.let { name to it }
        }.toMap().also { require(it.isNotEmpty()) { "分類頁缺少篩選條件" } }
    }

    fun details(document: Document): SManga {
        val config = document.getElementById("chapters-config") ?: error("作品頁缺少章節資料")
        val title = document.selectFirst("h1")?.text().orEmpty()
        require(title.isNotBlank()) { "作品頁缺少名稱" }
        return SManga.create().apply {
            this.title = title
            thumbnail_url = ApiRepo.cover(config.attr("data-cover"))
            author = document.select("a[href^=/author/]")
                .map { it.text() }.distinct().joinToString(", ").ifBlank { null }
            genre = document.select("#d-tab-info a[href^=/tag/]")
                .map { it.text().removePrefix("#") }.distinct().joinToString(", ")
            val synopsis = document.select("#d-info-content p").joinToString("\n\n") { it.wholeText().trim() }
            val aliases = document.select("[data-alt-title-list] > [title]").map { it.attr("title") }.distinct()
            val otherTitles = aliases.takeIf { it.isNotEmpty() }?.joinToString(" / ", "別名：")
            description = listOfNotNull(synopsis, otherTitles).filter { it.isNotBlank() }.joinToString("\n\n")
            status = when {
                document.selectFirst("a[href=/ongoing][title=連載中], a[href=/status/ongoing][title=連載中]") != null ->
                    SManga.ONGOING
                document.selectFirst("a[href=/completed][title=完結], a[href=/status/completed][title=完結]") != null ->
                    SManga.COMPLETED
                else -> SManga.UNKNOWN
            }
            initialized = true
        }
    }

    fun mangaId(document: Document): String = document.getElementById("chapters-config")?.attr("data-mid")
        ?.takeIf { it.matches(Regex("[A-Za-z0-9_-]+")) } ?: error("作品頁缺少有效識別碼")

    fun readerConfig(document: Document, line: ReadingLine): ReaderConfig {
        val container = document.getElementById("chapcontent") ?: error("閱讀頁格式已變更，請更新擴充套件")
        val hid = container.attr("data-api-hid")
        require(hid.matches(Regex("[A-Za-z0-9_-]+"))) { "閱讀頁缺少章節識別碼" }
        return ReaderConfig(
            ApiRepo.content(container.attr("data-api-base-url-${line.value}"), hid),
            container.attr("data-chapter-img-base-${line.value}"),
            container.attr("data-chapter-img-base-${line.value}s"),
        )
    }
}
