package io.github.revocx35.tiktoklogger.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * Kotlin mirror of the server↔client contract in tiktok_logger's `shared/api.d.ts`. Keep both in sync.
 * Timestamps are Unix epoch milliseconds. Unknown enum values fall back to a default
 * (see [ApiJson]) so a newer server never crashes an older app.
 */

val ApiJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = false
}

@Serializable
data class ApiErrorBody(val error: ApiErrorDetail? = null)

@Serializable
data class ApiErrorDetail(val code: String = "http_error", val message: String = "", val retryAfter: Int? = null)

/* ------------------------------------------------------------------ state */

@Serializable
enum class TtState {
    @SerialName("idle") Idle,
    @SerialName("starting") Starting,
    @SerialName("login") Login,
    @SerialName("challenge") Challenge,
    @SerialName("syncing") Syncing,
    @SerialName("ready") Ready,
    @SerialName("error") Error,
}

@Serializable
data class TtMe(val id: String, val username: String? = null, val name: String? = null)

@Serializable
data class SyncProgress(val phase: String = "history", val chatsDone: Int = 0, val chatsTotal: Int = 0)

@Serializable
data class TtStatus(
    val state: TtState = TtState.Idle,
    val detail: String? = null,
    val me: TtMe? = null,
    val sync: SyncProgress? = null,
    val mediaQueue: Int = 0,
    val lastEventAt: Long? = null,
    val since: Long = 0,
) {
    val connected: Boolean get() = state == TtState.Ready || state == TtState.Syncing
    val needsLogin: Boolean get() = state == TtState.Login || state == TtState.Challenge
}

@Serializable
data class AppState(
    val hasOwner: Boolean = false,
    val authenticated: Boolean = false,
    val onboardingComplete: Boolean = false,
    val csrfToken: String? = null,
    val username: String? = null,
    val totpEnabled: Boolean? = null,
    val tt: TtStatus? = null,
    /** Authenticated only. The admin (the first account) manages the other users. */
    val role: UserRole = UserRole.User,
)

@Serializable
enum class UserRole {
    @SerialName("admin") Admin,
    @SerialName("user") User,
}

/* -------------------------------------------------------------------- auth */

@Serializable data class SignupRequest(val setupToken: String, val username: String, val password: String)
@Serializable data class SignupResponse(val recoveryKey: String)
@Serializable data class LoginRequest(val username: String, val password: String, val totp: String? = null)
@Serializable
data class LoginResponse(
    val ok: Boolean = false,
    val needTotp: Boolean? = null,
    /** The password was the temporary one an admin issued: the user must choose their own ([ApiClient.claim]). */
    val mustChangePassword: Boolean? = null,
    /** With [mustChangePassword]: a reset of an existing account, so the claim needs its recovery key. */
    val needRecoveryKey: Boolean? = null,
)
@Serializable data class ClaimRequest(val username: String, val password: String, val newPassword: String, val recoveryKey: String? = null)
@Serializable data class ClaimResponse(val recoveryKey: String)
@Serializable data class RecoverRequest(val username: String, val recoveryKey: String, val newPassword: String)
@Serializable data class RecoverResponse(val recoveryKey: String)
@Serializable data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class SessionInfo(
    val id: String,
    val current: Boolean = false,
    val createdAt: Long = 0,
    val lastSeenAt: Long = 0,
    val expiresAt: Long = 0,
    val ip: String? = null,
    val userAgent: String? = null,
)

@Serializable data class TotpSetupResponse(val secret: String, val otpauthUrl: String)
@Serializable data class TotpEnableRequest(val code: String, val password: String)
@Serializable data class TotpDisableRequest(val password: String, val code: String)
@Serializable data class RotateRecoveryKeyRequest(val password: String, val totp: String? = null)
@Serializable data class RotateRecoveryKeyResponse(val recoveryKey: String)
@Serializable data class VncCredentials(val password: String)
@Serializable data class OkResponse(val ok: Boolean = true)
@Serializable data class ForceRequest(val force: Boolean? = null)
/** `POST /api/tt/session`: log in with a session (cookies) copied from the owner's own browser. */
@Serializable data class ImportSessionRequest(val cookies: String)

