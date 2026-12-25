package io.github.mikk3722.rejser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

// ---- What the tool works with ----

/** A stop, address or point of interest. [id] is Rejseplan's own id and is passed back unchanged. */
@Serializable
data class Place(val id: String, val name: String, val isStop: Boolean = true)

@Serializable
data class SavedTrip(val from: Place, val to: Place)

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

data class Call(val name: String, val time: StopTime, val track: String?, val trackChanged: Boolean)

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

// ---- What Rejseplan API 2.0 answers ----

@Serializable
internal data class LocationsDto(
    @SerialName("stopLocationOrCoordLocation") val entries: List<LocationEntryDto> = emptyList(),
)

@Serializable
internal data class LocationEntryDto(
    @SerialName("StopLocation") val stop: LocationDto? = null,
    @SerialName("CoordLocation") val coord: LocationDto? = null,
)

@Serializable
internal data class LocationDto(val id: String? = null, val name: String? = null)

@Serializable
internal data class TripsDto(
    @SerialName("Trip") val trips: List<TripDto> = emptyList(),
    val scrB: String? = null,
    val scrF: String? = null,
)

@Serializable
internal data class TripDto(@SerialName("LegList") val legList: LegListDto? = null)

@Serializable
internal data class LegListDto(@SerialName("Leg") val legs: List<LegDto> = emptyList())

@Serializable
internal data class LegDto(
    @SerialName("Origin") val origin: CallDto,
    @SerialName("Destination") val destination: CallDto,
    val name: String? = null,
    val type: String? = null,
    val direction: String? = null,
    val cancelled: Boolean = false,
    val partCancelled: Boolean = false,
)

@Serializable
internal data class CallDto(
    val name: String? = null,
    val date: String,
    val time: String,
    val rtDate: String? = null,
    val rtTime: String? = null,
    val track: String? = null,
    val rtTrack: String? = null,
)

@Serializable
internal data class DeparturesDto(
    @SerialName("Departure") val departures: List<DepartureDto> = emptyList(),
)

@Serializable
internal data class DepartureDto(
    val name: String? = null,
    val direction: String? = null,
    val date: String,
    val time: String,
    val rtDate: String? = null,
    val rtTime: String? = null,
    val track: String? = null,
    val rtTrack: String? = null,
    val cancelled: Boolean = false,
)

internal fun LocationsDto.toPlaces(): List<Place> = entries.mapNotNull { entry ->
    val location = entry.stop ?: entry.coord ?: return@mapNotNull null
    val id = location.id ?: return@mapNotNull null
    val name = location.name ?: return@mapNotNull null
    Place(id = id, name = name.trim(), isStop = entry.stop != null)
}

internal fun TripsDto.toPage(): TripPage = TripPage(
    trips = trips.mapNotNull { trip ->
        trip.legList?.legs.orEmpty().map { it.toLeg() }.takeIf { it.isNotEmpty() }?.let(::Trip)
    },
    earlier = scrB,
    later = scrF,
)

// Everything that isn't a ride (JNY) is a transfer on foot, by bike and so on.
private fun LegDto.toLeg() = Leg(
    name = name.orEmpty().trim(),
    isWalk = type != "JNY",
    direction = direction?.trim(),
    from = origin.toCall(),
    to = destination.toCall(),
    cancelled = cancelled || partCancelled,
)

private fun CallDto.toCall() = Call(
    name = name.orEmpty().trim(),
    time = stopTime(date, time, rtDate, rtTime),
    track = rtTrack ?: track,
    trackChanged = rtTrack != null && track != null && rtTrack != track,
)

internal fun DeparturesDto.toDepartures(): List<Departure> = departures.map {
    Departure(
        line = it.name.orEmpty().trim(),
        direction = it.direction.orEmpty().trim(),
        time = stopTime(it.date, it.time, it.rtDate, it.rtTime),
        track = it.rtTrack ?: it.track,
        cancelled = it.cancelled,
    )
}.sortedBy { it.time.actual }

private fun stopTime(date: String, time: String, rtDate: String?, rtTime: String?) = StopTime(
    planned = LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)),
    live = rtTime?.let { LocalDateTime.of(LocalDate.parse(rtDate ?: date), LocalTime.parse(it)) },
)
