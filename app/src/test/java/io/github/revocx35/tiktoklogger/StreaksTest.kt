package io.github.revocx35.tiktoklogger

import io.github.revocx35.tiktoklogger.core.ApiJson
import io.github.revocx35.tiktoklogger.core.AutoMessageInput
import io.github.revocx35.tiktoklogger.core.AutoMessageList
import io.github.revocx35.tiktoklogger.core.AutoMessageSchedule
import io.github.revocx35.tiktoklogger.core.AutoMessageStatus
import io.github.revocx35.tiktoklogger.core.AutoMessageUnit
import io.github.revocx35.tiktoklogger.core.TtScheduleMode
import io.github.revocx35.tiktoklogger.ui.screens.autoMessageProblem
import io.github.revocx35.tiktoklogger.ui.screens.describeSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The streak keeper (server v1.17): wire format and the checks the server would refuse. */
class StreaksTest {
    private val ok = AutoMessageInput(
        "Streaks", true, listOf("c1"), listOf("🔥"),
        AutoMessageSchedule(kind = "times", times = listOf("20:00"), days = (0..6).toList()), "Europe/Istanbul", 900, true,
    )

    @Test
    fun decodesTheServerList() {
        val json = """
            {"jobs":[{"id":"aaaaaaaaaaaaaaaaaaaaaaaa","name":"S","enabled":true,"chatIds":["c1"],"messages":["🔥"],
              "schedule":{"kind":"interval","every":6,"unit":"hours"},"timeZone":"UTC","jitterSeconds":0,"skipIfSentToday":false,
              "nextRunAt":1,"lastRunAt":null,"lastStatus":"partial","lastDetail":"1 sent","createdAt":1,"updatedAt":1}],
             "runs":[{"jobId":"a","at":5,"chatId":"c1","status":"sent","detail":null},{"jobId":"a","at":5,"chatId":"c1","status":"brand-new"}],
             "sessionMode":"scheduled","sendsPerHour":2,"maxSendsPerHour":240}
        """.trimIndent()
        val l = ApiJson.decodeFromString(AutoMessageList.serializer(), json)
        assertEquals(AutoMessageUnit.Hours, l.jobs[0].schedule.unit)
        assertEquals(AutoMessageStatus.Partial, l.jobs[0].lastStatus)
        assertEquals(AutoMessageStatus.Unknown, l.runs[1].status)
        assertEquals(TtScheduleMode.Scheduled, l.sessionMode)
    }

    @Test
    fun describesSchedules() {
        assertEquals("At 20:00 every day", describeSchedule(ok.schedule))
        assertEquals("At 08:00, 20:00 on weekdays", describeSchedule(AutoMessageSchedule("times", listOf("08:00", "20:00"), listOf(1, 2, 3, 4, 5))))
        assertEquals("At 09:00 on Sun, Sat", describeSchedule(AutoMessageSchedule("times", listOf("09:00"), listOf(0, 6))))
        assertEquals("Every 1 hour", describeSchedule(AutoMessageSchedule("interval", every = 1, unit = AutoMessageUnit.Hours)))
        assertEquals("Every 30 seconds", describeSchedule(AutoMessageSchedule("interval", every = 30, unit = AutoMessageUnit.Seconds)))
    }

    @Test
    fun refusesWhatTheServerRefuses() {
        assertNull(autoMessageProblem(ok))
        assertEquals("Pick at least one conversation.", autoMessageProblem(ok.copy(chatIds = emptyList())))
        assertEquals("Write at least one message.", autoMessageProblem(ok.copy(messages = listOf("  "))))
        assertEquals("Times are HH:MM (24 h), e.g. 20:00.", autoMessageProblem(ok.copy(schedule = ok.schedule.copy(times = listOf("8:00")))))
        val sec = AutoMessageSchedule("interval", every = 10, unit = AutoMessageUnit.Seconds)
        assertEquals("The interval must be at least 15 seconds.", autoMessageProblem(ok.copy(schedule = sec, jitterSeconds = 0)))
        assertNull(autoMessageProblem(ok.copy(schedule = sec.copy(every = 15), jitterSeconds = 0)))
        assertEquals("The random delay must be shorter than the interval.", autoMessageProblem(ok.copy(schedule = sec.copy(every = 60), jitterSeconds = 60)))
        assertEquals("The interval can be at most 30 days.", autoMessageProblem(ok.copy(schedule = AutoMessageSchedule("interval", every = 31, unit = AutoMessageUnit.Days))))
    }
}
