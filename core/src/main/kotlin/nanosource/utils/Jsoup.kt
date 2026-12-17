package nanosource.utils

import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Parses the response as HTML, resolving relative links against the final request URL. */
fun Response.asJsoup(): Document = Jsoup.parse(body.string(), request.url.toString())

/** Returns the normalized text of this element and its descendants, or `null` if blank. */
fun Element.textOrNull(): String? = text().takeIf { it.isNotBlank() }

/** Returns the value of attribute [name], or `null` if it is missing or blank. */
fun Element.attrOrNull(name: String): String? = attr(name).takeIf { it.isNotBlank() }
