package nanosource

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import nanosource.network.Fetch
import nanosource.network.fromPage
import nanosource.utils.addExtensionInfo
import nanosource.utils.asJsoup
import nanosource.utils.graphQLBody
import nanosource.utils.jsonInstance
import nanosource.utils.parseAs
import nanosource.utils.parseGraphQLAs
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import org.jsoup.nodes.Document
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.reflect.typeOf

/**
 * Base class for HTTP sources using Mihon API 1.6.
 * Implement [popular], [latest], [search], [details], [chapters] and [pages] for your site.
 */
abstract class NanoSource : HttpSource(), ConfigurableSource {

    /**
     * Loads the site's popularity ranking for [getPopularManga].
     *
     * @param page the page number, starting at 1.
     * @return Titles with stable [SManga.url] values and a [MangasPage.hasNextPage] flag.
     */
    protected abstract suspend fun popular(page: Int): MangasPage

    /**
     * Loads recently updated titles for [getLatestUpdates].
     *
     * @param page the page number, starting at 1.
     * @return Titles ordered by most recent update and a [MangasPage.hasNextPage] flag.
     */
    protected abstract suspend fun latest(page: Int): MangasPage

    /**
     * Searches the catalogue for [getSearchManga]. Website links go to [mangasByUrl].
     *
     * @param page the page number, starting at 1.
     * @param query the search text, which may be blank for a filter-only search.
     * @param filters the user's selections or the source defaults.
     * @return Matching titles and whether another page is available.
     */
    protected abstract suspend fun search(page: Int, query: String, filters: FilterList): MangasPage

    /**
     * Loads the full manga details for [getMangaUpdate] or [mangaByUrl].
     * This can run alongside [chapters], so treat the input as read-only.
     *
     * @param manga the manga to load. Only [SManga.url] is guaranteed for a direct link.
     * @return Complete metadata with the same URL. NanoSource sets [SManga.initialized].
     */
    protected abstract suspend fun details(manga: SManga): SManga

    /**
     * Loads all available chapters for [getMangaUpdate].
     * Use [sharedHtml] or [sharedJson] when [details] reads the same response.
     *
     * @param manga the manga to update.
     * @return Chapters in reverse reading order, each with a stable [SChapter.url].
     */
    protected abstract suspend fun chapters(manga: SManga): List<SChapter>

    /**
     * Loads the pages of a chapter for [getPageList].
     * Set [Page.imageUrl] directly or supply [Page.url] and override [getImageUrl].
     *
     * @param chapter the chapter to read.
     * @return Pages in reading order with consecutive [Page.index] values starting at 0.
     */
    protected abstract suspend fun pages(chapter: SChapter): List<Page>

    /** Builds a fresh search menu. Use [filterData] for remote options without blocking the UI. */
    protected open fun filters(): FilterList = FilterList()

    /** Adds site-specific settings below the shared extension info. Optional. */
    protected open fun PreferenceScreen.sourcePreferences() = Unit

    /**
     * Maps a pasted or deep-linked [url] to the stable [SManga.url] used in listings.
     * Return null for paths that do not identify a manga.
     */
    protected open fun mangaPath(url: HttpUrl): String? = null

    /** Returns related titles for Komikku when [supportsRelatedMangas] is enabled. */
    protected open suspend fun related(manga: SManga): List<SManga> = emptyList()

    /** Whether the source offers a Latest tab. Set to false if the site has no update feed. */
    override val supportsLatest: Boolean get() = true

    /** Calls [popular] and prepares filter options on the first page. */
    final override suspend fun getPopularManga(page: Int): MangasPage {
        if (page == 1) filters()
        return popular(page)
    }

    /** Calls [latest] and prepares filter options on the first page. */
    final override suspend fun getLatestUpdates(page: Int): MangasPage {
        if (page == 1) filters()
        return latest(page)
    }

    /** Shows the extension info first, then the settings from [sourcePreferences]. */
    final override fun setupPreferenceScreen(screen: PreferenceScreen) {
        screen.addExtensionInfo()
        screen.sourcePreferences()
    }

    /** Returns a new set of search filters from [filters]. */
    final override fun getFilterList(): FilterList = filters()

