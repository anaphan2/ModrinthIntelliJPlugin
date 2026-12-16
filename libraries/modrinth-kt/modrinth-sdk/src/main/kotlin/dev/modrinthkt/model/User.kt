@file:UseSerializers(InstantSerializer::class)

package dev.modrinthkt.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

@Serializable
data class User(
    val id: String,
    val username: String,
    val name: String? = null,
    /** Only present when the token has the `USER_READ_EMAIL` scope and it is your own account. */
    val email: String? = null,
    val bio: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val created: Instant? = null,
    val role: UserRole = UserRole.UNKNOWN,
    /** Bitfield of profile badges. */
    val badges: Long? = null,
    @SerialName("auth_providers") val authProviders: List<String>? = null,
    @SerialName("email_verified") val emailVerified: Boolean? = null,
    @SerialName("has_password") val hasPassword: Boolean? = null,
    @SerialName("has_totp") val hasTotp: Boolean? = null,
    @SerialName("github_id") val githubId: Long? = null,
    @SerialName("payout_data") val payoutData: UserPayoutData? = null,
)

@Serializable
data class UserPayoutData(
    val balance: Double? = null,
    @SerialName("payout_wallet") val payoutWallet: PayoutWallet? = null,
    @SerialName("payout_wallet_type") val payoutWalletType: PayoutWalletType? = null,
    @SerialName("payout_address") val payoutAddress: String? = null,
)

@Serializable
data class UserPayoutHistory(
    @SerialName("all_time") val allTime: String? = null,
    @SerialName("last_month") val lastMonth: String? = null,
    val payouts: List<PayoutHistoryEntry> = emptyList(),
)

@Serializable
data class PayoutHistoryEntry(
    val created: Instant? = null,
    val amount: Double? = null,
    val status: String? = null,
)
