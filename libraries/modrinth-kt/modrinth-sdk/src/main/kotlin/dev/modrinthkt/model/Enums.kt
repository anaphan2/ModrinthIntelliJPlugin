package dev.modrinthkt.model

import kotlinx.serialization.Serializable

// Every enum that appears in *responses* has an UNKNOWN entry and a lenient serializer, so that values
// introduced by Modrinth later decode to UNKNOWN instead of failing. Enums used only in requests are plain.

@Serializable(with = ProjectTypeSerializer::class)
enum class ProjectType(override val wire: String) : WireEnum {
    MOD("mod"), MODPACK("modpack"), RESOURCEPACK("resourcepack"), SHADER("shader"),
    DATAPACK("datapack"), PLUGIN("plugin"), UNKNOWN("unknown"),
}
object ProjectTypeSerializer : WireEnumSerializer<ProjectType>("ProjectType", ProjectType.entries, ProjectType.UNKNOWN)

/** Moderation/visibility status of a project; also used for `requested_status`. */
@Serializable(with = ProjectStatusSerializer::class)
enum class ProjectStatus(override val wire: String) : WireEnum {
    APPROVED("approved"), ARCHIVED("archived"), REJECTED("rejected"), DRAFT("draft"), UNLISTED("unlisted"),
    PROCESSING("processing"), WITHHELD("withheld"), SCHEDULED("scheduled"), PRIVATE("private"), UNKNOWN("unknown"),
}
object ProjectStatusSerializer : WireEnumSerializer<ProjectStatus>("ProjectStatus", ProjectStatus.entries, ProjectStatus.UNKNOWN)

@Serializable(with = MonetizationStatusSerializer::class)
enum class MonetizationStatus(override val wire: String) : WireEnum {
    MONETIZED("monetized"), DEMONETIZED("demonetized"), FORCE_DEMONETIZED("force-demonetized"), UNKNOWN("unknown"),
}
object MonetizationStatusSerializer :
    WireEnumSerializer<MonetizationStatus>("MonetizationStatus", MonetizationStatus.entries, MonetizationStatus.UNKNOWN)

/** Client/server support level (`client_side` / `server_side`). */
@Serializable(with = SideSupportSerializer::class)
enum class SideSupport(override val wire: String) : WireEnum {
    REQUIRED("required"), OPTIONAL("optional"), UNSUPPORTED("unsupported"), UNKNOWN("unknown"),
}
object SideSupportSerializer : WireEnumSerializer<SideSupport>("SideSupport", SideSupport.entries, SideSupport.UNKNOWN)

/** Where a project/version runs. Every entry except [UNKNOWN] may be used when creating a version. */
@Serializable(with = EnvironmentSerializer::class)
enum class Environment(override val wire: String) : WireEnum {
    CLIENT_AND_SERVER("client_and_server"),
    CLIENT_ONLY("client_only"),
    CLIENT_ONLY_SERVER_OPTIONAL("client_only_server_optional"),
    SINGLEPLAYER_ONLY("singleplayer_only"),
    SERVER_ONLY("server_only"),
    SERVER_ONLY_CLIENT_OPTIONAL("server_only_client_optional"),
    DEDICATED_SERVER_ONLY("dedicated_server_only"),
    CLIENT_OR_SERVER("client_or_server"),
    CLIENT_OR_SERVER_PREFERS_BOTH("client_or_server_prefers_both"),
    UNKNOWN("unknown"),
}
object EnvironmentSerializer : WireEnumSerializer<Environment>("Environment", Environment.entries, Environment.UNKNOWN)

