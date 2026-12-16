package eu.kanade.tachiyomi.extension.all.restexample

import android.content.SharedPreferences
import androidx.preference.ListPreference
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.all.restexample.language.localized

private val qualities = arrayOf(NORMAL, HIGH)

internal val SharedPreferences.quality: String
    get() = getString(QUALITY_KEY, NORMAL)?.takeIf { it in qualities } ?: NORMAL

internal fun PreferenceScreen.addReaderSettings(lang: String) {
    addPreference(
        ListPreference(context).apply {
            key = QUALITY_KEY
            title = lang.localized("圖片品質", "Image quality")
            entries = arrayOf(lang.localized("標準", "Standard"), lang.localized("高畫質", "High"))
            entryValues = qualities
            setDefaultValue(NORMAL)
            summary = lang.localized("%s（重新載入章節後生效）", "%s (reload chapter to apply)")
            setOnPreferenceChangeListener { _, value -> value is String && value in qualities }
        },
    )
}
