package io.github.mikk3722.rejser

import java.time.LocalDateTime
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

internal fun Trip.summary(): String = listOfNotNull(
    "Aflyst".takeIf { cancelled },
    formatDuration(durationMinutes),
    if (rides.isEmpty()) "Gang" else formatChanges(changes),
    rides.joinToString(", ") { it.name }.ifEmpty { null },
).joinToString(" · ")

internal fun Leg.describe(): String {
    if (isWalk) return if (from.name == to.name) "Skift" else "Gå til ${to.name}"
    val ride = listOfNotNull(name, direction?.let(::towards)).joinToString(" ")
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

/** Some signs say "via Frederiksberg" rather than where the train ends. */
private fun towards(sign: String) = if (sign.startsWith("via ")) sign else "mod $sign"

internal fun Ride.title(): String = when {
    cancelled -> "Aflyst"
    direction != null -> towards(direction).replaceFirstChar { it.uppercase() }
    else -> "Til ${stops.lastOrNull()?.name.orEmpty()}"
}

internal fun RideStop.describe(role: String?): String = listOfNotNull(
    role,
    "Springes over".takeIf { cancelled },
    track?.let { "spor $it" },
    // Only worth a word when it waits
    arrival?.takeIf { departure != null && it.planned.plusMinutes(1) < departure.planned }
        ?.let { "ank. ${it.label()}" },
).joinToString(" · ")
