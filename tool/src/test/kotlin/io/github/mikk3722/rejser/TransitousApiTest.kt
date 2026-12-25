package io.github.mikk3722.rejser

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import java.io.IOException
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

    private val roskilde = Place("dk-rejseplanen_000008600617", "Roskilde St.")
    private val address = Place("55.6907,12.553", "Nørrebrogade 200", isStop = false)

    @Test
    fun `reads stops and addresses`() = runBlocking {
        val places = api(fixture("geocode.json")).searchPlaces("roskilde", stopsOnly = true)
        assertEquals(roskilde.copy(detail = "Tog, Bus · Roskilde Kommune"), places.first())
        val found = places.last()
        assertEquals("Nørrebrogade 200", found.name)
        assertEquals("Adresse eller sted · Københavns Kommune", found.detail)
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
        val query = TripQuery(roskilde, address, LocalDateTime.of(2026, 7, 1, 8, 0), arriveBy = true)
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
    fun `explains errors`() = runBlocking {
        val gone = assertFailsWith<TravelException> { api("{}", HttpStatusCode.NotFound).departures(roskilde) }
        assertTrue("Søg efter det igen" in gone.message!!)
        val offline = TransitousApi(MockEngine { throw IOException() })
        assertTrue("Ingen forbindelse" in assertFailsWith<TravelException> { offline.departures(roskilde) }.message!!)
    }
}

class FormattingTest {
    private val now = LocalDateTime.of(2026, 12, 25, 18, 53, 40)

    @Test
    fun `reads times as typed`() {
        for (text in listOf("20:05", "20.05", "2005", " 20 05 ")) {
            assertEquals(LocalDateTime.of(2026, 12, 25, 20, 5), parseTime(text, now), text)
        }
        assertEquals(LocalDateTime.of(2026, 12, 25, 18, 53), parseTime("18:53", now))
        assertEquals(LocalDateTime.of(2026, 12, 26, 8, 0), parseTime("8", now))
        assertEquals(LocalDateTime.of(2026, 12, 26, 8, 30), parseTime("830", now))
        for (text in listOf("", "24:00", "8:75", "snart")) assertNull(parseTime(text, now), text)
    }

    @Test
    fun `formats durations`() {
        assertEquals("59 min", formatDuration(59))
        assertEquals("1 t 5 min", formatDuration(65))
    }
}
