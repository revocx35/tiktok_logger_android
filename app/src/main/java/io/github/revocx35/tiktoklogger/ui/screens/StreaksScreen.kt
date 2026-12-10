package io.github.revocx35.tiktoklogger.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.revocx35.tiktoklogger.core.AutoMessage
import io.github.revocx35.tiktoklogger.core.AutoMessageInput
import io.github.revocx35.tiktoklogger.core.AutoMessageList
import io.github.revocx35.tiktoklogger.core.AutoMessageSchedule
import io.github.revocx35.tiktoklogger.core.AutoMessageStatus
import io.github.revocx35.tiktoklogger.core.AutoMessageUnit
import io.github.revocx35.tiktoklogger.core.ChatSummary
import io.github.revocx35.tiktoklogger.core.TtScheduleMode
import io.github.revocx35.tiktoklogger.core.userMessage
import io.github.revocx35.tiktoklogger.data.ServerSession
import io.github.revocx35.tiktoklogger.ui.LocalFormatter
import io.github.revocx35.tiktoklogger.ui.components.Avatar
import io.github.revocx35.tiktoklogger.ui.components.Badge
import io.github.revocx35.tiktoklogger.ui.components.BadgeTone
import io.github.revocx35.tiktoklogger.ui.components.BtnStyle
import io.github.revocx35.tiktoklogger.ui.components.CheckRow
import io.github.revocx35.tiktoklogger.ui.components.ConfirmButton
import io.github.revocx35.tiktoklogger.ui.components.EmptyState
import io.github.revocx35.tiktoklogger.ui.components.ErrorNote
import io.github.revocx35.tiktoklogger.ui.components.FilterChip
import io.github.revocx35.tiktoklogger.ui.components.IconBtn
import io.github.revocx35.tiktoklogger.ui.components.MutedText
import io.github.revocx35.tiktoklogger.ui.components.PageHeader
import io.github.revocx35.tiktoklogger.ui.components.SearchBox
import io.github.revocx35.tiktoklogger.ui.components.Spinner
import io.github.revocx35.tiktoklogger.ui.components.SwitchRow
import io.github.revocx35.tiktoklogger.ui.components.WaButton
import io.github.revocx35.tiktoklogger.ui.components.WaDialog
import io.github.revocx35.tiktoklogger.ui.components.WaIcon
import io.github.revocx35.tiktoklogger.ui.components.WaTextField
import io.github.revocx35.tiktoklogger.ui.components.WarnBanner
import io.github.revocx35.tiktoklogger.ui.theme.Wa
import io.github.revocx35.tiktoklogger.ui.theme.WaIcons
import io.github.revocx35.tiktoklogger.ui.theme.WaType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Streaks / auto messages (server v1.17, `tt/autoMessages.ts`): the web's `/auto` page. Jobs send one of their texts to
 * their conversations at set times of day or every N seconds/minutes/hours/days; the server runs them, so nothing here
 * needs to stay open.
 */

private val DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val TIME = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

/** "At 20:00 every day" / "Every 6 hours" — the same wording as the web. */
fun describeSchedule(s: AutoMessageSchedule): String {
    if (s.kind == "interval") {
        val unit = s.unit.wire
        return "Every ${s.every} ${if (s.every == 1) unit.removeSuffix("s") else unit}"
    }
    val days = when {
        s.days.size == 7 -> "every day"
        s.days.size == 5 && listOf(1, 2, 3, 4, 5).all { it in s.days } -> "on weekdays"
        else -> "on " + s.days.mapNotNull { DAYS.getOrNull(it) }.joinToString(", ")
    }
    return "At ${s.times.joinToString(", ")} $days"
}

private fun delayLabel(sec: Int): String = when {
    sec <= 0 -> "no random delay"
    sec % 60 == 0 -> "up to ${sec / 60} min random delay"
    else -> "up to $sec s random delay"
}

