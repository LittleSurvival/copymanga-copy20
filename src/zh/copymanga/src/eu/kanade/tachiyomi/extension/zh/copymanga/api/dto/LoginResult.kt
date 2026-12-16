package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginResult(
    val token: String,
    @SerialName("user_id") val userId: String,
    val username: String,
    val nickname: String,
    val avatar: String,
    @SerialName("datetime_created") val datetimeCreated: String,
    val ticket: Double? = null,
    @SerialName("reward_ticket") val rewardTicket: Double? = null,
    @SerialName("ads_vip_end") val adsVipEnd: String? = null,
    @SerialName("post_vip_end") val postVipEnd: String? = null,
    val downloads: Int? = null,
    @SerialName("vip_downloads") val vipDownloads: Int? = null,
    @SerialName("reward_downloads") val rewardDownloads: Int? = null,
    @SerialName("invite_code") val inviteCode: String? = null,
    val invited: String? = null,
    @SerialName("scy_answer") val scyAnswer: Boolean? = null,
)
