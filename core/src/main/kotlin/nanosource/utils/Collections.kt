package nanosource.utils

/**
 * Returns the first element of type [T].
 *
 * @throws NoSuchElementException if no element matches.
 */
inline fun <reified T> Iterable<*>.firstInstance(): T = first { it is T } as T

/** Returns the first element of type [T], or `null` if none matches. */
inline fun <reified T> Iterable<*>.firstInstanceOrNull(): T? = firstOrNull { it is T } as? T
