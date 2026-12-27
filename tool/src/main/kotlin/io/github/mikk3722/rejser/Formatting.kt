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
    texts.duration(hours = minutes / 60, minutes = minutes % 60)

internal fun Trip.summary(): String = listOfNotNull(
    texts.cancelled.takeIf { cancelled },
    texts.missedChange.takeIf { missesChange && !cancelled },
    formatDuration(durationMinutes),
    if (rides.isEmpty()) texts.walk else texts.changes(changes),
    rides.joinToString(", ") { it.name }.ifEmpty { null },
).joinToString(" · ")

internal fun Leg.describe(): String {
    if (isWalk) return if (from.name == to.name) texts.change else texts.walkTo(to.name)
    val ride = listOfNotNull(name, direction?.let(::towards)).joinToString(" ")
    return listOfNotNull(
        texts.cancelled.takeIf { cancelled },
        ride,
        from.track?.let(texts::track),
        texts.getOff(to.time.label(), to.name),
    ).joinToString(" · ")
}

internal fun Departure.describe(): String = listOfNotNull(
    texts.cancelled.takeIf { cancelled },
    direction.ifEmpty { null },
    track?.let(texts::track),
).joinToString(" · ")

/** Some signs say "via Frederiksberg" rather than where the train ends. */
private fun towards(sign: String) = if (sign.startsWith("via ")) sign else texts.towards(sign)

internal fun Ride.title(): String = when {
    cancelled -> texts.cancelled
    direction != null -> towards(direction).replaceFirstChar { it.uppercase() }
    else -> texts.rideTo(stops.lastOrNull()?.name.orEmpty())
}

internal fun RideStop.describe(role: String?): String = listOfNotNull(
    role,
    texts.skipped.takeIf { cancelled },
    track?.let(texts::track),
    // Only worth a word when it waits
    arrival?.takeIf { departure != null && it.planned.plusMinutes(1) < departure.planned }
        ?.let { texts.arrives(it.label()) },
).joinToString(" · ")
