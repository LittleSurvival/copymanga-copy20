package eu.kanade.tachiyomi.extension.all.htmlexample

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory

class HtmlExampleFactory : SourceFactory {
    override fun createSources(): List<Source> = listOf(
        HtmlExample("zh", "Multi HTML Demo", 685626291005565190L),
        HtmlExample("en", "Multi HTML Demo", 6283409047640770122L),
    )
}
