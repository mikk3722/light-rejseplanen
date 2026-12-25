package io.github.mikk3722.rejser

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import java.time.format.DateTimeFormatter

/** [message] is shown to the user. It never holds the request URL, because that contains the key. */
class RejseplanException(message: String) : Exception(message)

/**
 * Rejseplan API 2.0. Every call counts towards the user's own monthly quota, so the tool only
 * calls when the user asks for something.
 */
class RejseplanApi(engine: HttpClientEngine = OkHttp.create()) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private val client = HttpClient(engine) {
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }

    suspend fun searchPlaces(key: String, text: String): List<Place> =
        call(key, "location.name", LocationsDto.serializer(), LocationsDto()) {
            put("input", text)
            put("type", "ALL")
            put("maxNo", "12")
        }.toPlaces()

    suspend fun trips(key: String, query: TripQuery, scroll: String? = null): TripPage =
        call(key, "trip", TripsDto.serializer(), TripsDto()) {
            put("originId", query.from.id)
            put("destId", query.to.id)
            query.time?.let {
                put("date", it.format(DateTimeFormatter.ISO_LOCAL_DATE))
                put("time", it.clock())
            }
            if (query.arriveBy) put("searchForArrival", "1")
            scroll?.let { put("context", it) }
        }.toPage()

    suspend fun departures(key: String, stop: Place): List<Departure> =
        call(key, "departureBoard", DeparturesDto.serializer(), DeparturesDto()) {
            put("id", stop.id)
            put("maxJourneys", "30")
        }.toDepartures()

    private suspend fun <T> call(
        key: String,
        service: String,
        serializer: DeserializationStrategy<T>,
        empty: T,
        params: MutableMap<String, String>.() -> Unit,
    ): T = withContext(Dispatchers.IO) {
        val (status, body) = try {
            val response = client.get("$BASE_URL/$service") {
                buildMap(params).forEach { (name, value) -> parameter(name, value) }
                parameter("format", "json")
                parameter("accessId", key)
            }
            response.status.value to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw RejseplanException("Ingen forbindelse til Rejseplan. Tjek nettet og prøv igen.")
        }

        val error = ERROR_CODE.find(body)?.groupValues?.get(1)
        when {
            error == "SVC_NO_RESULT" -> empty
            status == 401 || status == 403 || error == "API_AUTH" ->
                throw RejseplanException("Rejseplan afviste nøglen. Tjek den under indstillinger.")
            status == 429 || error == "API_QUOTA" || error == "API_TOO_MANY_REQUESTS" ->
                throw RejseplanException("Nøglens kvote hos Rejseplan er brugt op.")
            status !in 200..299 || error != null ->
                throw RejseplanException("Rejseplan svarede med en fejl (${error ?: status}).")
            else -> runCatching { json.decodeFromString(serializer, body) }
                .getOrElse { throw RejseplanException("Svaret fra Rejseplan kunne ikke læses.") }
        }
    }

    companion object {
        private const val BASE_URL = "https://www.rejseplanen.dk/api"

        // Some errors come as XML even when JSON was asked for, so this reads both.
        private val ERROR_CODE = Regex("""\berrorCode"?\s*[:=]\s*"(\w+)"""")

        val shared: RejseplanApi by lazy { RejseplanApi() }
    }
}
