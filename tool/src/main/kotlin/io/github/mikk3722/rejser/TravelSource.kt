package io.github.mikk3722.rejser

/** [message] is shown to the user. */
class TravelException(message: String) : Exception(message)

/** Where the tool gets its data. Everything else only knows this interface. Failures are [TravelException]s. */
interface TravelSource {
    suspend fun searchPlaces(text: String, stopsOnly: Boolean): List<Place>

    /** [cursor] continues from an earlier page. The rest of the query must stay the same. */
    suspend fun trips(query: TripQuery, cursor: String? = null): TripPage

    suspend fun departures(stop: Place): List<Departure>

    /** [id] is the ride id of a [Leg] or a [Departure]. */
    suspend fun ride(id: String): Ride
}

/** The source in use. */
val travelSource: TravelSource by lazy { TransitousApi() }
