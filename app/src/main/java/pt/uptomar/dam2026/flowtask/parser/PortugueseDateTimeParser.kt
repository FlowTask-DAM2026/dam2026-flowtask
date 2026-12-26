package pt.uptomar.dam2026.flowtask.parser

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

/**
 * Reconhecimento determinístico de datas e horas em português com `java.time` (ADR-0011, issue #41).
 *
 * Aceita uma [referenceDate] injetável para testes unitários previsíveis sem depender do relógio do
 * sistema.
 */
object PortugueseDateTimeParser {

    private val MONTHS = mapOf(
        "janeiro" to Month.JANUARY,
        "fevereiro" to Month.FEBRUARY,
        "marco" to Month.MARCH,
        "abril" to Month.APRIL,
        "maio" to Month.MAY,
        "junho" to Month.JUNE,
        "julho" to Month.JULY,
        "agosto" to Month.AUGUST,
        "setembro" to Month.SEPTEMBER,
        "outubro" to Month.OCTOBER,
        "novembro" to Month.NOVEMBER,
        "dezembro" to Month.DECEMBER,
    )

    private val WEEKDAYS = mapOf(
        "segunda" to DayOfWeek.MONDAY,
        "terca" to DayOfWeek.TUESDAY,
        "quarta" to DayOfWeek.WEDNESDAY,
        "quinta" to DayOfWeek.THURSDAY,
        "sexta" to DayOfWeek.FRIDAY,
        "sabado" to DayOfWeek.SATURDAY,
        "domingo" to DayOfWeek.SUNDAY,
    )

    private val AFTER_TOMORROW_REGEX = Regex("""\bdepois\s+de\s+amanha\b""")
    private val TOMORROW_REGEX = Regex("""\bamanha\b""")
    private val TODAY_REGEX = Regex("""\bhoje\b""")

    private val DAY_MONTH_NAME_REGEX = Regex(
        """\b(?:dia\s+)?(\d{1,2})\s+de\s+(${MONTHS.keys.joinToString("|")})(?:\s+de\s+(\d{4}))?\b""",
    )
    private val SLASH_DATE_REGEX = Regex("""\b(\d{1,2})/(\d{1,2})(?:/(\d{4}))?\b""")
    private val DAY_NUMBER_REGEX = Regex("""\bdia\s+(\d{1,2})\b""")
    private val WEEKDAY_REGEX = Regex(
        """\b(?:(?:na|no|proxima|proximo)\s+)?(${WEEKDAYS.keys.joinToString("|")})(?:-feira|\s+feira)?\b""",
    )

    private val PERIOD_TIME_REGEX = Regex(
        """\b(?:as|a)?\s*(\d{1,2})(?:(?::|h)(\d{2})|\s*horas?|\s*h)?\s+da\s+(manha|tarde|noite)\b""",
    )
    private val COLON_TIME_REGEX = Regex("""\b(?:as|a)?\s*(\d{1,2}):(\d{2})\b""")
    private val H_TIME_REGEX = Regex("""\b(?:as|a)?\s*(\d{1,2})h(\d{2})?\b""")
    private val HORAS_TIME_REGEX = Regex("""\b(?:as|a)?\s*(\d{1,2})\s+horas?\b""")
    private val NOON_REGEX = Regex("""\bmeio[\s-]dia\b""")
    private val MIDNIGHT_REGEX = Regex("""\bmeia[\s-]noite\b""")

    fun parseDate(rawText: String, referenceDate: LocalDate): LocalDate? {
        val text = TextNormalizer.toComparableKey(rawText)
        if (text.isEmpty()) return null

        if (AFTER_TOMORROW_REGEX.containsMatchIn(text)) return referenceDate.plusDays(2)
        if (TOMORROW_REGEX.containsMatchIn(text)) return referenceDate.plusDays(1)
        if (TODAY_REGEX.containsMatchIn(text)) return referenceDate

        DAY_MONTH_NAME_REGEX.find(text)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = MONTHS[match.groupValues[2]] ?: return@let
            val explicitYear = match.groupValues[3].toIntOrNull()
            return resolveDayMonth(day, month.value, explicitYear, referenceDate)
        }

        SLASH_DATE_REGEX.find(text)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = match.groupValues[2].toIntOrNull() ?: return@let
            val explicitYear = match.groupValues[3].toIntOrNull()
            return resolveDayMonth(day, month, explicitYear, referenceDate)
        }

        DAY_NUMBER_REGEX.find(text)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            return resolveNextDayOfMonth(day, referenceDate)
        }

        WEEKDAY_REGEX.find(text)?.let { match ->
            val weekday = WEEKDAYS[match.groupValues[1]] ?: return@let
            return referenceDate.with(TemporalAdjusters.next(weekday))
        }

        return null
    }

    fun parseTime(rawText: String): LocalTime? {
        val text = TextNormalizer.toComparableKey(rawText)
        if (text.isEmpty()) return null

        if (NOON_REGEX.containsMatchIn(text)) return LocalTime.of(12, 0)
        if (MIDNIGHT_REGEX.containsMatchIn(text)) return LocalTime.of(0, 0)

        PERIOD_TIME_REGEX.find(text)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull() ?: return@let
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val period = match.groupValues[3]
            val hour24 = adjustHourForPeriod(rawHour, period) ?: return@let
            return safeTime(hour24, minute)
        }

        COLON_TIME_REGEX.find(text)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return@let
            val minute = match.groupValues[2].toIntOrNull() ?: return@let
            return safeTime(hour, minute)
        }

        H_TIME_REGEX.find(text)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return@let
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            return safeTime(hour, minute)
        }

        HORAS_TIME_REGEX.find(text)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return@let
            return safeTime(hour, 0)
        }

        return null
    }

    private fun resolveDayMonth(day: Int, month: Int, explicitYear: Int?, referenceDate: LocalDate): LocalDate? {
        if (explicitYear != null) {
            return safeDate(explicitYear, month, day)
        }
        val thisYear = safeDate(referenceDate.year, month, day)
        return when {
            thisYear != null && !thisYear.isBefore(referenceDate) -> thisYear
            else -> safeDate(referenceDate.year + 1, month, day)
        }
    }

    private fun resolveNextDayOfMonth(day: Int, referenceDate: LocalDate): LocalDate? {
        if (day !in 1..31) return null
        val candidateThisMonth = safeDate(referenceDate.year, referenceDate.monthValue, day)
        if (candidateThisMonth != null && !candidateThisMonth.isBefore(referenceDate)) {
            return candidateThisMonth
        }
        var monthCursor = referenceDate.withDayOfMonth(1).plusMonths(1)
        repeat(12) {
            safeDate(monthCursor.year, monthCursor.monthValue, day)?.let { return it }
            monthCursor = monthCursor.plusMonths(1)
        }
        return null
    }

    private fun adjustHourForPeriod(rawHour: Int, period: String): Int? = when (period) {
        "manha" -> when (rawHour) {
            in 1..11 -> rawHour
            12 -> 0
            else -> null
        }

        "tarde", "noite" -> when (rawHour) {
            in 1..11 -> rawHour + 12
            12 -> if (period == "noite") 0 else 12 // "12 da noite" é meia-noite
            in 13..23 -> rawHour
            else -> null
        }

        else -> null
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }

    private fun safeTime(hour: Int, minute: Int): LocalTime? = try {
        LocalTime.of(hour, minute)
    } catch (_: DateTimeException) {
        null
    }
}
