package io.github.mikk3722.rejser

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransitousApiTest {
    private val requests = mutableListOf<HttpRequestData>()

    private fun fixture(name: String) = checkNotNull(javaClass.getResource("/$name")) { name }.readText()

    private fun api(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        TransitousApi(MockEngine { requests += it; respond(body, status) })

    /** Answers each path with its own fixture. */
    private fun api(fixtures: Map<String, String>) = TransitousApi(
        MockEngine { request ->
            requests += request
            respond(fixture(fixtures.getValue(request.url.encodedPath.substringAfterLast('/'))))
        },
    )

    private val roskilde = Place("dk-rejseplanen_000008600617", "Roskilde St.")
    private val morning = TripTime(LocalDateTime.of(2026, 12, 27, 9, 0))
    private val address = Place("55.6907,12.553", "Nørrebrogade 200", isStop = false)

    @Test
    fun `reads stops and addresses`() = runBlocking {
        val places = api(fixture("geocode.json")).searchPlaces("roskilde", stopsOnly = true)
        assertEquals(roskilde.id, places.first().id)
        assertEquals("Tog, Bus · Roskilde Kommune", places.first().description)
        val found = places.last()
        assertEquals("Nørrebrogade 200", found.name)
        assertEquals("Adresse eller sted · Københavns Kommune", found.description)
        assertTrue(Regex("""55\.\d+,12\.\d+""").matches(found.id), found.id)
        assertEquals("STOP", requests.single().url.parameters["type"])
        assertTrue("github.com" in requests.single().headers["User-Agent"]!!)
    }

    @Test
    fun `reads departures in Danish time`() = runBlocking {
        val departures = api(fixture("stoptimes.json")).departures(roskilde)
        val late = departures.first { it.line == "RE 2558" }
        assertEquals("20:23 (+2)", late.time.label())
        assertEquals("Helsingør St.", late.describe())
        assertEquals("CPH Lufthavn · spor 6", departures.first().describe())
        assertNull(departures.first { it.line == "358" }.time.live)
    }

    @Test
    fun `reads trips`() = runBlocking {
        val query = TripQuery(roskilde, address, TripTime(LocalDateTime.of(2026, 7, 1, 8, 0), arriveBy = true))
        val page = api(fixture("plan.json")).trips(query, cursor = "LATER|1")
        val trip = page.trips.first()
        assertEquals("20:23 (+2)", trip.departure.label())
        assertEquals("46 min · 1 skift · RE 2558, M3", trip.summary())
        assertEquals("Gå til København H (Metro)", trip.legs[1].describe())
        assertEquals("M3 via Frederiksberg · af 21:04 Nørrebros Runddel St. (Metro)", trip.legs[2].describe())
        assertEquals("Gå til Nørrebrogade 200", trip.legs.last().describe())
        assertEquals("Skift", page.trips[1].legs[1].describe())
        assertEquals("LATER|1798228740", page.later)
        val sent = requests.single().url.parameters
        assertEquals("2026-07-01T08:00:00+02:00", sent["time"])
        assertEquals("true", sent["arriveBy"])
        assertEquals("LATER|1", sent["pageCursor"])
    }

    @Test
    fun `shows trains that are overtaken, once each`() = runBlocking {
        val query = TripQuery(Place("dk-rejseplanen_000008600611", "Ringsted St."), Place("", "København H"), morning)
        val trips = api(fixture("plan-overtaken.json")).trips(query).trips
        assertEquals("true", requests.single().url.parameters["slowDirect"])
        val shown = trips.take(4).map { "${it.departure.label()} ${it.legs.single().name}" }
        assertEquals(listOf("09:13 RE 52214", "09:33 IC 116", "09:36 ICL 18", "09:54 IC 818"), shown)
        assertEquals(trips.size, trips.map { it.rides.single().rideId }.toSet().size)
    }

    @Test
    fun `leaves out trains going the opposite way`() = runBlocking {
        val query = TripQuery(Place("dk-rejseplanen_000008600773", "Glumsø St."), Place("", "København H"), morning)
        val trips = api(fixture("plan-arrive.json")).trips(query).trips
        assertEquals(setOf("Glumsø St."), trips.map { it.legs.first().from.name }.toSet())
        assertEquals("RE 52210", trips.last().rides.single().name)
        assertEquals(5, trips.size)
    }

    @Test
    fun `reads every stop of a train`() = runBlocking {
        val ride = api(mapOf("trip" to "trip.json", "plan" to "plan.json"))
            .ride("20261225_20:33_dk-rejseplanen_174131997")
        assertEquals("20261225_20:33_dk-rejseplanen_174131997", requests.first().url.parameters["tripId"])
        assertEquals("Mod Østerport St.", ride.title())
        assertEquals("DSB", ride.operator)
        assertEquals(18, ride.stops.size)
        assertEquals("20:33 (+5)", ride.stops.first().time.label())
        val mine = ride.stops.first { it.id == roskilde.id }
        assertEquals("21:54", mine.time.label())
        assertEquals("Du står på · ank. 21:50 (+1)", mine.describe("Du står på"))
        assertEquals("spor 2", ride.stops.first { it.name == "Høje Taastrup St." }.describe(null))
        assertEquals("spor 1", ride.stops.last().describe(null))
        val now = LocalDateTime.of(2026, 12, 25, 21, 54, 30)
        assertEquals("Viby Sjælland St.", ride.stops.last { it.isPassed(now) }.name)
    }

    @Test
    fun `leaves out stations the train passes`() = runBlocking {
        val ride = api(mapOf("trip" to "trip-passing.json", "plan" to "plan-timetable.json"))
            .ride("20261227_17:08_dk-rejseplanen_174134396")
        assertEquals(
            listOf("København H", "København Syd St.", "Ringsted St.", "Næstved St.", "Lundby St.", "Vordingborg St."),
            ride.stops.map { it.name },
        )
        assertEquals("OFF", requests.last().url.parameters["realtimeMode"])
    }

    @Test
    fun `plans with the timetable, and looks back for late trips`() = runBlocking {
        val api = api(mapOf("plan" to "plan.json", "stoptimes" to "stoptimes.json"))
        api.trips(TripQuery(roskilde, address, morning))
        assertEquals("2026-12-27T09:00:00+01:00", requests.single().url.parameters["time"])
        requests.clear()
        api.trips(TripQuery(roskilde, address))
        val asked = LocalDateTime.parse(requests.first().url.parameters["time"]!!.take(16))
        assertTrue(asked < LocalDateTime.now(DANISH_TIME).minusMinutes(19))
        // Everything in the fixture has left, so it goes on to the next page.
        assertEquals("LATER|1798228740", requests.last().url.parameters["pageCursor"])
        api.departures(roskilde)
        assertTrue(requests.all { it.url.parameters["realtimeMode"] == "REALTIME_ANNOTATION_ONLY" })
    }

    @Test
    fun `tells when a change may be missed`() = runBlocking {
        val trip = api(fixture("plan.json")).trips(TripQuery(roskilde, address, morning)).trips.first()
        assertEquals(false, trip.missesChange)
        val first = trip.legs.first()
        val late = first.copy(to = first.to.copy(time = first.to.time.copy(live = first.to.time.planned.plusMinutes(30))))
        val missed = Trip(listOf(late) + trip.legs.drop(1))
        assertTrue(missed.summary().startsWith("Skiftet nås måske ikke"))
    }

    @Test
    fun `my location is named in the chosen language and sent as a position`() {
        val home = Shortcut(Place.MY_LOCATION, roskilde)
        assertEquals("fra Min placering", home.detail)
        val saved = Json.encodeToString(Shortcut.serializer(), home)
        assertEquals(home, Json.decodeFromString(Shortcut.serializer(), saved))
        assertEquals("55.4385,11.7865", Position(55.43849, 11.78651).id)
    }

    @Test
    fun `follows the chosen language`() = runBlocking {
        try {
            language = Language.ENGLISH
            val places = api(fixture("geocode.json")).searchPlaces("roskilde", stopsOnly = true)
            assertEquals("en", requests.single().url.parameters["language"])
            assertEquals("Train, Bus · Roskilde Kommune", places.first().description)
            val trip = api(fixture("plan.json")).trips(TripQuery(roskilde, address, morning)).trips.first()
            assertEquals("46 min · 1 change · RE 2558, M3", trip.summary())
            val time = TripTime(LocalDateTime.of(2026, 12, 28, 8, 0), arriveBy = true)
            assertEquals("Arrive Mon 28 Dec 08:00", time.label(LocalDate.of(2026, 12, 25)))
            assertEquals("Arrive tomorrow 08:00", time.label(LocalDate.of(2026, 12, 27)))
        } finally {
            language = Language.DANISH
        }
    }

    @Test
    fun `explains errors`() = runBlocking {
        val gone = assertFailsWith<TravelException> { api("{}", HttpStatusCode.NotFound).departures(roskilde) }
        assertTrue("Søg igen" in gone.message!!)
        val offline = TransitousApi(MockEngine { throw IOException() })
        assertTrue("Ingen forbindelse" in assertFailsWith<TravelException> { offline.departures(roskilde) }.message!!)
    }
}

class FormattingTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test
    fun `names the chosen time`() {
        assertEquals("Nu", TripTime.NOW.label(today))
        assertEquals("Afgang 20:05", TripTime(today.atTime(20, 5)).label(today))
        assertEquals("Ankomst i morgen 08:00", TripTime(today.plusDays(1).atTime(8, 0), true).label(today))
        assertEquals("ANK 08:00", TripTime(today.atTime(8, 0), arriveBy = true).shortLabel())
        assertEquals("Afgang man. 28. dec. 08:00", TripTime(today.plusDays(3).atTime(8, 0)).label(today))
    }

    @Test
    fun `rounds up to what the wheels can show`() {
        assertEquals(today.atTime(18, 55), today.atTime(18, 53, 40).roundUpToStep())
        assertEquals(today.atTime(18, 55), today.atTime(18, 55, 10).roundUpToStep())
        assertEquals(today.plusDays(1).atTime(0, 0), today.atTime(23, 58).roundUpToStep())
    }

    @Test
    fun `formats durations`() {
        assertEquals("59 min", formatDuration(59))
        assertEquals("1 t 5 min", formatDuration(65))
    }
}
