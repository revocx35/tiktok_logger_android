package io.github.revocx35.tiktoklogger

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.revocx35.tiktoklogger.core.ChatSummary
import io.github.revocx35.tiktoklogger.core.DeletedFeedItem
import io.github.revocx35.tiktoklogger.core.Formatter
import io.github.revocx35.tiktoklogger.core.Message
import io.github.revocx35.tiktoklogger.core.SearchHit
import io.github.revocx35.tiktoklogger.core.SearchResponse
import io.github.revocx35.tiktoklogger.ui.BottomRail
import io.github.revocx35.tiktoklogger.ui.LocalFormatter
import io.github.revocx35.tiktoklogger.ui.NoMessageActions
import io.github.revocx35.tiktoklogger.ui.SideRail
import io.github.revocx35.tiktoklogger.ui.Tab
import io.github.revocx35.tiktoklogger.ui.screens.AuthActions
import io.github.revocx35.tiktoklogger.ui.screens.ChatFilter
import io.github.revocx35.tiktoklogger.ui.screens.ChatListPane
import io.github.revocx35.tiktoklogger.ui.screens.ChatListState
import io.github.revocx35.tiktoklogger.ui.screens.ChatPane
import io.github.revocx35.tiktoklogger.ui.screens.ChatScroll
import io.github.revocx35.tiktoklogger.ui.screens.ChatState
import io.github.revocx35.tiktoklogger.ui.screens.DeletedScreen
import io.github.revocx35.tiktoklogger.ui.screens.DeletedState
import io.github.revocx35.tiktoklogger.ui.screens.LoginScreen
import io.github.revocx35.tiktoklogger.ui.screens.ProfileContent
import io.github.revocx35.tiktoklogger.ui.screens.FeedActionRail
import io.github.revocx35.tiktoklogger.ui.screens.FeedPlayerRow
import io.github.revocx35.tiktoklogger.ui.screens.LoginStep
import io.github.revocx35.tiktoklogger.ui.screens.AdminDeps
import io.github.revocx35.tiktoklogger.ui.screens.AdminPage
import io.github.revocx35.tiktoklogger.core.AdminOverview
import io.github.revocx35.tiktoklogger.core.AdminPort
import io.github.revocx35.tiktoklogger.core.AdminUser
import io.github.revocx35.tiktoklogger.core.ApiClient
import io.github.revocx35.tiktoklogger.core.TtState
import io.github.revocx35.tiktoklogger.core.UserRole
import io.github.revocx35.tiktoklogger.core.UserStatus
import io.github.revocx35.tiktoklogger.core.parseServerUrl
import okhttp3.OkHttpClient
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import io.github.revocx35.tiktoklogger.ui.screens.SearchScreen
import io.github.revocx35.tiktoklogger.ui.screens.SetupRecoveryScreen
import io.github.revocx35.tiktoklogger.ui.screens.SignupScreen
import io.github.revocx35.tiktoklogger.ui.theme.Wa
import io.github.revocx35.tiktoklogger.ui.theme.WaTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

private class FakeChatList(override val chats: List<ChatSummary>?) : ChatListState {
    override val error: String? = null
    override var query by mutableStateOf("")
    override var filter by mutableStateOf(ChatFilter.All)
}

private class FakeChat(override val chat: ChatSummary?, override val messages: List<Message>, override val highlight: String? = null) : ChatState {
    override val chatId: String = chat?.id ?: "x"
    override val nextBefore: String? = null
    override val nextAfter: String? = null
    override val loading = false
    override val loadingOlder = false
    override var error: String? = null
    override var searchOpen = false
    override var searchQuery = ""
    override val hits: List<SearchHit>? = null
    override val scroll: SharedFlow<ChatScroll> = MutableSharedFlow()
    override fun loadOlder() = Unit
    override fun loadNewer() = Unit
    override fun jump(messageId: String) = Unit
    override fun runSearch() = Unit
}

private class FakeDeleted(override val items: List<DeletedFeedItem>?) : DeletedState {
    override val next: String? = "more"
    override val error: String? = null
    override val busy = false
    override fun load(more: Boolean) = Unit
}

/** Records what the UI asked to send (nothing is sent in screenshot tests). */
class FakeSender : io.github.revocx35.tiktoklogger.ui.MessageSender {
    val calls = mutableListOf<String>()
    override suspend fun sendText(chatId: String, text: String, quotedId: String?) { calls += "text:$text:$quotedId" }
    override suspend fun sendFile(chatId: String, file: io.github.revocx35.tiktoklogger.ui.OutgoingFile, kind: io.github.revocx35.tiktoklogger.core.SendMediaKind, caption: String?, quotedId: String?) { calls += "file:$kind" }
    override suspend fun react(messageId: String, emoji: String) { calls += "react:$emoji" }
    override suspend fun unsend(messageId: String) { calls += "unsend" }
    override suspend fun edit(messageId: String, text: String) { calls += "edit:$text" }
    override suspend fun markRead(chatId: String) { calls += "read" }
    override suspend fun readReceipts(): Boolean = false
}

