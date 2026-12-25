package io.github.mikk3722.rejser

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

fun LocalDateTime.clock(): String = format(CLOCK)

/** "10:12", or "10:12 (+3)" when it runs three minutes late. */
fun StopTime.label(): String {
    val delay = delayMinutes
    return when {
        delay == 0L -> planned.clock()
        delay > 0 -> "${planned.clock()} (+$delay)"
        else -> "${planned.clock()} ($delay)"
    }
}

fun formatDuration(minutes: Long): String =
    if (minutes < 60) "$minutes min" else "${minutes / 60} t ${minutes % 60} min"

fun formatChanges(changes: Int): String = when (changes) {
    0 -> "Direkte"
    1 -> "1 skift"
    else -> "$changes skift"
}

/**
 * Reads a time of day as typed on the phone: "8", "8:30", "8.30", "830" or "0830".
 * A time that has already passed today means tomorrow. Returns null if it isn't a time.
 */
fun parseTime(text: String, now: LocalDateTime): LocalDateTime? {
    val match = Regex("""(\d{1,2})(?:[:. ]?(\d{2}))?""").matchEntire(text.trim()) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
    if (hour > 23 || minute > 59) return null
    val today = now.toLocalDate().atTime(LocalTime.of(hour, minute))
    return if (today.isBefore(now.withSecond(0).withNano(0))) today.plusDays(1) else today
}

internal fun Trip.summary(): String = listOfNotNull(
    "Aflyst".takeIf { cancelled },
    formatDuration(durationMinutes),
    if (rides.isEmpty()) "Gang" else formatChanges(changes),
    rides.joinToString(", ") { it.name }.ifEmpty { null },
).joinToString(" · ")

internal fun Leg.describe(): String {
    if (isWalk) return if (from.name == to.name) "Skift" else "Gå til ${to.name}"
    val ride = listOfNotNull(name, direction?.let { if (it.startsWith("via ")) it else "mod $it" }).joinToString(" ")
    return listOfNotNull(
        "Aflyst".takeIf { cancelled },
        ride,
        from.track?.let { "spor $it" },
        "af ${to.time.label()} ${to.name}",
    ).joinToString(" · ")
}

internal fun Departure.describe(): String = listOfNotNull(
    "Aflyst".takeIf { cancelled },
    direction.ifEmpty { null },
    track?.let { "spor $it" },
).joinToString(" · ")
