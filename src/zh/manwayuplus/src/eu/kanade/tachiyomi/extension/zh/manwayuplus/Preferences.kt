package eu.kanade.tachiyomi.extension.zh.manwayuplus

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference

object Preferences {
    val SharedPreferences.apiHost: String
        get() {
            val savedHost = getString(PreferenceKeys.API_HOST, ApiHostOption.DEFAULT)?.trimEnd('/')
            return ApiHostOption.LEGACY_API_HOSTS[savedHost]
                ?: ApiHostOption.values().firstOrNull { it.host == savedHost }?.host
                ?: ApiHostOption.DEFAULT
        }

    val SharedPreferences.imageHost: String
        get() = getString(PreferenceKeys.IMAGE_HOST, ImageHostOption.DEFAULT)
            ?.takeIf { it in ImageHostOption.ENTRY_VALUES } ?: ImageHostOption.DEFAULT

    val SharedPreferences.ccOption: CCOption
        get() {
            val saved = getString(PreferenceKeys.CC_OPTION, CCOption.DEFAULT)
            return CCOption.values().firstOrNull { it.value == saved } ?: CCOption.SIMPLIFIED
        }

    val SharedPreferences.aesKey: String
        get() = getString(PreferenceKeys.AES_KEY, PluginMetaData.DEFAULT_AES_KEY) ?: PluginMetaData.DEFAULT_AES_KEY

    fun SharedPreferences.updateAesKey(value: String) {
        edit().putString(PreferenceKeys.AES_KEY, value).apply()
    }

    fun initPreferences(context: Context): Array<Preference> = arrayOf(
        EditTextPreference(context).apply {
            key = PreferenceKeys.EXTENSION_INFO
            title = "本插件資訊"
            summary = PluginMetaData.EXTENSION_INFO
            setDefaultValue(PluginMetaData.EXTENSION_INFO)
            setOnPreferenceChangeListener { _, _ -> false }
        },
        ListPreference(context).apply {
            key = PreferenceKeys.API_HOST
            title = "網站線路"
            summary = "%s"
            entries = ApiHostOption.ENTRIES
            entryValues = ApiHostOption.ENTRY_VALUES
            setDefaultValue(ApiHostOption.DEFAULT)
        },
        ListPreference(context).apply {
            key = PreferenceKeys.IMAGE_HOST
            title = "圖片線路"
            summary = "%s"
            entries = ImageHostOption.ENTRIES
            entryValues = ImageHostOption.ENTRY_VALUES
            setDefaultValue(ImageHostOption.DEFAULT)
        },
        ListPreference(context).apply {
            key = PreferenceKeys.CC_OPTION
            title = "簡繁轉換"
            summary = "%s"
            entries = CCOption.ENTRIES
            entryValues = CCOption.ENTRY_VALUES
            setDefaultValue(CCOption.DEFAULT)
        },
        EditTextPreference(context).apply {
            key = PreferenceKeys.AES_KEY
            title = "圖片解密 AES Key"
            summary = "%s"
            setDefaultValue(PluginMetaData.DEFAULT_AES_KEY)
        },
    )
}
