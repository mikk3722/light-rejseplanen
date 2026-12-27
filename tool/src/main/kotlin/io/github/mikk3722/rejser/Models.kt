package io.github.mikk3722.rejser

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.hypot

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
    val kinds: List<PlaceKind> = emptyList(),
) {
    val isHere: Boolean get() = id == HERE

    /** The name to show. "My location" follows the language. */
    val title: String get() = if (isHere) texts.myLocation else name

    /** "Tog, Bus · Roskilde Kommune" */
    val description: String
        get() = listOfNotNull(kinds.joinToString(", ", transform = texts::kind).ifEmpty { null }, detail)
            .joinToString(" · ")

    companion object {
        private const val HERE = "here"

        /** Wherever the phone is when a trip is looked up, so it can be part of a favourite. */
        val MY_LOCATION = Place(HERE, name = "", isStop = false)
    }
}

/** What a place is, or what stops there. */
enum class PlaceKind { ADDRESS, TRAIN, S_TRAIN, METRO, LIGHT_RAIL, BUS, FERRY }

data class TripQuery(
    val from: Place,
    val to: Place,
    val time: TripTime = TripTime.NOW,
)

/** A planned time and, when known, the live one. */
data class StopTime(val planned: LocalDateTime, val live: LocalDateTime?) {
    val actual: LocalDateTime get() = live ?: planned
    val delayMinutes: Long get() = live?.let { Duration.between(planned, it).toMinutes() } ?: 0
}

data class Call(val name: String, val time: StopTime, val track: String?, val stopId: String?)

data class Leg(
    val name: String,
    val isWalk: Boolean,
    val direction: String?,
    val from: Call,
    val to: Call,
    val cancelled: Boolean,
    /** For [TravelSource.ride]. Null when walking. */
    val rideId: String?,
)

data class Trip(val legs: List<Leg>) {
    val departure: StopTime get() = legs.first().from.time
    val arrival: StopTime get() = legs.last().to.time
    val durationMinutes: Long
        get() = Duration.between(departure.actual, arrival.actual).toMinutes().coerceAtLeast(0)
    val rides: List<Leg> get() = legs.filterNot { it.isWalk }
    val changes: Int get() = (rides.size - 1).coerceAtLeast(0)
    val cancelled: Boolean get() = legs.any { it.cancelled }

    /** True when a ride runs so late that the next one leaves without you. */
    val missesChange: Boolean
        get() {
            var ready: LocalDateTime? = null
            legs.forEach { leg ->
                if (leg.isWalk) {
                    ready = ready?.plus(Duration.between(leg.from.time.planned, leg.to.time.planned))
                } else {
                    if (ready?.isAfter(leg.from.time.actual) == true) return true
                    ready = leg.to.time.actual
                }
            }
            return false
        }

    fun hasLeft(now: LocalDateTime): Boolean = departure.actual.isBefore(now.withSecond(0).withNano(0))
}

data class TripPage(val trips: List<Trip>, val earlier: String?, val later: String?)

data class Departure(
    val line: String,
    val direction: String,
    val time: StopTime,
    val track: String?,
    val cancelled: Boolean,
    /** For [TravelSource.ride] */
    val rideId: String?,
    val stopId: String?,
)

/** A stop on a [Ride]. The first has no [arrival] and the last has no [departure]. */
data class RideStop(
    val id: String?,
    val name: String,
    val arrival: StopTime?,
    val departure: StopTime?,
    val track: String?,
    val cancelled: Boolean,
) {
    val time: StopTime get() = checkNotNull(departure ?: arrival)

    fun isPassed(now: LocalDateTime): Boolean = time.actual.isBefore(now.withSecond(0).withNano(0))
}

/** One train, bus and so on, from its first stop to its last. */
data class Ride(
    val direction: String?,
    val operator: String?,
    val stops: List<RideStop>,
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
    val from: PlaceDto = PlaceDto(),
    val to: PlaceDto = PlaceDto(),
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
    val tripId: String? = null,
    val agencyName: String? = null,
    val intermediateStops: List<PlaceDto> = emptyList(),
)

@Serializable
internal data class PlaceDto(
    val name: String = "",
    val stopId: String? = null,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val track: String? = null,
    val arrival: String? = null,
    val scheduledArrival: String? = null,
    val arrivalTimestampReason: String? = null,
    val departure: String? = null,
    val scheduledDeparture: String? = null,
    val departureTimestampReason: String? = null,
    val cancelled: Boolean = false,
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
    val tripId: String? = null,
)

