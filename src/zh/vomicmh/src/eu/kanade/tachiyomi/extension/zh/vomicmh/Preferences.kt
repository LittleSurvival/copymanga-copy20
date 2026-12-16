package eu.kanade.tachiyomi.extension.zh.vomicmh

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import eu.kanade.tachiyomi.extension.zh.vomicmh.special.TokenProvider

fun initPreferences(context: Context, tokenProvider: TokenProvider): Array<Preference> = arrayOf(
    EditTextPreference(context).apply {
        key = PreferencesKeys.ONLY_UPDATE_LINK
        title = "本插件資訊"
        summary = PluginCommunityInfo.SUMMARY
        setDefaultValue(PluginCommunityInfo.SUMMARY)
        setOnPreferenceChangeListener { _, _ -> false }
    },
    EditTextPreference(context).apply {
        key = PreferencesKeys.USER_EMAIL
        title = "郵箱或者手機號"
        summary = ""
        setDefaultValue("")
    },
    EditTextPreference(context).apply {
        key = PreferencesKeys.USER_PASSWORD
        title = "密碼"
        summary = PreferencesKeys.PASSWORD_SUMMARY.format(tokenProvider.message).trimIndent()
        setDefaultValue("")
        setOnPreferenceChangeListener { _, value ->
            if (value !is String) return@setOnPreferenceChangeListener false
            tokenProvider.login(value) { summary = it }
            true
        }
    },
    ListPreference(context).apply {
        key = ResolutionOption.KEY
        title = "解析度"
        summary = "%s"
        setDefaultValue(ResolutionOption.DEFAULT)
        entries = ResolutionOption.ENTRIES
        entryValues = ResolutionOption.ENTRY_KEYS
    },
    ListPreference(context).apply {
        key = CCOption.KEY
        title = "簡繁轉換"
        summary = "%s"
        setDefaultValue(CCOption.DEFAULT)
        entries = CCOption.ENTRIES
        entryValues = CCOption.ENTRY_KEYS
    },
    SwitchPreferenceCompat(context).apply {
        key = PreferencesKeys.CHAPTER_COMMENT
        title = "顯示章節評論(僅限Android)"
        summary = "目前僅擷取熱評30條，以單頁形式顯示"
        setDefaultValue(false)
    },
)

val SharedPreferences.userEmail: String
    get() = getString(PreferencesKeys.USER_EMAIL, "").orEmpty()

val SharedPreferences.tokenInfo: String
    get() = getString(PreferencesKeys.TOKEN, "").orEmpty()

val SharedPreferences.resolution: ResolutionOption
    get() = ResolutionOption.getOption(getString(ResolutionOption.KEY, ResolutionOption.DEFAULT))

val SharedPreferences.ccOption: CCOption
    get() = CCOption.getOption(getString(CCOption.KEY, CCOption.DEFAULT))

val SharedPreferences.showChapterComment: Boolean
    get() = getBoolean(PreferencesKeys.CHAPTER_COMMENT, false)

fun SharedPreferences.setTokenInfo(tokenInfo: String) {
    edit().putString(PreferencesKeys.TOKEN, tokenInfo).apply()
}
