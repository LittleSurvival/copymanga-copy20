package nanosource.source

import android.content.Context
import androidx.preference.ListPreference
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Resolves a saved mirror choice from a list of host names or HTTPS origins.
 * The [default] must be one of [sites].
 */
class Mirrors(sites: List<String>, private val default: String = sites.first()) {
    private val choices = sites.toList()
    private val origins = sites.associateWith { requireNotNull(origin(it)) { "Invalid mirror origin" } }
    private val fallback = requireNotNull(origins[default]) { "Default mirror must be one of the sites" }

    /** Returns the HTTPS origin for [saved] or the default, without a trailing slash. */
    fun current(saved: String?): String = (origins[saved] ?: fallback).toString().removeSuffix("/")

    /**
     * Checks for an HTTPS URL with a listed host and port and no credentials.
     * The source still needs to validate the path.
     */
    fun accepts(url: HttpUrl): Boolean = url.isHttps && url.username.isEmpty() && url.password.isEmpty() &&
        origins.values.any { url.host == it.host && url.port == it.port }

    /** Builds a mirror picker using the same values and default as [current]. */
    fun preference(
        context: Context,
        key: String,
        title: String,
        labels: Array<String> = choices.toTypedArray(),
    ): ListPreference = ListPreference(context).apply {
        require(labels.size == choices.size) { "Each mirror needs a label" }
        this.key = key
        this.title = title
        summary = "%s"
        entries = labels
        entryValues = choices.toTypedArray()
        setDefaultValue(default)
    }

    private fun origin(value: String): HttpUrl? {
        val host = value.removePrefix("https://").removeSuffix("/")
        if (host.isEmpty() || host.any { it.isWhitespace() || it.isISOControl() || it in "/\\?#@" }) return null
        return "https://$host".toHttpUrlOrNull()?.takeIf {
            it.isHttps && it.username.isEmpty() && it.password.isEmpty() &&
                it.encodedPath == "/" && it.query == null && it.fragment == null
        }
    }
}