    /**
     * Routes text to [search] and trusted links to [mangasByUrl].
     * Rejects links with credentials. Missing filters use cached options only.
     */
    final override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage {
        val url = query.trim().toHttpUrlOrNull()
        if (url != null && (url.username.isNotEmpty() || url.password.isNotEmpty() || !accepts(url))) {
            return emptyPage()
        }
        // A global search can omit filters. Do not start metadata calls for every installed source.
        val selected = filters.ifEmpty { filterCache.snapshot { filters() } }
        return if (url == null) search(page, query, selected) else mangasByUrl(url, page, selected)
    }

    /**
     * Checks whether [url] belongs to this site. Defaults to the scheme, host and port of [baseUrl].
     * Override to allow trusted mirrors.
     */
    protected open fun accepts(url: HttpUrl): Boolean {
        val site = baseUrl.toHttpUrl()
        return url.scheme == site.scheme && url.host == site.host && url.port == site.port
    }

    /** Loads [details] for a link recognized by [mangaPath], or returns null for other paths. */
    protected open suspend fun mangaByUrl(url: HttpUrl): SManga? {
        val path = mangaPath(url) ?: return null
        return updatedDetails(SManga.create().apply { this.url = path })
    }

    /**
     * Looks up [mangaByUrl] on page 1 by default.
     * Override for links to paginated lists such as categories.
     */
    protected open suspend fun mangasByUrl(url: HttpUrl, page: Int, filters: FilterList): MangasPage =
        if (page == 1) MangasPage(listOfNotNull(mangaByUrl(url)), false) else emptyPage()

    private fun emptyPage(): MangasPage = MangasPage(emptyList(), false)

    private val updates = ConcurrentHashMap<String, Boolean>()

