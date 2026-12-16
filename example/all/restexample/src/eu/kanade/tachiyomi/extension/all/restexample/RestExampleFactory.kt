package eu.kanade.tachiyomi.extension.all.restexample

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory

class RestExampleFactory : SourceFactory {
    override fun createSources(): List<Source> = listOf(
        RestExample("zh", "Multi REST Demo", 2399373382620492197L),
        RestExample("en", "Multi REST Demo", 5875166274756559673L),
    )
}