/* -------------------------------------------------------------- chats etc. */

@Serializable
enum class ChatKind {
    @SerialName("user") User,
    @SerialName("group") Group,
}

@Serializable
data class ChatSummary(
    val id: String,
    val kind: ChatKind = ChatKind.User,
    val name: String = "",
    /** The other person's TikTok username in one-to-one chats. */
    val username: String? = null,
    val avatarUrl: String? = null,
    val lastTs: Long? = null,
    val lastMessage: MessagePreview? = null,
    /** Message requests and other non-primary folders. */
    val folder: String? = null,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val removed: Boolean = false,
    val messageCount: Int = 0,
    val deletedCount: Int = 0,
)

@Serializable
data class MessagePreview(
    val id: String,
    val type: MessageType = MessageType.Unknown,
    val fromMe: Boolean = false,
    val senderName: String? = null,
    val text: String? = null,
    val deleted: Boolean = false,
    val ts: Long = 0,
)

/** text · image · video · gif · voice · sticker · share (post/reel/story/profile/link) · music · system · view_once · unknown */
@Serializable
enum class MessageType {
    @SerialName("text") Text,
    @SerialName("image") Image,
    @SerialName("video") Video,
    @SerialName("gif") Gif,
    @SerialName("voice") Voice,
    @SerialName("sticker") Sticker,
    @SerialName("share") Share,
    @SerialName("music") Music,
    @SerialName("system") System,
    @SerialName("view_once") ViewOnce,
    @SerialName("unknown") Unknown,
}

@Serializable
enum class MediaStatus {
    @SerialName("none") None,
    @SerialName("pending") Pending,
    @SerialName("downloaded") Downloaded,
    @SerialName("failed") Failed,
    @SerialName("too_large") TooLarge,
    @SerialName("skipped") Skipped,
    @SerialName("view_once") ViewOnce,
    @SerialName("unavailable") Unavailable,
}

@Serializable
data class MediaInfo(
    val status: MediaStatus = MediaStatus.None,
    val url: String? = null,
    val mime: String? = null,
    val filename: String? = null,
    val size: Long? = null,
    val width: Double? = null,
    val height: Double? = null,
    val durationSec: Double? = null,
    /** Not sent by tiktok_logger (kept so the shared media UI compiles; always null). */
    val thumbDataUrl: String? = null,
)

@Serializable
data class QuotedSnapshot(
    val id: String? = null,
    val senderName: String? = null,
    val fromMe: Boolean = false,
    val type: MessageType = MessageType.Unknown,
    val text: String? = null,
)

@Serializable data class Reaction(val senderId: String, val senderName: String? = null, val emoji: String, val ts: Long = 0, val fromMe: Boolean = false)

/** A shared post/reel/story/profile/link (TikTok's "XMA" attachments). */
@Serializable
data class ShareInfo(
    val kind: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val caption: String? = null,
    val url: String? = null,
    val eyebrow: String? = null,
)

@Serializable data class MusicInfo(val title: String? = null, val artist: String? = null)
@Serializable data class Mention(val id: String, val name: String? = null)
@Serializable data class AlbumPos(val index: Int = 0, val count: Int = 1)

@Serializable
data class Message(
    val id: String,
    val chatId: String,
    val senderId: String? = null,
    val senderName: String? = null,
    val senderUsername: String? = null,
    val fromMe: Boolean = false,
    val ts: Long = 0,
    val type: MessageType = MessageType.Unknown,
    val text: String? = null,
    val media: MediaInfo? = null,
    val quoted: QuotedSnapshot? = null,
    val share: ShareInfo? = null,
    val music: MusicInfo? = null,
    val mentions: List<Mention> = emptyList(),
    val forwarded: Boolean = false,
    val album: AlbumPos? = null,
    /** Disappearing message: when TikTok removes it. */
    val expiresAt: Long? = null,
    /** 1 sent · 3 seen (own messages only). */
    val ack: Int? = null,
    val reactions: List<Reaction> = emptyList(),
    val edited: Boolean = false,
    val editedAt: Long? = null,
    val editCount: Int = 0,
    /** Unsent by the sender (or gone from TikTok): the content above is the logged copy. */
    val deletedAt: Long? = null,
    /** "sender" (unsent live) · "missing" (gone, noticed by a re-check). */
    val deletedBy: String? = null,
    val source: String = "live",
    val capturedAt: Long = 0,
)