/** Problems the server would refuse, in the web's words (null = fine). */
fun autoMessageProblem(c: AutoMessageInput): String? {
    val everyS = c.schedule.every.toLong() * c.schedule.unit.seconds
    return when {
        c.name.isBlank() -> "Give it a name."
        c.chatIds.isEmpty() -> "Pick at least one conversation."
        c.messages.none { it.isNotBlank() } -> "Write at least one message."
        c.schedule.kind == "times" && (c.schedule.times.isEmpty() || c.schedule.days.isEmpty()) -> "Pick at least one time and one day."
        c.schedule.kind == "times" && c.schedule.times.any { !TIME.matches(it) } -> "Times are HH:MM (24 h), e.g. 20:00."
        c.schedule.kind == "interval" && everyS < 15 -> "The interval must be at least 15 seconds."
        c.schedule.kind == "interval" && everyS > 30L * 86400 -> "The interval can be at most 30 days."
        c.jitterSeconds !in 0..3600 -> "The random delay is 0–3600 seconds."
        c.schedule.kind == "interval" && c.jitterSeconds >= everyS -> "The random delay must be shorter than the interval."
        else -> null
    }
}

/** What the screen needs (a fake in the screenshot tests). */
interface StreaksState {
    val data: AutoMessageList?
    val chats: List<ChatSummary>
    val error: String?
    val busyId: String?
    fun setEnabled(job: AutoMessage, on: Boolean)
    fun runNow(id: String)
    fun delete(id: String)
    /** Creates ([id] null) or replaces a job; throws with the server's message. */
    suspend fun save(id: String?, input: AutoMessageInput)
}

class StreaksViewModel(private val session: ServerSession) : ViewModel(), StreaksState {
    override var data by mutableStateOf<AutoMessageList?>(null)
        private set
    override var chats by mutableStateOf<List<ChatSummary>>(emptyList())
        private set
    override var error by mutableStateOf<String?>(null)
        private set
    override var busyId by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            while (true) {
                load()
                delay(15_000)
            }
        }
        viewModelScope.launch { session.events.reopened.collect { load() } }
    }

    private suspend fun load() {
        try {
            val d = session.api.autoMessages()
            val c = session.api.chats()
            data = d
            chats = c
            error = null
        } catch (e: Exception) {
            error = session.fail(javaClass.simpleName, e)
        }
    }

    private fun act(id: String, fn: suspend () -> Unit) {
        busyId = id
        error = null
        viewModelScope.launch {
            try {
                fn()
                load()
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                busyId = null
            }
        }
    }

    override fun setEnabled(job: AutoMessage, on: Boolean) = act(job.id) { session.api.autoMessageUpdate(job.id, job.toInput().copy(enabled = on)) }
    override fun runNow(id: String) = act(id) { session.api.autoMessageRun(id) }
    override fun delete(id: String) = act(id) { session.api.autoMessageDelete(id) }
    override suspend fun save(id: String?, input: AutoMessageInput) {
        if (id != null) session.api.autoMessageUpdate(id, input) else session.api.autoMessageCreate(input)
        load()
    }
}

fun AutoMessage.toInput(): AutoMessageInput = AutoMessageInput(name, enabled, chatIds, messages, schedule, timeZone, jitterSeconds, skipIfSentToday)

private fun preset(): AutoMessageInput = AutoMessageInput(
    name = "Streak keeper",
    enabled = true,
    chatIds = emptyList(),
    messages = listOf("🔥"),
    schedule = AutoMessageSchedule(kind = "times", times = listOf("20:00"), days = listOf(0, 1, 2, 3, 4, 5, 6)),
    timeZone = java.util.TimeZone.getDefault().id ?: "UTC",
    jitterSeconds = 900,
    skipIfSentToday = true,
)