/** Every page the admin sees in the wide sidebar. */
private val phoneTabs = Tab.entries.toList()

private val noAuth = AuthActions({ _, _, _ -> }, { _, _, _ -> LoginStep.Done }, { _, _, _ -> }, { _, _, _, _ -> })

/**
 * Renders the main screens with sample data (JVM, Robolectric native graphics) so the design can be
 * compared with the web UI's screenshots. Record with `./gradlew :app:recordRoborazziDebug`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            WaTheme(dark) {
                CompositionLocalProvider(LocalFormatter provides Formatter(Locale.US, SampleData.zone, use24h = false)) {
                    Box(Modifier.fillMaxSize().background(Wa.colors.bg)) { content() }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    private val aliSummary get() = SampleData.chats.first { it.id == SampleData.ALI }
    private val groupSummary get() = SampleData.chats.first { it.id == SampleData.GROUP }

    @Test
    fun phoneChatList() = shot("phone_chats") {
        Column(Modifier.fillMaxSize()) {
            ChatListPane(FakeChatList(SampleData.chats), null, {}, {}, Modifier.weight(1f).fillMaxWidth())
            BottomRail(Tab.Chats, SampleData.ready, false, false, {}) {}
        }
    }

    @Test
    fun phoneChatListDark() = shot("phone_chats_dark", dark = true) {
        Column(Modifier.fillMaxSize()) {
            ChatListPane(FakeChatList(SampleData.chats), null, {}, {}, Modifier.weight(1f).fillMaxWidth())
            BottomRail(Tab.Chats, SampleData.ready, false, false, {}) {}
        }
    }

    @Test
    fun phoneChat() = shot("phone_chat_ali") {
        ChatPane(FakeChat(aliSummary, SampleData.aliChat), {}, false, NoMessageActions, Modifier.fillMaxSize())
    }

    @Test
    fun phoneChatDark() = shot("phone_chat_ali_dark", dark = true) {
        ChatPane(FakeChat(aliSummary, SampleData.aliChat), {}, false, NoMessageActions, Modifier.fillMaxSize())
    }

    @Test
    fun phoneChatComposer() = shot("phone_chat_composer") {
        CompositionLocalProvider(io.github.revocx35.tiktoklogger.ui.LocalSender provides FakeSender()) {
            ChatPane(FakeChat(aliSummary, SampleData.aliChat), {}, false, NoMessageActions, Modifier.fillMaxSize())
        }
    }

    @Test
    fun phoneMessageMenu() = shot("phone_message_menu") {
        val msg = SampleData.aliChat.last { it.fromMe && it.text != null }.copy(ts = System.currentTimeMillis())
        io.github.revocx35.tiktoklogger.ui.components.MessageMenu(msg, true, {}, {}, {}, {}, null, {})
    }

    @Test
    fun phoneChatSelecting() = shot("phone_chat_selecting") {
        val selection = io.github.revocx35.tiktoklogger.ui.MessageSelection().apply { selectAll(SampleData.aliChat) }
        ChatPane(FakeChat(aliSummary, SampleData.aliChat), {}, false, NoMessageActions, Modifier.fillMaxSize(), selection)
    }

    @Test
    fun phoneGroup() = shot("phone_chat_group") {
        ChatPane(FakeChat(groupSummary, SampleData.groupChat, highlight = null), {}, false, NoMessageActions, Modifier.fillMaxSize())
    }

    @Test
    fun phoneDeleted() = shot("phone_deleted") {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { DeletedScreen(FakeDeleted(SampleData.deleted)) { _, _ -> } }
            BottomRail(Tab.Deleted, SampleData.ready, false, false, {}) {}
        }
    }

    @Test
    fun phoneSearch() = shot("phone_search") {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { SearchScreen("plan", {}, SearchResponse(SampleData.hits, false), null, false, {}, { _, _ -> }) }
            BottomRail(Tab.Search, SampleData.ready, false, false, {}) {}
        }
    }

    private val sampleProfile = io.github.revocx35.tiktoklogger.core.TtProfile(
        id = "1",
        username = "creator",
        name = "Creator Name",
        bio = "Photographer · Istanbul\nNew video every Friday",
        link = "https://example.com/me",
        verified = true,
        following = false,
        stats = io.github.revocx35.tiktoklogger.core.ProfileStats(followers = 1_530_000, following = 210, likes = 42_000_000, videos = 312),
        tabs = listOf("videos", "reposts"),
        url = "https://www.tiktok.com/@creator",
    )
    private val sampleVideos = (1..9).map {
        io.github.revocx35.tiktoklogger.core.FeedItem(id = "76$it", stats = io.github.revocx35.tiktoklogger.core.FeedStats(plays = 1_200_000L + it))
    }

    /** v1.15: someone's profile — header, follow button, stats, bio, the Videos/Reposts tabs and the grid. */
    @Test
    fun phoneProfile() = shot("phone_profile") {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                ProfileContent(sampleProfile, sampleVideos, "videos", false, false, null, false, { null }, null, {}, {}, {}, {}, {})
            }
            BottomRail(Tab.Profile, SampleData.ready, false, false, {}) {}
        }
    }

    /** The owner's own profile has all four lists and no follow button. */
    @Test
    fun phoneMyProfileDark() = shot("phone_profile_me_dark", dark = true) {
        ProfileContent(
            sampleProfile.copy(username = "owner.account", me = true, following = null, verified = false, tabs = listOf("videos", "reposts", "liked", "favorites")),
            sampleVideos.take(5), "liked", false, false, null, false, { null }, null, null, {}, {}, {}, {},
        )
    }

    /** v1.15 feed controls: follow badge, repost, save, and the player row (seek, speed, captions). */
    @Test
    fun phoneFeedControls() = shot("phone_feed_controls") {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
            FeedActionRail(
                likes = 12_300, commentsCount = 456, liked = true, muted = true, fit = false,
                onLike = {}, onComments = {}, onSend = {}, onToggleFit = {}, onToggleMute = {}, onRefresh = null,
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(end = 8.dp, bottom = 90.dp),
                author = io.github.revocx35.tiktoklogger.core.FeedAuthor("creator", "Creator", null, following = false),
                reposted = true, canRepost = true, onRepost = {}, onSave = {}, onAuthor = {}, onFollow = {},
            )
            Box(Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(start = 14.dp, end = 76.dp, bottom = 20.dp)) {
                FeedPlayerRow(true, 12_000, 47_000, 1.5f, true, true, {}, {}, {}, {}, {})
            }
        }
    }

    @Test
    fun phoneLogin() = shot("phone_login") { LoginScreen(noAuth, {}, onChangeServer = {}) }

    @Test
    fun phoneSignupDark() = shot("phone_signup_dark", dark = true) { SignupScreen(noAuth, onChangeServer = {}) }

    @Test
    fun phoneRecoveryKey() = shot("phone_recovery_key") { SetupRecoveryScreen("ABCD-EFGH-IJKL-MNOP-QRST-UVWX-YZ23-4567-ABCD-EFGH-IJKL-MNOP-QR") {} }

    @Config(qualifiers = "w1280dp-h800dp-mdpi")
    @Test
    fun tabletTwoPane() = shot("tablet_two_pane") {
        Row(Modifier.fillMaxSize()) {
            SideRail(Tab.Chats, SampleData.ready, phoneTabs, {}) {}
            ChatListPane(FakeChatList(SampleData.chats), SampleData.ALI, {}, {}, Modifier.widthIn(min = 300.dp, max = 440.dp).width(400.dp).fillMaxHeight())
            Box(Modifier.width(1.dp).fillMaxHeight().background(Wa.colors.border))
            ChatPane(FakeChat(aliSummary, SampleData.aliChat), null, true, NoMessageActions, Modifier.weight(1f).fillMaxHeight())
        }
    }

    private fun adminDeps() = AdminDeps(ApiClient(OkHttpClient(), parseServerUrl("https://ig.example.com")!!), "owner", false)

    private fun adminOverview() = AdminOverview(
        currentUserId = 1,
        users = listOf(
            AdminUser(1, "owner", UserRole.Admin, port = null, status = UserStatus.Active, tt = TtState.Ready),
            AdminUser(2, "friend", UserRole.User, port = 8101, status = UserStatus.Pending, tt = TtState.Login),
        ),
        defaultPort = 8080,
        defaultOrigin = "https://ig.example.com",
        ports = listOf(AdminPort(8101, null, listOf("friend"))),
        availablePorts = listOf(8101, 8102),
        maxUsers = 10,
    )

    @Test
    fun adminUsersScreen() = shot("admin_users") {
        AdminPage(adminDeps(), adminOverview(), null, {}, emptyList(), null)
    }

    @Test
    fun adminUsersPhoneShowsUsersTabAndPort() {
        compose.setContent {
            WaTheme(dark = false) { AdminPage(adminDeps(), adminOverview(), null, {}, emptyList(), null) }
        }
        compose.onNodeWithText("Signed in as owner (admin)").assertExists()
        compose.onNodeWithText("friend").assertExists()
        compose.onNodeWithText("Waiting for first sign-in").assertExists()
        compose.onNodeWithText("Signs in at https://ig.example.com:8101", substring = true).assertExists()
    }

    @Test
    fun loginWithATemporaryPasswordAsksForANewOne() {
        val claimAuth = AuthActions(
            { _, _, _ -> },
            { _, _, _ -> LoginStep.Claim(false) },
            { _, _, _ -> },
            { _, _, _, _ -> },
        )
        compose.setContent { WaTheme(dark = false) { LoginScreen(claimAuth, {}, onChangeServer = {}) } }
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("friend")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("Temp-Password-Issued-By-Admin")
        compose.onNode(hasText("Log in") and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Choose your own password").assertExists()
        compose.onNodeWithText("Set password and continue").assertExists()
    }

    private val streaks = object : io.github.revocx35.tiktoklogger.ui.screens.StreaksState {
        private val h = 3_600_000L
        override val data = io.github.revocx35.tiktoklogger.core.AutoMessageList(
            jobs = listOf(
                io.github.revocx35.tiktoklogger.core.AutoMessage(
                    id = "a".repeat(24), name = "Streak keeper", chatIds = listOf(SampleData.ALI, SampleData.AYSE, SampleData.GROUP), messages = listOf("🔥"),
                    schedule = io.github.revocx35.tiktoklogger.core.AutoMessageSchedule("times", listOf("20:00"), (0..6).toList()),
                    timeZone = "Europe/Istanbul", jitterSeconds = 900, skipIfSentToday = true, nextRunAt = SampleData.now + 5 * h,
                    lastRunAt = SampleData.now - 19 * h, lastStatus = io.github.revocx35.tiktoklogger.core.AutoMessageStatus.Sent, lastDetail = "2 sent, 1 skipped (already sent today)",
                ),
                io.github.revocx35.tiktoklogger.core.AutoMessage(
                    id = "b".repeat(24), name = "Good morning", enabled = false, chatIds = listOf(SampleData.AYSE), messages = listOf("Good morning ☀️", "gm"),
                    schedule = io.github.revocx35.tiktoklogger.core.AutoMessageSchedule("interval", every = 6, unit = io.github.revocx35.tiktoklogger.core.AutoMessageUnit.Hours),
                    timeZone = "Europe/Istanbul", jitterSeconds = 120,
                ),
            ),
            runs = listOf(
                io.github.revocx35.tiktoklogger.core.AutoMessageRun("a".repeat(24), SampleData.now - 19 * h, SampleData.ALI, io.github.revocx35.tiktoklogger.core.AutoMessageStatus.Sent),
                io.github.revocx35.tiktoklogger.core.AutoMessageRun("a".repeat(24), SampleData.now - 19 * h, SampleData.AYSE, io.github.revocx35.tiktoklogger.core.AutoMessageStatus.Skipped, "Already sent today"),
            ),
            sessionMode = io.github.revocx35.tiktoklogger.core.TtScheduleMode.Scheduled,
            sendsPerHour = 3,
        )
        override val chats = SampleData.chats
        override val error: String? = null
        override val busyId: String? = null
        override fun setEnabled(job: io.github.revocx35.tiktoklogger.core.AutoMessage, on: Boolean) = Unit
        override fun runNow(id: String) = Unit
        override fun delete(id: String) = Unit
        override suspend fun save(id: String?, input: io.github.revocx35.tiktoklogger.core.AutoMessageInput) = Unit
    }

    @Test
    fun phoneStreaks() = shot("phone_streaks") { io.github.revocx35.tiktoklogger.ui.screens.StreaksScreen(streaks, connected = true) }

    @Test
    fun phoneStreaksDark() = shot("phone_streaks_dark", dark = true) { io.github.revocx35.tiktoklogger.ui.screens.StreaksScreen(streaks, connected = true) }

    @Test
    fun phoneStreaksNew() {
        shot("phone_streaks_list_for_new") { io.github.revocx35.tiktoklogger.ui.screens.StreaksScreen(streaks, connected = true) }
        compose.onNodeWithText("New auto message").performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/screenshots/phone_streaks_new.png")
    }
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateValue(): T = collectAsState().value
