package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.dto.ComicList
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.json
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicListTest {
    @Test
    fun normalPagePreservesIdentityAndNextPage() {
        val result = decode("list.json")
        assertEquals("jianzunguilai-bigalico", result.items.single().comicId)
        assertTrue(result.next.contains("page=2"))
    }

    @Test
    fun terminalPageMayOmitNext() {
        val result = decode("terminal.json")
        assertTrue(result.items.isEmpty())
        assertEquals("", result.next)
    }

    @Test
    fun emptyPageWithExplicitNextIsAccepted() {
        val result = json.decodeFromString<ComicList>("""{"next":"","items":[]}""")
        assertTrue(result.items.isEmpty())
        assertEquals("", result.next)
    }

    @Test
    fun errorResponseIsNotAnEmptyCatalogue() {
        assertThrows(SerializationException::class.java) { decode("error.json") }
    }

    @Test
    fun missingComicIdentityStillFails() {
        assertThrows(SerializationException::class.java) { decode("missing-identity.json") }
    }

    private fun decode(name: String): ComicList = javaClass.getResourceAsStream("/baozi/$name")!!.use {
        json.decodeFromString(it.bufferedReader(Charsets.UTF_8).readText())
    }
}