@Serializable(with = DisclosureTypeSerializer::class)
enum class DisclosureType(override val wire: String) : WireEnum {
    AI_CONTENT("ai_content"), AI_CONTENT_CODE("ai_content_code"), AI_CONTENT_ASSETS("ai_content_assets"),
    AI_CONTENT_TEXT("ai_content_text"), AI_FUNCTIONALITY("ai_functionality"), ADVERTISEMENTS("advertisements"),
    EPILEPSY_TRIGGERS("epilepsy_triggers"), SYSTEM_INTERACTIONS("system_interactions"), TELEMETRY("telemetry"),
    TELEMETRY_OPT_IN("telemetry_opt_in"), TELEMETRY_OPT_OUT("telemetry_opt_out"),
    TELEMETRY_ALWAYS_ACTIVE("telemetry_always_active"), DERIVATIVE_WORK("derivative_work"),
    PAID_FEATURES("paid_features"), ARCHIVED("archived"), UNKNOWN("unknown"),
}
object DisclosureTypeSerializer : WireEnumSerializer<DisclosureType>("DisclosureType", DisclosureType.entries, DisclosureType.UNKNOWN)

@Serializable(with = VersionTypeSerializer::class)
enum class VersionType(override val wire: String) : WireEnum {
    RELEASE("release"), BETA("beta"), ALPHA("alpha"), UNKNOWN("unknown"),
}
object VersionTypeSerializer : WireEnumSerializer<VersionType>("VersionType", VersionType.entries, VersionType.UNKNOWN)

@Serializable(with = VersionStatusSerializer::class)
enum class VersionStatus(override val wire: String) : WireEnum {
    LISTED("listed"), ARCHIVED("archived"), DRAFT("draft"), UNLISTED("unlisted"), SCHEDULED("scheduled"), UNKNOWN("unknown"),
}
object VersionStatusSerializer : WireEnumSerializer<VersionStatus>("VersionStatus", VersionStatus.entries, VersionStatus.UNKNOWN)

@Serializable(with = DependencyTypeSerializer::class)
enum class DependencyType(override val wire: String) : WireEnum {
    REQUIRED("required"), OPTIONAL("optional"), INCOMPATIBLE("incompatible"), EMBEDDED("embedded"), UNKNOWN("unknown"),
}
object DependencyTypeSerializer : WireEnumSerializer<DependencyType>("DependencyType", DependencyType.entries, DependencyType.UNKNOWN)

@Serializable(with = FileTypeSerializer::class)
enum class FileType(override val wire: String) : WireEnum {
    REQUIRED_RESOURCE_PACK("required-resource-pack"), OPTIONAL_RESOURCE_PACK("optional-resource-pack"),
    SOURCES_JAR("sources-jar"), DEV_JAR("dev-jar"), JAVADOC_JAR("javadoc-jar"), SIGNATURE("signature"), UNKNOWN("unknown"),
}
object FileTypeSerializer : WireEnumSerializer<FileType>("FileType", FileType.entries, FileType.UNKNOWN)

@Serializable(with = UserRoleSerializer::class)
enum class UserRole(override val wire: String) : WireEnum {
    ADMIN("admin"), MODERATOR("moderator"), DEVELOPER("developer"), UNKNOWN("unknown"),
}
object UserRoleSerializer : WireEnumSerializer<UserRole>("UserRole", UserRole.entries, UserRole.UNKNOWN)

@Serializable(with = NotificationTypeSerializer::class)
enum class NotificationType(override val wire: String) : WireEnum {
    PROJECT_UPDATE("project_update"), TEAM_INVITE("team_invite"), STATUS_CHANGE("status_change"),
    MODERATOR_MESSAGE("moderator_message"), UNKNOWN("unknown"),
}
object NotificationTypeSerializer :
    WireEnumSerializer<NotificationType>("NotificationType", NotificationType.entries, NotificationType.UNKNOWN)

@Serializable(with = ReportItemTypeSerializer::class)
enum class ReportItemType(override val wire: String) : WireEnum {
    PROJECT("project"), USER("user"), VERSION("version"), UNKNOWN("unknown"),
}
object ReportItemTypeSerializer : WireEnumSerializer<ReportItemType>("ReportItemType", ReportItemType.entries, ReportItemType.UNKNOWN)

