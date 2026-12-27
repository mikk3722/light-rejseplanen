package io.github.mikk3722.rejser

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Transitous, a community-run journey planner that has Rejseplan's timetables and live data.
 * Its usage policy (https://transitous.org/api/) asks for a User-Agent with a contact and for few
 * requests, so the tool only calls when the user asks for something.
 */
class TransitousApi(engine: HttpClientEngine = OkHttp.create()) : TravelSource {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private val client = HttpClient(engine) {
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        install(UserAgent) { agent = USER_AGENT }
    }

    override suspend fun searchPlaces(text: String, stopsOnly: Boolean): List<Place> =
        call("v1/geocode", ListSerializer(MatchDto.serializer())) {
            put("text", text)
            if (stopsOnly) put("type", "STOP")
            // Prefer places in Denmark
            put("place", "55.9,11.0")
            put("placeBias", "5")
            put("numResults", "12")
        }.toPlaces()

    override suspend fun trips(query: TripQuery, cursor: String?): TripPage {
        val leaveNow = query.time.at == null
        val page = tripPage(query, cursor, lookBack = leaveNow && cursor == null)
        val now = LocalDateTime.now(DANISH_TIME)
        // Looking back may have filled the page with trips that have left.
        if (!leaveNow || cursor != null || page.later == null || page.trips.any { !it.hasLeft(now) }) return page
        val next = tripPage(query, page.later, lookBack = false)
        return next.copy(trips = page.trips + next.trips, earlier = page.earlier)
    }

    /** With [lookBack] it starts a little before now, to find trips that should have left but are late. */
    private suspend fun tripPage(query: TripQuery, cursor: String?, lookBack: Boolean): TripPage =
        call("v6/plan", PlanDto.serializer()) {
            put("fromPlace", query.from.id)
            put("toPlace", query.to.id)
            put("detailedLegs", "false")
            put("realtimeMode", TIMETABLE_WITH_DELAYS)
            // Also the direct trains that a faster one overtakes
            put("slowDirect", "true")
            val now = LocalDateTime.now(DANISH_TIME)
            // The time must be the same when a cursor continues from the page.
            val time = query.time.at ?: if (lookBack) now.minusMinutes(LOOK_BACK_MINUTES) else now
            put("time", time.forQuery())
            if (lookBack) put("searchWindow", "${(LOOK_BACK_MINUTES + 15) * 60}")
            if (query.time.arriveBy) put("arriveBy", "true")
            cursor?.let { put("pageCursor", it) }
        }.toPage(query)

    override suspend fun departures(stop: Place): List<Departure> = coroutineScope {
        val now = LocalDateTime.now(DANISH_TIME)
        suspend fun ask(direction: String) = call("v6/stoptimes", StopTimesDto.serializer()) {
            put("stopId", stop.id)
            put("n", "30")
            put("time", now.forQuery())
            put("direction", direction)
            put("realtimeMode", TIMETABLE_WITH_DELAYS)
            put("withAlerts", "false")
        }.toDepartures()

        val late = async { ask("EARLIER").filterNot { it.time.actual.isBefore(now.withSecond(0).withNano(0)) } }
        val next = ask("LATER")
        (late.await() + next).distinct().sortedBy { it.time.actual }
    }

    override suspend fun ride(id: String): Ride {
        val leg = call("v6/trip", ItineraryDto.serializer()) {
            put("tripId", id)
            put("detailedLegs", "false")
        }.legs.firstOrNull() ?: throw TravelException(texts.noRide)
        return leg.toRide(if (leg.mayListPassedStations) timetableStops(id, leg) else null)
    }

    /** The trip endpoint can't leave live data out, but a search from the first stop to the last can. */
    private suspend fun timetableStops(id: String, leg: LegDto): Set<String?>? =
        call("v6/plan", PlanDto.serializer()) {
            put("fromPlace", leg.from.stopId.orEmpty())
            put("toPlace", leg.to.stopId.orEmpty())
            put("time", leg.scheduledStartTime)
            put("realtimeMode", "OFF")
            put("maxTransfers", "0")
            put("slowDirect", "true")
            put("numItineraries", "1")
            put("searchWindow", "60")
            put("detailedLegs", "false")
        }.itineraries.flatMap { it.legs }.firstOrNull { it.tripId == id }?.stops?.map { it.stopId }?.toSet()

    private fun LocalDateTime.forQuery() =
        withSecond(0).withNano(0).atZone(DANISH_TIME).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    private suspend fun <T> call(
        path: String,
        serializer: DeserializationStrategy<T>,
        params: MutableMap<String, String>.() -> Unit,
    ): T = withContext(Dispatchers.IO) {
        val (status, body) = try {
            val response = client.get("$BASE_URL/$path") {
                (buildMap(params) + ("language" to language.code)).forEach { (name, value) -> parameter(name, value) }
            }
            response.status.value to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw TravelException(texts.offline)
        }
        when (status) {
            in 200..299 -> runCatching { json.decodeFromString(serializer, body) }
                .getOrElse { throw TravelException(texts.unreadable) }
            404 -> throw TravelException(texts.gone)
            429 -> throw TravelException(texts.tooMany)
            else -> throw TravelException(texts.serviceError(status))
        }
    }

    private companion object {
        // Live data lists the stations a train passes as if it stopped there, so it can't be used to
        // plan with. This plans with the timetable and adds delays, tracks and cancellations.
        const val TIMETABLE_WITH_DELAYS = "REALTIME_ANNOTATION_ONLY"
        const val LOOK_BACK_MINUTES = 20L

        const val BASE_URL = "https://api.transitous.org/api"
        const val USER_AGENT = "Rejseplan/0.4.0 (https://github.com/mikk3722/light-rejseplanen)"
    }
}