@Serializable
data class MessagePage(val messages: List<Message> = emptyList(), val nextBefore: String? = null, val nextAfter: String? = null)

@Serializable data class MessageEdit(val body: String? = null, val capturedAt: Long = 0)

@Serializable data class ChatRef(val id: String, val name: String = "", val kind: ChatKind = ChatKind.User)
@Serializable data class DeletedFeedItem(val chat: ChatRef, val message: Message)
@Serializable data class DeletedFeedPage(val items: List<DeletedFeedItem> = emptyList(), val nextBefore: String? = null)
@Serializable data class MediaFeedItem(val chat: ChatRef, val message: Message)
@Serializable data class MediaFeedPage(val items: List<MediaFeedItem> = emptyList(), val cursor: String = "0", val more: Boolean = false)
@Serializable data class SearchHit(val chat: ChatRef, val message: Message)
@Serializable data class SearchResponse(val hits: List<SearchHit> = emptyList(), val truncated: Boolean = false)

/* ------------------------------------------------------------------ events */

@Serializable
sealed class ServerEvent {
    @Serializable @SerialName("ig_state")
    data class TtStateChanged(val status: TtStatus) : ServerEvent()

    @Serializable @SerialName("message")
    data class NewMessage(val chatId: String, val messageId: String) : ServerEvent()

    @Serializable @SerialName("message_update")
    data class MessageUpdate(val chatId: String, val messageId: String, val reason: String = "") : ServerEvent()

    @Serializable @SerialName("chat_update")
    data class ChatUpdate(val chatId: String) : ServerEvent()

    @Serializable @SerialName("sync_progress")
    data class SyncProgressChanged(val sync: SyncProgress? = null) : ServerEvent()

    @Serializable @SerialName("session_revoked")
    data object SessionRevoked : ServerEvent()
}

/* ---------------------------------------------------------------- settings */

@Serializable
data class Settings(
    val downloadHistoryMedia: Boolean = true,
    val mediaMaxMb: Int = 100,
    val historyPerChat: Int = 100,
    val readReceipts: Boolean = false,
    val sessionRefresh: Boolean = true,
    val sessionRefreshHours: Int = 2,
    /** Re-read the newest conversations this often (minutes) to notice messages deleted on TikTok. */
    val reconcileMinutes: Int = 10,
)

@Serializable
data class SettingsPatch(
    val downloadHistoryMedia: Boolean? = null,
    val mediaMaxMb: Int? = null,
    val historyPerChat: Int? = null,
    val readReceipts: Boolean? = null,
    val sessionRefresh: Boolean? = null,
    val sessionRefreshHours: Int? = null,
    val reconcileMinutes: Int? = null,
)

/* ----------------------------------------------------------------- sending */

@Serializable data class SendTextRequest(val text: String, val quotedId: String? = null)
@Serializable data class SendResult(val id: String? = null)
@Serializable data class UploadResponse(val uploadId: String, val size: Long = 0)

/** auto: photo/video/audio by type · voice: voice message */
@Serializable
enum class SendMediaKind {
    @SerialName("auto") Auto,
    @SerialName("voice") Voice,
}

@Serializable data class SendMediaRequest(val uploadId: String, val kind: SendMediaKind, val quotedId: String? = null)
@Serializable data class ReactRequest(val emoji: String)
@Serializable data class EditRequest(val text: String)

@Serializable data class AuditEntry(val id: Long, val ts: Long = 0, val event: String = "", val ip: String? = null, val detail: String? = null)
@Serializable data class WipeRequest(val password: String, val totp: String? = null)


