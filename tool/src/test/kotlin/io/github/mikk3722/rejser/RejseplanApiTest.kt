package io.github.mikk3722.rejser

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RejseplanApiTest {
    private val urls = mutableListOf<Url>()

    private fun fixture(name: String) =
        checkNotNull(javaClass.getResource("/$name")) { name }.readText()

    private fun api(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        RejseplanApi(MockEngine { urls += it.url; respond(body, status) })

    private val roskilde = Place("A=1@O=Roskilde St.@L=8600617@", "Roskilde St.")

    @Test
    fun `reads real location answer`() = runBlocking {
        val places = api(fixture("location-roskilde.json")).searchPlaces("k", "roskilde")
        assertEquals("Roskilde St.", places.first().name)
        assertTrue(places.first().isStop)
        assertEquals("/api/location.name", urls.single().encodedPath)
        assertEquals("k", urls.single().parameters["accessId"])
    }

    @Test
    fun `reads real departure answer`() = runBlocking {
        val departures = api(fixture("departures-8600617.json")).departures("k", roskilde)
        val train = departures.first { it.line == "Re 54541" }
        assertEquals("11:10 (+2)", train.time.label())
        assertEquals("Holbæk St. · spor 1", train.describe())
        assertEquals(departures.sortedBy { it.time.actual }, departures)
        assertEquals(roskilde.id, urls.single().parameters["id"])
    }

    @Test
    fun `reads trip across midnight`() = runBlocking {
        val query = TripQuery(roskilde, roskilde, LocalDateTime.of(2026, 12, 25, 23, 30), arriveBy = true)
        val page = api(fixture("trip.json")).trips("k", query, scroll = "1|OF|y")
        val trip = page.trips.single()
        assertEquals("1|OF|y", page.later)
        assertEquals(45, trip.durationMinutes)
        assertEquals(1, trip.changes)
        assertTrue(trip.cancelled)
        assertEquals("Gå til Roskilde St.", trip.legs[0].describe())
        assertEquals(
            "Re 54541 mod Østerport St. · nyt spor 3 · af 00:12 (+2) København H",
            trip.legs[1].describe(),
        )
        val sent = urls.single().parameters
        assertEquals("2026-12-25", sent["date"])
        assertEquals("23:30", sent["time"])
        assertEquals("1", sent["searchForArrival"])
        assertEquals("1|OF|y", sent["context"])
    }

    @Test
    fun `no result is an empty page`() = runBlocking {
        val api = api("""{"errorCode":"SVC_NO_RESULT"}""", HttpStatusCode.BadRequest)
        assertEquals(emptyList(), api.trips("k", TripQuery(roskilde, roskilde)).trips)
    }

    @Test
    fun `reads errors sent as XML`() = runBlocking {
        val xml = """<?xml version="1.0"?><Error serverVersion="2.57.4.0" errorCode="API_QUOTA" errorText="x"/>"""
        val error = assertFailsWith<RejseplanException> {
            api(xml, HttpStatusCode.BadRequest).departures("k", roskilde)
        }
        assertTrue("kvote" in error.message!!)
    }

    @Test
    fun `errors are explained without the key`() = runBlocking {
        val refused = assertFailsWith<RejseplanException> {
            api(fixture("error-auth.json"), HttpStatusCode.Forbidden).departures("secret", roskilde)
        }
        assertTrue("nøglen" in refused.message!!)
        val offline = RejseplanApi(MockEngine { throw IOException(it.url.toString()) })
        val failed = assertFailsWith<RejseplanException> { offline.departures("secret", roskilde) }
        assertFalse("secret" in failed.stackTraceToString())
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