internal fun List<MatchDto>.toPlaces(): List<Place> = map { match ->
    val isStop = match.type == "STOP"
    Place(
        id = if (isStop) match.id else "${match.lat},${match.lon}",
        name = match.name,
        isStop = isStop,
        detail = match.areas.firstOrNull { it.default }?.name,
        kinds = if (isStop) match.modes.toKinds() else listOf(PlaceKind.ADDRESS),
    )
}

private fun List<String>.toKinds(): List<PlaceKind> = mapNotNull {
    when (it) {
        "HIGHSPEED_RAIL", "LONG_DISTANCE", "NIGHT_RAIL", "REGIONAL_RAIL" -> PlaceKind.TRAIN
        "SUBURBAN" -> PlaceKind.S_TRAIN
        "SUBWAY" -> PlaceKind.METRO
        "TRAM" -> PlaceKind.LIGHT_RAIL
        "BUS", "COACH" -> PlaceKind.BUS
        "FERRY" -> PlaceKind.FERRY
        else -> null
    }
}.distinct()

internal fun PlanDto.toPage(query: TripQuery): TripPage = TripPage(
    trips = (direct + itineraries)
        .filter { it.legs.isNotEmpty() && !isBackwards(it) }
        .map { itinerary -> Trip(itinerary.legs.map { it.toLeg(query) }) }
        // With slowDirect, the fast direct ones are there twice.
        .distinctBy { trip -> trip.rides.map { it.rideId } }
        .sortedBy { it.departure.actual },
    earlier = previousPageCursor.ifEmpty { null },
    later = nextPageCursor.ifEmpty { null },
)

/** With slowDirect and arriveBy, Transitous also answers with trains going the opposite way. */
private fun PlanDto.isBackwards(itinerary: ItineraryDto): Boolean {
    val start = itinerary.legs.first().from
    return start.distanceTo(to) < start.distanceTo(from)
}

/** Good enough to tell which of two places is nearest. */
private fun PlaceDto.distanceTo(other: PlaceDto) =
    hypot(lat - other.lat, (lon - other.lon) * cos(Math.toRadians(lat)))

private fun LegDto.toLeg(query: TripQuery) = Leg(
    name = displayName.orEmpty(),
    isWalk = mode == "WALK",
    direction = headsign?.ifEmpty { null },
    from = Call(from.nameIn(query), stopTime(scheduledStartTime, startTime, realTime), from.track, from.stopId),
    to = Call(to.nameIn(query), stopTime(scheduledEndTime, endTime, realTime), to.track, to.stopId),
    cancelled = cancelled || from.cancelled || to.cancelled,
    rideId = tripId,
)

/** Transitous names the ends of the trip START and END when they aren't stops. */
private fun PlaceDto.nameIn(query: TripQuery): String = when (name) {
    "START" -> query.from.title
    "END" -> query.to.title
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
        rideId = it.tripId,
        stopId = it.place.stopId,
    )
}.sortedBy { it.time.actual }

internal val LegDto.stops: List<PlaceDto> get() = listOf(from) + intermediateStops + to

private val TRAINS = setOf("HIGHSPEED_RAIL", "LONG_DISTANCE", "REGIONAL_RAIL", "REGIONAL_FAST_RAIL", "SUBURBAN")

/** Live data also lists the stations a train passes. They look like stops without any time to get on. */
internal val LegDto.mayListPassedStations: Boolean
    get() = mode in TRAINS && intermediateStops.any { it.scheduledArrival == it.scheduledDeparture }

/** [stopIds] are the stops in the timetable, or null when they aren't known. */
internal fun LegDto.toRide(stopIds: Set<String?>?): Ride {
    val leg = this
    return Ride(
        direction = leg.headsign?.ifEmpty { null },
        operator = leg.agencyName?.ifEmpty { null },
        stops = leg.stops.filter { stopIds == null || it.stopId in stopIds }.mapNotNull { it.toRideStop() },
        cancelled = leg.cancelled,
    )
}

private fun PlaceDto.toRideStop(): RideStop? {
    val arrival = scheduledArrival?.let { stopTime(it, arrival ?: it, arrivalTimestampReason.isLive()) }
    val departure = scheduledDeparture?.let { stopTime(it, departure ?: it, departureTimestampReason.isLive()) }
    if (arrival == null && departure == null) return null
    return RideStop(stopId, name, arrival, departure, track, cancelled)
}

private fun String?.isLive() = this != null && this != "NO_RT_DATA" && this != "INCONSISTENT_RT"

private fun stopTime(planned: String, actual: String, isLive: Boolean) =
    StopTime(planned.toDanishTime(), if (isLive) actual.toDanishTime() else null)

private fun String.toDanishTime(): LocalDateTime =
    OffsetDateTime.parse(this).atZoneSameInstant(DANISH_TIME).toLocalDateTime()