@Serializable(with = ThreadTypeSerializer::class)
enum class ThreadType(override val wire: String) : WireEnum {
    PROJECT("project"), REPORT("report"), DIRECT_MESSAGE("direct_message"), UNKNOWN("unknown"),
}
object ThreadTypeSerializer : WireEnumSerializer<ThreadType>("ThreadType", ThreadType.entries, ThreadType.UNKNOWN)

@Serializable(with = ThreadMessageTypeSerializer::class)
enum class ThreadMessageType(override val wire: String) : WireEnum {
    STATUS_CHANGE("status_change"), TEXT("text"), THREAD_CLOSURE("thread_closure"), DELETED("deleted"), UNKNOWN("unknown"),
}
object ThreadMessageTypeSerializer :
    WireEnumSerializer<ThreadMessageType>("ThreadMessageType", ThreadMessageType.entries, ThreadMessageType.UNKNOWN)

@Serializable(with = GameVersionTypeSerializer::class)
enum class GameVersionType(override val wire: String) : WireEnum {
    RELEASE("release"), SNAPSHOT("snapshot"), ALPHA("alpha"), BETA("beta"), UNKNOWN("unknown"),
}
object GameVersionTypeSerializer :
    WireEnumSerializer<GameVersionType>("GameVersionType", GameVersionType.entries, GameVersionType.UNKNOWN)

@Serializable(with = PayoutWalletSerializer::class)
enum class PayoutWallet(override val wire: String) : WireEnum {
    PAYPAL("paypal"), VENMO("venmo"), UNKNOWN("unknown"),
}
object PayoutWalletSerializer : WireEnumSerializer<PayoutWallet>("PayoutWallet", PayoutWallet.entries, PayoutWallet.UNKNOWN)

@Serializable(with = PayoutWalletTypeSerializer::class)
enum class PayoutWalletType(override val wire: String) : WireEnum {
    EMAIL("email"), PHONE("phone"), USER_HANDLE("user_handle"), UNKNOWN("unknown"),
}
object PayoutWalletTypeSerializer :
    WireEnumSerializer<PayoutWalletType>("PayoutWalletType", PayoutWalletType.entries, PayoutWalletType.UNKNOWN)

// ----- Request-only enums -------------------------------------------------------------------

/** Hash algorithms Modrinth can use to identify files. */
enum class HashAlgorithm(override val wire: String, internal val javaName: String) : WireEnum {
    SHA1("sha1", "SHA-1"), SHA512("sha512", "SHA-512"),
}

/** Sort order of project searches. */
enum class SearchIndex(override val wire: String) : WireEnum {
    RELEVANCE("relevance"), DOWNLOADS("downloads"), FOLLOWS("follows"), NEWEST("newest"), UPDATED("updated"),
}

/** Image formats accepted for project icons, gallery images and avatars. */
enum class ImageFormat(val extension: String, val mimeType: String) {
    PNG("png", "image/png"), JPG("jpg", "image/jpeg"), JPEG("jpeg", "image/jpeg"), BMP("bmp", "image/bmp"),
    GIF("gif", "image/gif"), WEBP("webp", "image/webp"), SVG("svg", "image/svg"), SVGZ("svgz", "image/svgz"),
    RGB("rgb", "image/rgb");

    companion object {
        /** Finds the format for a file name such as `logo.png`, or `null` if unsupported. */
        fun fromFileName(name: String): ImageFormat? {
            val ext = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { it.extension == ext }
        }
    }
}

/** The ten permission bits of a team member (see [TeamMember.permissionSet]). */
enum class TeamPermission {
    UPLOAD_VERSION, DELETE_VERSION, EDIT_DETAILS, EDIT_BODY, MANAGE_INVITES,
    REMOVE_MEMBER, EDIT_MEMBER, DELETE_PROJECT, VIEW_ANALYTICS, VIEW_PAYOUTS;

    /** The bit of this permission inside the bitfield. */
    val bit: Long get() = 1L shl ordinal
}