@Composable
private fun StatusBadge(s: AutoMessageStatus) {
    val (label, tone) = when (s) {
        AutoMessageStatus.Sent -> "Sent" to BadgeTone.Green
        AutoMessageStatus.Partial -> "Partly sent" to BadgeTone.Red
        AutoMessageStatus.Failed -> "Failed" to BadgeTone.Red
        AutoMessageStatus.Skipped -> "Skipped" to BadgeTone.Gray
        AutoMessageStatus.Waiting -> "Waiting" to BadgeTone.Gray
        AutoMessageStatus.Unknown -> "?" to BadgeTone.Gray
    }
    Badge(label, tone)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreaksScreen(vm: StreaksState, connected: Boolean) {
    val c = Wa.colors
    val fmt = LocalFormatter.current
    var editing by remember { mutableStateOf<AutoMessage?>(null) }
    var creating by remember { mutableStateOf(false) }
    val data = vm.data
    val byId = remember(vm.chats) { vm.chats.associateBy { it.id } }
    val chatName = { id: String -> byId[id]?.name ?: "Unknown conversation" }

    PageColumn {
        item {
            PageHeader(WaIcons.flameFill, "Streaks & auto messages", "Send messages on a schedule to keep TikTok streaks alive. The server sends them, even while you are logged out.")
        }
        item { WaButton("New auto message", { creating = true }, style = BtnStyle.Primary, icon = WaIcons.plus) }
        if (data?.sessionMode == TtScheduleMode.Off) {
            item {
                WarnBanner {
                    Text("The TikTok session is switched off by the admin (Users → Session). Auto messages cannot go out until it is on or scheduled.", style = WaType.small, color = c.text)
                }
            }
        }
        if (data?.sessionMode == TtScheduleMode.Scheduled) {
            item { MutedText("The TikTok session runs on a schedule; when a message is due during an off time, the session is switched on for it and off again afterwards.", style = WaType.small) }
        }
        if (!connected && data?.sessionMode != TtScheduleMode.Off) {
            item { MutedText("TikTok is not connected right now: due messages wait up to 15 minutes for it.", style = WaType.small) }
        }
        item { ErrorNote(vm.error) }
        when {
            data == null -> item { Spinner() }
            data.jobs.isEmpty() -> item {
                EmptyState(WaIcons.flame, "No auto messages yet") {
                    MutedText("Start with the streak keeper: it sends 🔥 every evening to the people you pick, unless you already wrote to them that day.")
                }
            }
            else -> {
                data.jobs.forEach { j ->
                    item(key = j.id) {
                        Column(
                            Modifier.fillMaxWidth().widthIn(max = 900.dp).border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(horizontal = 16.dp, vertical = 12.dp).alpha(if (j.enabled) 1f else 0.7f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SwitchRow(j.enabled, { on -> vm.setEnabled(j, on) }, "", enabled = vm.busyId != j.id)
                                Text(j.name, style = WaType.base.copy(fontWeight = FontWeight.SemiBold), color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                j.lastStatus?.let { StatusBadge(it) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                WaIcon(WaIcons.clock, 16.dp, c.text2)
                                Text(describeSchedule(j.schedule) + " · " + delayLabel(j.jitterSeconds) + if (j.skipIfSentToday) " · skips chats you already wrote to today" else "", style = WaType.small, color = c.text2)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                j.chatIds.forEach { id ->
                                    val chat = byId[id]
                                    Row(
                                        Modifier.clip(RoundedCornerShape(999.dp)).padding(end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Avatar(id, chat?.name ?: "?", chat?.avatarUrl, chat?.kind, size = 22.dp)
                                        Text(chatName(id), style = WaType.small, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            MutedText(if (j.messages.size == 1) "“${j.messages[0]}”" else "${j.messages.size} texts, one picked at random: “${j.messages.firstOrNull() ?: ""}”, …", style = WaType.small, maxLines = 2)
                            MutedText(
                                (if (j.enabled && j.nextRunAt != null) "Next: ${fmt.dateTime(j.nextRunAt!!)}" else "Off") +
                                    (j.lastRunAt?.let { " · Last: ${fmt.dateTime(it)}" } ?: "") + (j.lastDetail?.let { " · $it" } ?: ""),
                                style = WaType.small,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WaButton("Send now", { vm.runNow(j.id) }, tiny = true, icon = WaIcons.send, enabled = connected, busy = vm.busyId == j.id)
                                WaButton("Edit", { editing = j }, tiny = true, icon = WaIcons.edit)
                                ConfirmButton("Delete", "Delete", { vm.delete(j.id) })
                            }
                        }
                    }
                }
                item { MutedText("Up to ${data.sendsPerHour} of ${data.maxSendsPerHour} messages an hour across all auto messages (the limit protects the TikTok account).", style = WaType.small) }
            }
        }
        if (data != null && data.runs.isNotEmpty()) {
            item { Text("Recent activity", style = WaType.sectionTitle, color = c.text, modifier = Modifier.padding(top = 8.dp)) }
            val names = data.jobs.associate { it.id to it.name }
            data.runs.take(40).forEachIndexed { i, r ->
                item(key = "run-$i-${r.at}-${r.chatId}") {
                    Row(Modifier.fillMaxWidth().widthIn(max = 900.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusBadge(r.status)
                        Column(Modifier.weight(1f)) {
                            Text(chatName(r.chatId), style = WaType.small.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            MutedText((names[r.jobId] ?: "Deleted auto message") + (r.detail?.let { " · $it" } ?: ""), style = WaType.small, maxLines = 2)
                        }
                        MutedText(fmt.dateTime(r.at), style = WaType.small)
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        EditAutoMessageDialog(
            vm = vm,
            job = editing,
            onClose = {
                creating = false
                editing = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAutoMessageDialog(vm: StreaksState, job: AutoMessage?, onClose: () -> Unit) {
    val c = Wa.colors
    val start = remember { job?.toInput() ?: preset() }
    var name by remember { mutableStateOf(start.name) }
    var enabled by remember { mutableStateOf(start.enabled) }
    val chatIds = remember { mutableStateListOf<String>().apply { addAll(start.chatIds) } }
    val texts = remember { mutableStateListOf<String>().apply { addAll(start.messages.ifEmpty { listOf("") }) } }
    var kind by remember { mutableStateOf(if (start.schedule.kind == "interval") "interval" else "times") }
    val times = remember { mutableStateListOf<String>().apply { addAll(if (start.schedule.kind == "times") start.schedule.times else listOf("20:00")) } }
    val days = remember { mutableStateListOf<Int>().apply { addAll(if (start.schedule.kind == "times") start.schedule.days else (0..6).toList()) } }
    var every by remember { mutableStateOf(if (start.schedule.kind == "interval") start.schedule.every.toString() else "1") }
    var unit by remember { mutableStateOf(if (start.schedule.kind == "interval") start.schedule.unit else AutoMessageUnit.Hours) }
    var jitter by remember { mutableStateOf(start.jitterSeconds.toString()) }
    var timeZone by remember { mutableStateOf(start.timeZone) }
    var skip by remember { mutableStateOf(start.skipIfSentToday) }
    var filter by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val input = AutoMessageInput(
        name = name.trim(),
        enabled = enabled,
        chatIds = chatIds.toList(),
        messages = texts.map { it.trim() }.filter { it.isNotEmpty() },
        schedule = if (kind == "interval") AutoMessageSchedule(kind = "interval", every = every.toIntOrNull() ?: 0, unit = unit)
        else AutoMessageSchedule(kind = "times", times = times.toList(), days = days.sorted()),
        timeZone = timeZone.trim(),
        jitterSeconds = jitter.toIntOrNull() ?: -1,
        skipIfSentToday = skip,
    )
    val problem = autoMessageProblem(input)
    val shown = remember(vm.chats, filter, chatIds.toList()) {
        val q = filter.trim().lowercase()
        val list = vm.chats.filter { !it.removed && (q.isEmpty() || it.name.lowercase().contains(q) || (it.username ?: "").lowercase().contains(q)) }
        (list.filter { it.id in chatIds } + list.filter { it.id !in chatIds }).take(200)
    }

    WaDialog(if (job != null) "Edit · ${job.name}" else "New auto message", onClose, wide = true) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            WaTextField(name, { name = it.take(60) }, "Name")

            Text("Send to (${chatIds.size} picked)", style = WaType.base.copy(fontWeight = FontWeight.SemiBold), color = c.text)
            SearchBox(filter, { filter = it }, placeholder = "Search conversations")
            Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).border(1.dp, c.border, RoundedCornerShape(8.dp)).padding(6.dp)) {
                if (shown.isEmpty()) MutedText("No conversations.", style = WaType.small)
                // a plain Column (the dialog already scrolls); the list is capped at 200 rows
                shown.take(60).forEach { chat ->
                    val on = chat.id in chatIds
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(role = Role.Checkbox) {
                            if (on) chatIds.remove(chat.id) else if (chatIds.size < 50) chatIds.add(chat.id)
                        }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(on, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = Color.White, uncheckedColor = c.muted), modifier = Modifier.padding(6.dp))
                        Avatar(chat.id, chat.name, chat.avatarUrl, chat.kind, size = 28.dp)
                        Text(chat.name + (chat.username?.let { "  @$it" } ?: ""), style = WaType.base, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (shown.size > 60) MutedText("Search to find more conversations.", style = WaType.small, modifier = Modifier.padding(6.dp))
            }

            Text(if (texts.size > 1) "Messages (one is picked at random each time)" else "Message", style = WaType.base.copy(fontWeight = FontWeight.SemiBold), color = c.text)
            texts.forEachIndexed { i, t ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WaTextField(t, { v -> texts[i] = v.take(1000) }, null, Modifier.weight(1f), singleLine = false, minLines = 2, placeholder = "🔥", autoCorrect = true)
                    if (texts.size > 1) IconBtn(WaIcons.close, "Remove this text", { texts.removeAt(i) })
                }
            }
            if (texts.size < 10) WaButton("Add another text", { texts.add("") }, tiny = true, style = BtnStyle.Ghost, icon = WaIcons.plus)

            Text("When", style = WaType.base.copy(fontWeight = FontWeight.SemiBold), color = c.text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip("At set times", kind == "times") { kind = "times" }
                FilterChip("Every…", kind == "interval") { kind = "interval" }
            }
            if (kind == "times") {
                MutedText("Each time is HH:MM on a 24-hour clock, for example 20:00.", style = WaType.small)
                times.forEachIndexed { i, t ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WaTextField(t, { v -> times[i] = v.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, null, Modifier.widthIn(max = 160.dp), keyboardType = KeyboardType.Number, placeholder = "20:00")
                        if (times.size > 1) IconBtn(WaIcons.close, "Remove this time", { times.removeAt(i) })
                    }
                }
                if (times.size < 24) WaButton("Add a time", { times.add("12:00") }, tiny = true, style = BtnStyle.Ghost, icon = WaIcons.plus)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DAYS.forEachIndexed { i, d -> FilterChip(d, i in days) { if (i in days) days.remove(i) else days.add(i) } }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    WaTextField(every, { every = it.filter(Char::isDigit).take(7) }, "Every", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AutoMessageUnit.entries.forEach { u -> FilterChip(u.wire, unit == u) { unit = u } }
                }
                val everyS = (every.toLongOrNull() ?: 0) * unit.seconds
                if (everyS in 1..59) MutedText("Very short intervals look like spam to TikTok and can get the account restricted.", style = WaType.small)
            }
            WaTextField(jitter, { jitter = it.filter(Char::isDigit).take(4) }, "Random delay (seconds, 0 = none)", keyboardType = KeyboardType.Number)
            WaTextField(timeZone, { timeZone = it.take(64) }, "Time zone (e.g. Europe/Istanbul)")
            CheckRow(skip, { skip = it }, "Streak mode: skip a conversation when I already sent it a message today")
            CheckRow(enabled, { enabled = it }, "On")

            ErrorNote(error ?: problem)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WaButton("Save", {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            vm.save(job?.id, input)
                            onClose()
                        } catch (e: Exception) {
                            error = e.userMessage()
                        } finally {
                            busy = false
                        }
                    }
                }, style = BtnStyle.Primary, busy = busy, enabled = problem == null)
                WaButton("Cancel", onClose, style = BtnStyle.Ghost)
            }
        }
    }
}
