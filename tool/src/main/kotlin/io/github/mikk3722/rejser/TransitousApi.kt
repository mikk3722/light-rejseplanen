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
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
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

    override suspend fun trips(query: TripQuery, cursor: String?): TripPage =
        call("v6/plan", PlanDto.serializer()) {
            put("fromPlace", query.from.id)
            put("toPlace", query.to.id)
            put("detailedLegs", "false")
            query.time.at?.let {
                put("time", it.atZone(DANISH_TIME).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            }
            if (query.time.arriveBy) put("arriveBy", "true")
            cursor?.let { put("pageCursor", it) }
        }.toPage(query)

    override suspend fun departures(stop: Place): List<Departure> =
        call("v6/stoptimes", StopTimesDto.serializer()) {
            put("stopId", stop.id)
            put("n", "30")
            put("withAlerts", "false")
        }.toDepartures()

    override suspend fun ride(id: String): Ride =
        call("v6/trip", ItineraryDto.serializer()) {
            put("tripId", id)
            put("detailedLegs", "false")
        }.toRide() ?: throw TravelException("Der er ingen oplysninger om denne tur.")

    private suspend fun <T> call(
        path: String,
        serializer: DeserializationStrategy<T>,
        params: MutableMap<String, String>.() -> Unit,
    ): T = withContext(Dispatchers.IO) {
        val (status, body) = try {
            val response = client.get("$BASE_URL/$path") {
                (buildMap(params) + ("language" to "da")).forEach { (name, value) -> parameter(name, value) }
            }
            response.status.value to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw TravelException("Ingen forbindelse. Tjek nettet og prøv igen.")
        }
        when (status) {
            in 200..299 -> runCatching { json.decodeFromString(serializer, body) }
                .getOrElse { throw TravelException("Svaret kunne ikke læses.") }
            404 -> throw TravelException("Det findes ikke længere. Søg igen.")
            429 -> throw TravelException("For mange søgninger lige nu. Vent lidt og prøv igen.")
            else -> throw TravelException("Tjenesten svarede med en fejl ($status).")
        }
    }

    private companion object {
        const val BASE_URL = "https://api.transitous.org/api"
        const val USER_AGENT = "Rejser/0.2.0 (https://github.com/mikk3722/light-rejseplanen)"
    }
}