    /**
     * Refreshes the requested details and chapters, preserving any unrequested data.
     * When both are requested, they can run concurrently and reuse a response through [shared].
     *
     * @throws IllegalStateException if the same manga URL is already being updated.
     */
    final override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
        val key = manga.url
        check(updates.putIfAbsent(key, true) == null) { "這部作品正在更新，請稍後再試" }
        try {
            return update(manga, chapters, fetchDetails, fetchChapters)
        } finally {
            updates.remove(key)
        }
    }

    private suspend fun update(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails) return SMangaUpdate(manga, chapters(manga))
        if (!fetchChapters) return SMangaUpdate(updatedDetails(manga), chapters)

        // Independent endpoints may run concurrently. Shared responses live inside this update only.
        return coroutineScope {
            withContext(UpdateCache(this)) {
                val info = async { updatedDetails(manga) }
                val list = chapters(manga)
                SMangaUpdate(info.await(), list)
            }
        }
    }

    private suspend fun updatedDetails(manga: SManga): SManga =
        details(manga).apply { initialized = true }

    /** Calls [related] when the reader requests recommendations for [manga]. */
    final override suspend fun fetchRelatedMangaList(manga: SManga): List<SManga> = related(manga)

    /** Returns the [pages] of [chapter] in reading order. */
    final override suspend fun getPageList(chapter: SChapter): List<Page> = pages(chapter)

    /** Returns the public manga link. Override if [SManga.url] needs a custom website path. */
    override fun getMangaUrl(manga: SManga): String = website(manga.url)

    /** Returns the public reader link. Override if [SChapter.url] needs a custom website path. */
    override fun getChapterUrl(chapter: SChapter): String = website(chapter.url)

    private fun website(path: String): String {
        val url = baseUrl.toHttpUrl().resolve(path)
        require(url != null && url.username.isEmpty() && url.password.isEmpty() && accepts(url)) { "無效的站內網址" }
        return url.toString()
    }

    /**
     * Customizes a copy of the reader's client builder before first use.
     * Use this to set timeouts, adjust caching or add interceptors.
     */
    protected open fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this

    /** Adds site headers to the reader's defaults. Return the configured builder. */
    protected open fun Headers.Builder.configureHeaders(): Headers.Builder = this

    /** HTTP client built on first use. Override [configureClient] to change the 30-second call timeout. */
    override val client: OkHttpClient by lazy {
        network.client.newBuilder().callTimeout(30, TimeUnit.SECONDS).configureClient().build()
    }

    /** Applies [configureHeaders] to the default headers from [HttpSource]. */
    override fun headersBuilder(): Headers.Builder = super.headersBuilder().configureHeaders()

    /** JSON decoder used by the request helpers. Defaults to the reader's configuration. */
    protected open val json: Json get() = jsonInstance

    /** Builds a GET request for [url] with the source headers. Use [execute] to send it. */
    protected fun get(url: String): Request = Request.Builder().url(url).headers(headersBuilder().build()).build()

    /** Builds a POST request with the source headers and the supplied [body]. */
    protected fun post(url: String, body: RequestBody): Request = get(url).newBuilder().post(body).build()

    /** Builds a PUT request with the source headers and the supplied [body]. */
    protected fun put(url: String, body: RequestBody): Request = get(url).newBuilder().put(body).build()

    /** Builds a HEAD request for [url] with the source headers. */
    protected fun head(url: String): Request = get(url).newBuilder().head().build()

    /** Optional header defaults for image requests, such as [Fetch.IMAGE]. */
    protected open val imageFetch: Fetch? = null

    /** Builds the reader's image request for [page] and applies [imageFetch] if set. */
    override fun imageRequest(page: Page): Request {
        val request = super.imageRequest(page)
        return imageFetch?.let { request.fromPage(baseUrl, it) } ?: request
    }

    /**
     * Sends [request] with [client] and passes a successful response to [parse].
     * Read the body inside [parse] because the response closes when the block finishes.
     */
    protected suspend inline fun <T> execute(request: Request, parse: (Response) -> T): T =
        client.newCall(request).awaitSuccess().use(parse)

    /** Fetches [url] with GET and decodes the response as [T] using [json]. */
    protected suspend inline fun <reified T> getJson(url: String): T =
        execute(get(url)) { it.parseAs<T>(json) }

    /**
     * Posts a GraphQL query and decodes the response's data object as [T].
     * A response containing GraphQL errors fails even if it includes partial data.
     *
     * @param variables a JSON object of query arguments or JSON null.
     * @param operationName the operation to run when the document defines several.
     */
    protected suspend inline fun <reified T> graphQL(
        url: String,
        query: String,
        variables: JsonElement = buildJsonObject { },
        operationName: String? = null,
    ): T {
        val request = post(url, graphQLBody(query, variables, operationName))
        return execute(request) { it.parseGraphQLAs<T>(json) }
    }

    /** Fetches [url] with GET and parses HTML using the final response URL as the base URI. */
    protected suspend fun getHtml(url: String): Document = execute(get(url)) { it.asJsoup() }

    /**
     * Shares a parsed response between [details] and [chapters] during one combined update.
     * Both callers must use the same request, result type and parser.
     *
     * @param key distinguishes request bodies or parsers. Required for non-GET requests.
     */
    protected suspend inline fun <reified T : Any> shared(
        request: Request,
        key: String? = null,
        noinline parse: (Response) -> T,
    ): T = shareUpdate(request, typeOf<T>(), key) { execute(request, parse) }

    /** Fetches JSON once for [details] and [chapters] during a combined update. */
    protected suspend inline fun <reified T : Any> sharedJson(url: String): T {
        val format = json
        return shared(get(url)) { it.parseAs<T>(format) }
    }

    /** Shares one HTML document between [details] and [chapters]. Treat it as read-only. */
    protected suspend fun sharedHtml(url: String): Document = sharedHtml(get(url))

    /** Shares HTML from a custom GET request for one update. Treat the document as read-only. */
    protected suspend fun sharedHtml(request: Request): Document =
        shared(request) { it.asJsoup() }

    /** Stores remote filter options for this source instance. */
    @PublishedApi
    internal val filterCache = FilterCache()

    /**
     * Returns cached JSON options for [url] or null if none are available yet.
     * Use separate calls in [filters] to load options such as genres and authors independently.
     */
    protected inline fun <reified T : Any> filterData(url: String): T? {
        val format = json
        return filterData(get(url)) { it.parseAs<T>(format) }
    }

    /**
     * Returns cached options or null and refreshes them in the background when due.
     *
     * @param key distinguishes request bodies or parsers. Required for non-GET requests.
     * @param parse extracts options from a successful response. Return null to keep the previous value.
     */
    protected inline fun <reified T : Any> filterData(
        request: Request,
        key: String? = null,
        noinline parse: (Response) -> T?,
    ): T? = filterCache.read(baseUrl, client, request, typeOf<T>(), key, parse)
}
