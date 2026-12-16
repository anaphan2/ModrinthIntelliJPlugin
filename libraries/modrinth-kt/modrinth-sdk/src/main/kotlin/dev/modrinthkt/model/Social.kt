@file:UseSerializers(InstantSerializer::class)

package dev.modrinthkt.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

// ----- Notifications ------------------------------------------------------------------------

@Serializable
data class Notification(
    val id: String,
    @SerialName("user_id") val userId: String,
    val type: NotificationType? = null,
    val title: String,
    val text: String,
    val link: String,
    val read: Boolean = false,
    val created: Instant,
    val actions: List<NotificationAction> = emptyList(),
)

@Serializable
data class NotificationAction(
    val title: String? = null,
    @SerialName("action_route") val actionRoute: List<String> = emptyList(),
)

// ----- Reports ------------------------------------------------------------------------------

@Serializable
data class Report(
    val id: String,
    @SerialName("report_type") val reportType: String,
    @SerialName("item_id") val itemId: String,
    @SerialName("item_type") val itemType: ReportItemType,
    val body: String? = null,
    val reporter: String,
    val created: Instant,
    val closed: Boolean = false,
    @SerialName("thread_id") val threadId: String? = null,
)

// ----- Threads (named MessageThread so it never shadows java.lang.Thread) --------------------

@Serializable
data class MessageThread(
    val id: String,
    val type: ThreadType,
    @SerialName("project_id") val projectId: String? = null,
    @SerialName("report_id") val reportId: String? = null,
    val messages: List<ThreadMessage> = emptyList(),
    val members: List<User> = emptyList(),
)

@Serializable
data class ThreadMessage(
    val id: String,
    @SerialName("author_id") val authorId: String? = null,
    val body: ThreadMessageBody,
    val created: Instant,
)

@Serializable
data class ThreadMessageBody(
    val type: ThreadMessageType,
    val body: String? = null,
    @SerialName("private") val isPrivate: Boolean = false,
    @SerialName("replying_to") val replyingTo: String? = null,
    @SerialName("old_status") val oldStatus: ProjectStatus? = null,
    @SerialName("new_status") val newStatus: ProjectStatus? = null,
)

// ----- Teams --------------------------------------------------------------------------------

@Serializable
data class TeamMember(
    @SerialName("team_id") val teamId: String,
    val user: User,
    val role: String,
    /** Bitfield; `null` if hidden from you. Use [permissionSet] for a readable form. */
    val permissions: Long? = null,
    val accepted: Boolean = false,
    @SerialName("payouts_split") val payoutsSplit: Double? = null,
    val ordering: Int = 0,
) {
    /** [permissions] decoded into a set of [TeamPermission]. */
    val permissionSet: Set<TeamPermission>
        get() = permissions?.let { bits -> TeamPermission.entries.filterTo(mutableSetOf<TeamPermission>()) { bits and it.bit != 0L } }.orEmpty()
}
