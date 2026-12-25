package io.github.mikk3722.rejser

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

// ---- What the tool works with ----

/**
 * A stop, address or point of interest. [id] is what Transitous takes as a place: a stop id, or
 * "latitude,longitude" for everything else. [detail] tells places with the same name apart.
 */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val isStop: Boolean = true,
    val detail: String? = null,
)

data class TripQuery(
    val from: Place,
    val to: Place,
    /** null means now */
    val time: LocalDateTime? = null,
    val arriveBy: Boolean = false,
)

/** A planned time and, when known, the live one. */
data class StopTime(val planned: LocalDateTime, val live: LocalDateTime?) {
    val actual: LocalDateTime get() = live ?: planned
    val delayMinutes: Long get() = live?.let { Duration.between(planned, it).toMinutes() } ?: 0
}

data class Call(val name: String, val time: StopTime, val track: String?)

data class Leg(
    val name: String,
    val isWalk: Boolean,
    val direction: String?,
    val from: Call,
    val to: Call,
    val cancelled: Boolean,
)

data class Trip(val legs: List<Leg>) {
    val departure: StopTime get() = legs.first().from.time
    val arrival: StopTime get() = legs.last().to.time
    val durationMinutes: Long
        get() = Duration.between(departure.actual, arrival.actual).toMinutes().coerceAtLeast(0)
    val rides: List<Leg> get() = legs.filterNot { it.isWalk }
    val changes: Int get() = (rides.size - 1).coerceAtLeast(0)
    val cancelled: Boolean get() = legs.any { it.cancelled }
}

data class TripPage(val trips: List<Trip>, val earlier: String?, val later: String?)

data class Departure(
    val line: String,
    val direction: String,
    val time: StopTime,
    val track: String?,
    val cancelled: Boolean,
)

// ---- What Transitous (MOTIS) answers ----

val DANISH_TIME: ZoneId = ZoneId.of("Europe/Copenhagen")

@Serializable
internal data class MatchDto(
    val type: String,
    val name: String,
    val id: String = "",
    val lat: Double,
    val lon: Double,
    val areas: List<AreaDto> = emptyList(),
    val modes: List<String> = emptyList(),
)

@Serializable
internal data class AreaDto(val name: String, val default: Boolean = false)

@Serializable
internal data class PlanDto(
    val direct: List<ItineraryDto> = emptyList(),
    val itineraries: List<ItineraryDto> = emptyList(),
    val previousPageCursor: String = "",
    val nextPageCursor: String = "",
)

@Serializable
internal data class ItineraryDto(val legs: List<LegDto> = emptyList())

@Serializable
internal data class LegDto(
    val mode: String,
    val from: PlaceDto,
    val to: PlaceDto,
    val startTime: String,
    val endTime: String,
    val scheduledStartTime: String,
    val scheduledEndTime: String,
    val realTime: Boolean = false,
    val headsign: String? = null,
    val displayName: String? = null,
    val cancelled: Boolean = false,
)

@Serializable
internal data class PlaceDto(
    val name: String = "",
    val track: String? = null,
    val departure: String? = null,
    val scheduledDeparture: String? = null,
)

@Serializable
internal data class StopTimesDto(val stopTimes: List<StopTimeDto> = emptyList())

@Serializable
internal data class StopTimeDto(
    val place: PlaceDto,
    val displayName: String = "",
    val headsign: String = "",
    val realTime: Boolean = false,
    val cancelled: Boolean = false,
    val tripCancelled: Boolean = false,
    val pickupDropoffType: String? = null,
)

internal fun List<MatchDto>.toPlaces(): List<Place> = map { match ->
    val isStop = match.type == "STOP"
    Place(
        id = if (isStop) match.id else "${match.lat},${match.lon}",
        name = match.name,
        isStop = isStop,
        detail = listOfNotNull(
            if (isStop) match.modes.describeModes() else "Adresse eller sted",
            match.areas.firstOrNull { it.default }?.name,
        ).joinToString(" · "),
    )
}

private fun List<String>.describeModes(): String? = mapNotNull {
    when (it) {
        "HIGHSPEED_RAIL", "LONG_DISTANCE", "NIGHT_RAIL", "REGIONAL_RAIL" -> "Tog"
        "SUBURBAN" -> "S-tog"
        "SUBWAY" -> "Metro"
        "TRAM" -> "Letbane"
        "BUS", "COACH" -> "Bus"
        "FERRY" -> "Færge"
        else -> null
    }
}.distinct().joinToString(", ").ifEmpty { null }

internal fun PlanDto.toPage(query: TripQuery): TripPage = TripPage(
    trips = (direct + itineraries)
        .filter { it.legs.isNotEmpty() }
        .map { itinerary -> Trip(itinerary.legs.map { it.toLeg(query) }) }
        .sortedBy { it.departure.actual },
    earlier = previousPageCursor.ifEmpty { null },
    later = nextPageCursor.ifEmpty { null },
)

private fun LegDto.toLeg(query: TripQuery) = Leg(
    name = displayName.orEmpty(),
    isWalk = mode == "WALK",
    direction = headsign?.ifEmpty { null },
    from = Call(from.nameIn(query), stopTime(scheduledStartTime, startTime, realTime), from.track),
    to = Call(to.nameIn(query), stopTime(scheduledEndTime, endTime, realTime), to.track),
    cancelled = cancelled,
)

/** Transitous names the ends of the trip START and END when they aren't stops. */
private fun PlaceDto.nameIn(query: TripQuery): String = when (name) {
    "START" -> query.from.name
    "END" -> query.to.name
    else -> name
}

internal fun StopTimesDto.toDepartures(): List<Departure> = stopTimes.mapNotNull {
    val cancelled = it.cancelled || it.tripCancelled
    // The last stop of a trip is listed too, but nobody can get on there.
    if (it.pickupDropoffType == "NOT_ALLOWED" && !cancelled) return@mapNotNull null
    val planned = it.place.scheduledDeparture ?: return@mapNotNull null
    Departure(
        line = it.displayName,
        direction = it.headsign,
        time = stopTime(planned, it.place.departure ?: planned, it.realTime),
        track = it.place.track,
        cancelled = cancelled,
    )
}.sortedBy { it.time.actual }

private fun stopTime(planned: String, actual: String, isLive: Boolean) =
    StopTime(planned.toDanishTime(), if (isLive) actual.toDanishTime() else null)

private fun String.toDanishTime(): LocalDateTime =
    OffsetDateTime.parse(this).atZoneSameInstant(DANISH_TIME).toLocalDateTime()
