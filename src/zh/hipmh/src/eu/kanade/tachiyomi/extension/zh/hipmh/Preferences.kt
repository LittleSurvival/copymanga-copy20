package eu.kanade.tachiyomi.extension.zh.hipmh

import android.content.SharedPreferences
import androidx.preference.ListPreference
import androidx.preference.PreferenceScreen

val SharedPreferences.readingLine: ReadingLine
    get() = ReadingLine.from(getString(ReadingLine.KEY, ReadingLine.FIRST.value))

val SharedPreferences.chineseVariant: ChineseVariant
    get() = ChineseVariant.from(getString(ChineseVariant.KEY, ChineseVariant.SIMPLIFIED.value))

fun PreferenceScreen.addHipPreferences() {
    addPreference(
        ListPreference(context).apply {
            key = ReadingLine.KEY
            title = "閱讀線路"
            entries = ReadingLine.values().map { it.label }.toTypedArray()
            entryValues = ReadingLine.values().map { it.value }.toTypedArray()
            setDefaultValue(ReadingLine.FIRST.value)
            summary = "%s（切換後請重新載入章節）"
            setOnPreferenceChangeListener { _, value -> ReadingLine.values().any { it.value == value } }
        },
    )
    addPreference(
        ListPreference(context).apply {
            key = ChineseVariant.KEY
            title = "簡繁轉換"
            entries = ChineseVariant.values().map { it.label }.toTypedArray()
            entryValues = ChineseVariant.values().map { it.value }.toTypedArray()
            setDefaultValue(ChineseVariant.SIMPLIFIED.value)
            summary = "%s（重新整理後生效；不轉換漫畫圖片）"
            setOnPreferenceChangeListener { _, value -> ChineseVariant.values().any { it.value == value } }
        },
    )
}