/* --------------------------------------------------------------------- feed */
// TikTok's For You, read through the server's browser. Video URLs are app URLs (/api/feed/media/<ref>) that stream
// through the server: the phone never talks to TikTok or its CDN.

@Serializable
data class FeedAuthor(
    val username: String? = null,
    val name: String? = null,
    val avatar: String? = null,
    /** Whether the owner follows the author (null = TikTok did not say). Server v1.15. */
    val following: Boolean? = null,
)

@Serializable data class FeedStats(val likes: Long? = null, val comments: Long? = null, val shares: Long? = null, val plays: Long? = null)

@Serializable
data class FeedVideo(
    val src: String? = null,
    val poster: String? = null,
    val muted: Boolean = false,
    val playing: Boolean = false,
    /** WebVTT caption tracks (app URLs), TikTok's own auto-captions. Server v1.15. */
    val captions: List<FeedCaption> = emptyList(),
    /** App URL that downloads the video as a file. Server v1.15. */
    val download: String? = null,
)

@Serializable data class FeedCaption(val lang: String = "und", val src: String)

@Serializable
data class FeedItem(
    val id: String,
    val url: String = "",
    val author: FeedAuthor = FeedAuthor(),
    val caption: String? = null,
    val music: String? = null,
    val stats: FeedStats = FeedStats(),
    val liked: Boolean = false,
    val video: FeedVideo? = null,
    /** The owner's repost (null = not known yet). Server v1.15. */
    val reposted: Boolean? = null,
    /** False when the author turned reposts off. Server v1.15. */
    val canRepost: Boolean = true,
)

@Serializable data class FeedCommentAuthor(val username: String? = null, val name: String? = null)

@Serializable
data class FeedComment(
    val id: String,
    val author: FeedCommentAuthor = FeedCommentAuthor(),
    val text: String = "",
    val likes: Long? = null,
    val replies: List<FeedComment> = emptyList(),
    /** The owner's like on this comment. Server v1.15. */
    val liked: Boolean = false,
    /** Replies in total (`replies` holds the first few). Server v1.15. */
    val replyCount: Long? = null,
)

@Serializable data class FeedReplyPage(val comments: List<FeedComment> = emptyList(), val cursor: String? = null, val more: Boolean = false)
@Serializable data class FeedReplyRequest(val text: String, val toReply: String? = null)
@Serializable data class FeedCommentLikeRequest(val like: Boolean)
@Serializable data class FeedRepostRequest(val repost: Boolean)
@Serializable data class FeedRepostResponse(val reposted: Boolean)
@Serializable data class FollowRequest(val follow: Boolean)
@Serializable data class FollowResponse(val following: Boolean)

/* ----------------------------------------------------------------- profiles */
// TikTok accounts, read through the server's browser (server v1.15). Any video of a loaded list works with the
// /api/feed/:id/* calls (like, comments, repost, share, download).

@Serializable data class ProfileStats(val followers: Long? = null, val following: Long? = null, val likes: Long? = null, val videos: Long? = null)

@Serializable
data class TtProfile(
    val id: String,
    val username: String,
    val name: String? = null,
    val avatar: String? = null,
    val bio: String? = null,
    val link: String? = null,
    val verified: Boolean = false,
    val private: Boolean = false,
    val me: Boolean = false,
    val following: Boolean? = null,
    val friends: Boolean = false,
    val stats: ProfileStats = ProfileStats(),
    /** "videos", "reposts", "liked", "favorites" — what can be opened. */
    val tabs: List<String> = emptyList(),
    val url: String = "",
)

@Serializable data class ProfileVideoPage(val items: List<FeedItem> = emptyList(), val cursor: String? = null, val more: Boolean = false)

@Serializable data class FeedItemResponse(val item: FeedItem? = null)
@Serializable data class FeedStepRequest(val dir: String)
/** `GET /api/feed/window` and `POST /api/feed/goto`: the video in view ([current]) and the ones after it. */
@Serializable data class FeedWindowResponse(val items: List<FeedItem> = emptyList(), val current: String? = null)
@Serializable data class FeedGotoRequest(val id: String)
@Serializable data class FeedLikeRequest(val like: Boolean)
@Serializable data class FeedLikeResponse(val liked: Boolean = false)
@Serializable data class FeedCommentRequest(val text: String)
@Serializable data class FeedCommentPage(val comments: List<FeedComment> = emptyList())

