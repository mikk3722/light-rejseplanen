package io.github.mikk3722.rejser

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEE d. MMM", Locale.forLanguageTag("da"))

/** When to travel. [at] is null for now, otherwise when to leave or, with [arriveBy], be there. */
data class TripTime(val at: LocalDateTime? = null, val arriveBy: Boolean = false) {
    /** "Nu", "Afgang 20:05" or "Ankomst i morgen 08:00" */
    fun label(today: LocalDate): String {
        if (at == null) return "Nu"
        val day = at.toLocalDate().takeIf { it != today }?.let { dayLabel(it, today).lowercase() + " " }
        return (if (arriveBy) "Ankomst " else "Afgang ") + day.orEmpty() + at.clock()
    }

    /** "NU", "AFG 20:05" or "ANK 08:00", for a button. It leaves out the day. */
    fun shortLabel(): String = when {
        at == null -> "NU"
        arriveBy -> "ANK ${at.clock()}"
        else -> "AFG ${at.clock()}"
    }

    companion object {
        val NOW = TripTime()
    }
}

fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "I dag"
    today.plusDays(1) -> "I morgen"
    else -> day.format(DAY)
}

const val MINUTE_STEP = 5

/** The next time the wheels can show, at or after this one. */
fun LocalDateTime.roundUpToStep(): LocalDateTime {
    val whole = withSecond(0).withNano(0)
    return whole.plusMinutes(((MINUTE_STEP - whole.minute % MINUTE_STEP) % MINUTE_STEP).toLong())
}
