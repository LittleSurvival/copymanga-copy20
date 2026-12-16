package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

object Preferences {
    val SharedPreferences.chapterQuality: ChapterQuality
        get() {
            val saved = getString(PreferenceKeys.CHAPTER_QUALITY, ChapterQuality.SITE.key)
            return ChapterQuality.values().firstOrNull { it.key == saved } ?: ChapterQuality.SITE
        }

    val SharedPreferences.httpDomain: String
        get() {
            val saved = getString(PreferenceKeys.API_OPTION, ApiDomainOption.DEFAULT)
            val host = saved?.takeIf { it in ApiDomainOption.ENTRY_KEYS } ?: ApiDomainOption.DEFAULT
            return "https://$host"
        }

    val SharedPreferences.imageCDNHost: String?
        get() = when (val host = getString(PreferenceKeys.IMAGE_CDN, ImageCDNDomainOption.DEFAULT)) {
            ImageCDNDomainOption.RANDOM_OPTION.entryKey -> ImageCDNDomainOption.RANDOM
            ImageCDNDomainOption.DEFAULT_OPTION.entryKey -> null
            else -> host?.takeIf { it in ImageCDNDomainOption.ENTRY_KEYS }
        }

    val SharedPreferences.ccOption: CCOption
        get() {
            val saved = getString(PreferenceKeys.CC_OPTION, CCOption.DEFAULT)
            return CCOption.values().firstOrNull { it.entryKey == saved } ?: CCOption.SIMPLIFIED
        }

    val SharedPreferences.antiWatermark: Boolean
        get() = getBoolean(PreferenceKeys.ANTI_WATERMARK, true)

    fun initPreferences(context: Context): Array<Preference> = arrayOf(
        EditTextPreference(context).apply {
            key = PreferenceKeys.PLUGIN_INFO
            title = "本插件資訊"
            summary = PluginMetaData.EXTENSION_INFO
            setDefaultValue(PluginMetaData.EXTENSION_INFO)
            setOnPreferenceChangeListener { _, _ -> false }
        },
        ListPreference(context).apply {
            key = PreferenceKeys.API_OPTION
            title = "API 域名"
            summary = "%s"
            entries = ApiDomainOption.ENTRY
            entryValues = ApiDomainOption.ENTRY_KEYS
            setDefaultValue(ApiDomainOption.DEFAULT)
        },
        ListPreference(context).apply {
            key = PreferenceKeys.IMAGE_CDN
            title = "CDN加速"
            summary = "隨機或固定存取某個圖床cdn節點\n目前設定 : %s"
            entries = ImageCDNDomainOption.ENTRY
            entryValues = ImageCDNDomainOption.ENTRY_KEYS
            setDefaultValue(ImageCDNDomainOption.DEFAULT)
        },
        ListPreference(context).apply {
            key = PreferenceKeys.CHAPTER_QUALITY
            title = "章節畫質"
            summary = "%s。原圖與 640p 使用專用圖床；已快取的圖片需清除閱讀快取後才會切換。"
            entries = ChapterQuality.values().map { it.label }.toTypedArray()
            entryValues = ChapterQuality.values().map { it.key }.toTypedArray()
            setDefaultValue(ChapterQuality.SITE.key)
        },
        SwitchPreferenceCompat(context).apply {
            key = PreferenceKeys.ANTI_WATERMARK
            title = "清除橫幅"
            summary = "嘗試透過算法清除橫幅, 功能開發中, 未來可能支持去水印"
            setDefaultValue(true)
        },
        ListPreference(context).apply {
            key = PreferenceKeys.CC_OPTION
            title = "簡繁轉換"
            summary = "%s"
            entries = CCOption.ENTRY
            entryValues = CCOption.ENTRY_KEYS
            setDefaultValue(CCOption.DEFAULT)
        },
    )
}