/* --------------------------------------------------------- user management */
// Served by the gateway under /api/admin/* (admin only): names, status and ports, never anyone's messages.

@Serializable
enum class UserStatus {
    @SerialName("pending") Pending,
    @SerialName("reset") Reset,
    @SerialName("active") Active,
    @SerialName("unknown") Unknown,
}

@Serializable
data class AdminUser(
    val id: Int,
    val username: String,
    val role: UserRole = UserRole.User,
    val disabled: Boolean = false,
    /** Port the user signs in on; null = the default port. */
    val port: Int? = null,
    val createdAt: Long = 0,
    val lastLoginAt: Long? = null,
    val status: UserStatus = UserStatus.Unknown,
    /** State of the user's TikTok link; null when the user's worker could not be asked. */
    val tt: TtState? = null,
    /** The admin's TikTok session schedule for this user; null when the worker could not be asked. */
    val ttSchedule: TtScheduleView? = null,
)

@Serializable
enum class TtScheduleMode {
    @SerialName("on") On,
    @SerialName("off") Off,
    @SerialName("scheduled") Scheduled,
}

@Serializable
enum class TtPhase {
    @SerialName("on") On,
    @SerialName("off") Off,
}

/** [mode] On = always running, Off = browser shut down, Scheduled = off for [offMinutes] then on for [onMinutes]. */
@Serializable
data class TtScheduleView(
    val mode: TtScheduleMode = TtScheduleMode.On,
    val offMinutes: Int = 240,
    val onMinutes: Int = 20,
    val randomize: Boolean = false,
    val offJitterMinutes: Int = 30,
    val onJitterMinutes: Int = 5,
    val phase: TtPhase = TtPhase.On,
    /** When the current phase ends (ms since epoch); null unless scheduled. */
    val phaseUntil: Long? = null,
)

@Serializable
data class AdminPort(
    val port: Int,
    /** The browser origin on this port; null = derived from the Host header. */
    val origin: String? = null,
    val usernames: List<String> = emptyList(),
)

@Serializable
data class AdminOverview(
    val currentUserId: Int,
    val users: List<AdminUser> = emptyList(),
    val defaultPort: Int = 0,
    val defaultOrigin: String? = null,
    val ports: List<AdminPort> = emptyList(),
    val availablePorts: List<Int> = emptyList(),
    val maxUsers: Int = 0,
)

@Serializable data class CreateUserResponse(val user: AdminUser, val temporaryPassword: String)

@Serializable
enum class ResetMode {
    /** Keep the data: the user needs their recovery key. */
    @SerialName("recovery") Recovery,
    /** Delete everything of the account and start over. */
    @SerialName("wipe") Wipe,
}

/** 'new' = the user had not signed in yet, so it was only a fresh temporary password. */
@Serializable
enum class ResetOutcome {
    @SerialName("recovery") Recovery,
    @SerialName("wipe") Wipe,
    @SerialName("new") New,
}

@Serializable data class ResetUserResponse(val temporaryPassword: String, val mode: ResetOutcome = ResetOutcome.New)

@Serializable
data class AdminAuditEntry(
    val id: Long = 0,
    val ts: Long = 0,
    val event: String = "",
    val actor: String? = null,
    val target: String? = null,
    val ip: String? = null,
    val detail: String? = null,
)

/* ----------------------------------------------------------------- stories */

/** One account whose stories were logged (the web UI's Stories page shows these in gradient rings). */
@Serializable
data class StoryAuthor(
    val id: String,
    val username: String? = null,
    val name: String? = null,
    val avatarUrl: String? = null,
    val count: Int = 0,
    val latest: Long? = null,
)

/**
 * One logged story. [url] is a server media url (`/api/media/<id>`) and is only present once the media is stored;
 * `?download=1` on it answers an attachment named `story_@user_<date>.<ext>`.
 */
