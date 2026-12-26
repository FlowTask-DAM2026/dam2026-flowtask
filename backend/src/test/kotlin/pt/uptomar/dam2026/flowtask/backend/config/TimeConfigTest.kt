package pt.uptomar.dam2026.flowtask.backend.config

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

/** Issue 1.5: "hoje" é o dia em Portugal, e não o dia em UTC do servidor. */
class TimeConfigTest {

    @Test
    fun `today is the day in Portugal even when the server is still on the previous UTC day`() {
        // 23:30 UTC de 30 de junho já é 00:30 de 1 de julho em Lisboa (hora de verão).
        val instant = Instant.parse("2026-06-30T23:30:00Z")
        val clock = Clock.fixed(instant, TimeConfig().clock().zone)

        assertEquals(LocalDate.of(2026, 7, 1), LocalDate.now(clock))
    }
}
