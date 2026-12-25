package io.github.mikk3722.rejser

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** When to travel. [at] is null for now, otherwise when to leave or, with [arriveBy], be there. */
data class TripTime(val at: LocalDateTime? = null, val arriveBy: Boolean = false) {
    /** "Nu", "Afgang 20:05" or "Ankomst i morgen 08:00" */
    fun label(today: LocalDate): String {
        if (at == null) return texts.now
        val day = when (val day = at.toLocalDate()) {
            today -> null
            today.plusDays(1) -> texts.tomorrow.lowercase()
            else -> dayLabel(day, today)
        }
        return listOfNotNull(if (arriveBy) texts.arrival else texts.departure, day, at.clock()).joinToString(" ")
    }

    /** "NU", "AFG 20:05" or "ANK 08:00", for a button. It leaves out the day. */
    fun shortLabel(): String = when {
        at == null -> texts.now.uppercase()
        arriveBy -> "${texts.arrivalShort} ${at.clock()}"
        else -> "${texts.departureShort} ${at.clock()}"
    }

    companion object {
        val NOW = TripTime()
    }
}

fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> texts.today
    today.plusDays(1) -> texts.tomorrow
    else -> day.format(DateTimeFormatter.ofPattern(texts.dayPattern, texts.locale))
}

const val MINUTE_STEP = 5

/** The next time the wheels can show, at or after this one. */
fun LocalDateTime.roundUpToStep(): LocalDateTime {
    val whole = withSecond(0).withNano(0)
    return whole.plusMinutes(((MINUTE_STEP - whole.minute % MINUTE_STEP) % MINUTE_STEP).toLong())
}