@Serializable
data class StoryItem(
    val id: String,
    val userId: String = "",
    val username: String? = null,
    val name: String? = null,
    val type: String = "video",
    val takenAt: Long = 0,
    val expiresAt: Long? = null,
    val status: String = "pending",
    val url: String? = null,
    /** The media row behind [url]: what a saved file and the ZIP endpoint are keyed by. */
    val mediaId: Long? = null,
    val mime: String? = null,
    val likes: Long? = null,
    val plays: Long? = null,
) {
    val isVideo: Boolean get() = type == "video"
    /** Downloaded and playable; a story is stored a few seconds after it is first seen. */
    val ready: Boolean get() = url != null && status == "downloaded"
}

@Serializable
data class StoryPage(val items: List<StoryItem> = emptyList(), val nextBefore: Long? = null)

/** `GET /api/stories/status`: the schedule and what is stored. */
@Serializable
data class StoryStatus(
    val logging: Boolean = false,
    val lastCheckAt: Long? = null,
    val nextCheckAt: Long? = null,
    val lastResult: String? = null,
    val authors: Int = 0,
    val items: Int = 0,
    val pending: Int = 0,
    val downloaded: Int = 0,
)

/* ------------------------------------------------------------ auto messages / streak keeper (server v1.17) */

@Serializable
enum class AutoMessageUnit {
    @SerialName("seconds") Seconds,
    @SerialName("minutes") Minutes,
    @SerialName("hours") Hours,
    @SerialName("days") Days;

    val wire: String get() = name.lowercase()
    val seconds: Long get() = when (this) { Seconds -> 1; Minutes -> 60; Hours -> 3600; Days -> 86400 }
}

/**
 * The server's `AutoMessageSchedule` union, flattened: [kind] "times" uses [times] ("HH:MM") and [days] (0 = Sunday);
 * "interval" uses [every] [unit]. Unknown kinds read as "times" with no times (shown, not editable).
 */
@Serializable
data class AutoMessageSchedule(
    val kind: String = "times",
    val times: List<String> = emptyList(),
    val days: List<Int> = emptyList(),
    val every: Int = 1,
    val unit: AutoMessageUnit = AutoMessageUnit.Hours,
)

@Serializable
enum class AutoMessageStatus {
    @SerialName("sent") Sent,
    @SerialName("partial") Partial,
    @SerialName("skipped") Skipped,
    @SerialName("failed") Failed,
    @SerialName("waiting") Waiting,
    Unknown,
}

@Serializable
data class AutoMessage(
    val id: String,
    val name: String = "",
    val enabled: Boolean = true,
    val chatIds: List<String> = emptyList(),
    val messages: List<String> = emptyList(),
    val schedule: AutoMessageSchedule = AutoMessageSchedule(),
    val timeZone: String = "UTC",
    val jitterSeconds: Int = 0,
    val skipIfSentToday: Boolean = false,
    val nextRunAt: Long? = null,
    val lastRunAt: Long? = null,
    val lastStatus: AutoMessageStatus? = null,
    val lastDetail: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

@Serializable
data class AutoMessageRun(
    val jobId: String,
    val at: Long,
    val chatId: String,
    val status: AutoMessageStatus = AutoMessageStatus.Unknown,
    val detail: String? = null,
)

@Serializable
data class AutoMessageList(
    val jobs: List<AutoMessage> = emptyList(),
    val runs: List<AutoMessageRun> = emptyList(),
    val sessionMode: TtScheduleMode = TtScheduleMode.On,
    val sendsPerHour: Int = 0,
    val maxSendsPerHour: Int = 240,
)

/** What the app sends to create/replace a job (built by hand: the server's schema is strict and needs every field). */
data class AutoMessageInput(
    val name: String,
    val enabled: Boolean,
    val chatIds: List<String>,
    val messages: List<String>,
    val schedule: AutoMessageSchedule,
    val timeZone: String,
    val jitterSeconds: Int,
    val skipIfSentToday: Boolean,
)
