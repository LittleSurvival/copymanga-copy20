package nanosource.utils

import java.text.ParseException
import java.text.SimpleDateFormat

/**
 * Parses [date] using this formatter's pattern and time zone.
 *
 * @return Milliseconds since the Unix epoch, or `0` if [date] is null or parsing fails.
 */
@Suppress("NOTHING_TO_INLINE")
inline fun SimpleDateFormat.tryParse(date: String?): Long {
    date ?: return 0L

    return try {
        parse(date)?.time ?: 0L
    } catch (_: ParseException) {
        0L
    }
}
