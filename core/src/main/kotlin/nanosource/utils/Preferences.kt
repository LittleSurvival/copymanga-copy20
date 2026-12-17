package nanosource.utils

import android.app.Application
import android.content.SharedPreferences
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.source.online.HttpSource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Returns this source's [SharedPreferences]. Runs [migration] on every call before returning. */
inline fun HttpSource.getPreferences(
    migration: SharedPreferences.() -> Unit = { },
): SharedPreferences = getPreferences(id).also(migration)

/**
 * Loads this source's [SharedPreferences] and runs [migration] on first access.
 * Use `private val preferences by getPreferencesLazy()` to defer initialization.
 */
inline fun HttpSource.getPreferencesLazy(
    crossinline migration: SharedPreferences.() -> Unit = { },
) = lazy { getPreferences(migration) }

/** Returns the reader's private [SharedPreferences] for the given [sourceId]. */
@Suppress("NOTHING_TO_INLINE")
inline fun getPreferences(sourceId: Long): SharedPreferences =
    Injekt.get<Application>().getSharedPreferences("source_$sourceId", 0x0000)

private const val EXTENSION_INFO_KEY = "nanosource.extension_info"

private val EXTENSION_INFO = """
    https://github.com/LittleSurvival/copymanga-copy20
    支持我 : https://afdian.com/a/littlesurvival0001
    qq : 516631221
    tg : https://t.me/+ZOWwLAnYYvhlYzA9
    discord : https://discord.gg/kE2VAZk2pd
""".trimIndent()

/** Shows the current project links in a selectable, read-only dialog. */
internal fun PreferenceScreen.addExtensionInfo() {
    addPreference(
        EditTextPreference(context).apply {
            key = EXTENSION_INFO_KEY
            title = "本插件資訊"
            summary = EXTENSION_INFO
            setDefaultValue(EXTENSION_INFO)
            setOnBindEditTextListener { field ->
                // AndroidX can restore an older default from the source's preferences.
                field.setText(EXTENSION_INFO)
                field.keyListener = null
                field.setTextIsSelectable(true)
            }
            setOnPreferenceChangeListener { _, _ -> false }
        },
    )
}
