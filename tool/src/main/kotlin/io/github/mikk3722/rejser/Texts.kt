package io.github.mikk3722.rejser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

enum class Language(val code: String, val ownName: String, val texts: Texts) {
    DANISH("da", "Dansk", Danish),
    ENGLISH("en", "English", English),
}

/** The language in use. Screens that show [texts] follow along when it changes. */
var language by mutableStateOf(Language.DANISH)

val texts: Texts get() = language.texts

/** Every word the tool shows, except for names. */
interface Texts {
    val locale: Locale

    // Shared
    val back: String
    val refresh: String
    val from: String
    val to: String
    val cancelled: String
    fun track(track: String): String

    // Front page
    val newTrip: String
    val departuresButton: String
    val departures: String
    val departuresFrom: String
    val favourites: String
    val recent: String
    val nothingYet: String
    val settings: String
    fun from(place: String): String
    fun departuresFrom(place: String): String

    // Favourites
    val favourite: String
    val addFavourite: String
    val editFavourite: String
    val name: String
    val saveName: String
    val moveToTop: String
    val removeFavourite: String

    // Searching for places
    val pickPlace: String
    val searchStop: String
    val searchPlace: String
    val searching: String
    val noPlaces: String
    val myLocation: String
    val locating: String
    fun kind(kind: PlaceKind): String

    // Trips
    val newTripTitle: String
    val findTrip: String
    val findingTrips: String
    val noTrips: String
    val earlier: String
    val later: String
    val turnAround: String
    val arrived: String
    val walk: String
    val change: String
    val missedChange: String
    fun changes(count: Int): String
    fun duration(hours: Long, minutes: Long): String
    fun walkTo(place: String): String
    fun getOff(time: String, place: String): String

    // Departures and rides
    val findingDepartures: String
    val noDepartures: String
    val findingStops: String
    val getOnHere: String
    val getOffHere: String
    val skipped: String
    fun towards(place: String): String
    fun rideTo(place: String): String
    fun arrives(time: String): String

    // Time
    val time: String
    val now: String
    val departure: String
    val arrival: String
    val departureShort: String
    val arrivalShort: String
    val today: String
    val tomorrow: String
    val dayPattern: String
    val choose: String

    // Settings
    val dataTitle: String
    val dataDetail: String
    val timetablesTitle: String
    val timetablesDetail: String
    val mapTitle: String
    val mapDetail: String
    val privacyTitle: String
    val privacyDetail: String

    // Errors
    val offline: String
    val unreadable: String
    val gone: String
    val tooMany: String
    val noRide: String
    val locationNotAllowed: String
    val locationNotFound: String
    fun serviceError(status: Int): String
}

private object Danish : Texts {
    override val locale: Locale = Locale.forLanguageTag("da")

    override val back = "Tilbage"
    override val refresh = "Opdater"
    override val from = "Fra"
    override val to = "Til"
    override val cancelled = "Aflyst"
    override fun track(track: String) = "spor $track"

    override val newTrip = "NY REJSE"
    override val departuresButton = "AFGANGE"
    override val departures = "Afgange"
    override val departuresFrom = "Afgange fra"
    override val favourites = "FAVORITTER"
    override val recent = "SENESTE"
    override val nothingYet = "Dine rejser og stoppesteder kommer til at ligge her."
    override val settings = "Indstillinger"
    override fun from(place: String) = "fra $place"
    override fun departuresFrom(place: String) = "Afgange fra $place"

    override val favourite = "Favorit"
    override val addFavourite = "Gør til favorit"
    override val editFavourite = "Ret favorit"
    override val name = "Navn"
    override val saveName = "GEM"
    override val moveToTop = "Flyt øverst"
    override val removeFavourite = "Fjern fra favoritter"

    override val pickPlace = "Vælg sted"
    override val searchStop = "Søg stoppested"
    override val searchPlace = "Søg stop eller adresse"
    override val searching = "Søger…"
    override val noPlaces = "Ingen steder fundet."
    override val myLocation = "Min placering"
    override val locating = "Finder din placering og rejser…"
    override fun kind(kind: PlaceKind) = when (kind) {
        PlaceKind.ADDRESS -> "Adresse eller sted"
        PlaceKind.TRAIN -> "Tog"
        PlaceKind.S_TRAIN -> "S-tog"
        PlaceKind.METRO -> "Metro"
        PlaceKind.LIGHT_RAIL -> "Letbane"
        PlaceKind.BUS -> "Bus"
        PlaceKind.FERRY -> "Færge"
    }

    override val newTripTitle = "Ny rejse"
    override val findTrip = "FIND REJSE"
    override val findingTrips = "Finder rejser…"
    override val noTrips = "Ingen rejser fundet."
    override val earlier = "Tidligere"
    override val later = "Senere"
    override val turnAround = "Modsat vej"
    override val arrived = "Fremme"
    override val walk = "Gang"
    override val change = "Skift"
    override val missedChange = "Skiftet nås måske ikke"
    override fun changes(count: Int) = if (count == 0) "Direkte" else "$count skift"
    override fun duration(hours: Long, minutes: Long) = if (hours == 0L) "$minutes min" else "$hours t $minutes min"
    override fun walkTo(place: String) = "Gå til $place"
    override fun getOff(time: String, place: String) = "af $time $place"

    override val findingDepartures = "Henter afgange…"
    override val noDepartures = "Ingen afgange fundet."
    override val findingStops = "Henter stop…"
    override val getOnHere = "Du står på"
    override val getOffHere = "Du står af"
    override val skipped = "Springes over"
    override fun towards(place: String) = "mod $place"
    override fun rideTo(place: String) = "Til $place"
    override fun arrives(time: String) = "ank. $time"

    override val time = "Tid"
    override val now = "Nu"
    override val departure = "Afgang"
    override val arrival = "Ankomst"
    override val departureShort = "AFG"
    override val arrivalShort = "ANK"
    override val today = "I dag"
    override val tomorrow = "I morgen"
    override val dayPattern = "EEE d. MMM"
    override val choose = "VÆLG"

    override val dataTitle = "Data fra Transitous"
    override val dataDetail = "Kilder: transitous.org/sources"
    override val timetablesTitle = "Køreplaner og realtid"
    override val timetablesDetail = "Leveret af Rejsekort & Rejseplan A/S. Toolet er uofficielt."
    override val mapTitle = "Kort og adresser"
    override val mapDetail = "© OpenStreetMap-bidragydere"
    override val privacyTitle = "Privatliv"
    override val privacyDetail =
        "Dine søgninger sendes til Transitous, også din placering, når du vælger den. Favoritter bliver på telefonen."

    override val offline = "Ingen forbindelse. Tjek nettet og prøv igen."
    override val unreadable = "Svaret kunne ikke læses."
    override val gone = "Det findes ikke længere. Søg igen."
    override val tooMany = "For mange søgninger lige nu. Vent lidt og prøv igen."
    override val noRide = "Der er ingen oplysninger om denne tur."
    override val locationNotAllowed = "Appen må ikke bruge din placering. Tryk på Min placering under Ny rejse for at give lov."
    override val locationNotFound = "Din placering kunne ikke findes. Prøv igen udenfor."
    override fun serviceError(status: Int) = "Tjenesten svarede med en fejl ($status)."
}

private object English : Texts {
    override val locale: Locale = Locale.UK

    override val back = "Back"
    override val refresh = "Refresh"
    override val from = "From"
    override val to = "To"
    override val cancelled = "Cancelled"
    override fun track(track: String) = "platform $track"

    override val newTrip = "NEW TRIP"
    override val departuresButton = "STOPS"
    override val departures = "Departures"
    override val departuresFrom = "Departures from"
    override val favourites = "FAVOURITES"
    override val recent = "RECENT"
    override val nothingYet = "Your trips and stops will be here."
    override val settings = "Settings"
    override fun from(place: String) = "from $place"
    override fun departuresFrom(place: String) = "Departures from $place"

    override val favourite = "Favourite"
    override val addFavourite = "Make favourite"
    override val editFavourite = "Edit favourite"
    override val name = "Name"
    override val saveName = "SAVE"
    override val moveToTop = "Move to top"
    override val removeFavourite = "Remove from favourites"

    override val pickPlace = "Choose place"
    override val searchStop = "Search for a stop"
    override val searchPlace = "Search stop or address"
    override val searching = "Searching…"
    override val noPlaces = "No places found."
    override val myLocation = "My location"
    override val locating = "Finding your location and trips…"
    override fun kind(kind: PlaceKind) = when (kind) {
        PlaceKind.ADDRESS -> "Address or place"
        PlaceKind.TRAIN -> "Train"
        PlaceKind.S_TRAIN -> "S-train"
        PlaceKind.METRO -> "Metro"
        PlaceKind.LIGHT_RAIL -> "Light rail"
        PlaceKind.BUS -> "Bus"
        PlaceKind.FERRY -> "Ferry"
    }

    override val newTripTitle = "New trip"
    override val findTrip = "FIND TRIP"
    override val findingTrips = "Finding trips…"
    override val noTrips = "No trips found."
    override val earlier = "Earlier"
    override val later = "Later"
    override val turnAround = "Other way"
    override val arrived = "You have arrived"
    override val walk = "Walk"
    override val change = "Change"
    override val missedChange = "You may miss the change"
    override fun changes(count: Int) = when (count) {
        0 -> "Direct"
        1 -> "1 change"
        else -> "$count changes"
    }
    override fun duration(hours: Long, minutes: Long) = if (hours == 0L) "$minutes min" else "$hours h $minutes min"
    override fun walkTo(place: String) = "Walk to $place"
    override fun getOff(time: String, place: String) = "off $time $place"

    override val findingDepartures = "Finding departures…"
    override val noDepartures = "No departures found."
    override val findingStops = "Finding stops…"
    override val getOnHere = "Get on here"
    override val getOffHere = "Get off here"
    override val skipped = "Skipped"
    override fun towards(place: String) = "towards $place"
    override fun rideTo(place: String) = "To $place"
    override fun arrives(time: String) = "arr. $time"

    override val time = "Time"
    override val now = "Now"
    override val departure = "Depart"
    override val arrival = "Arrive"
    override val departureShort = "DEP"
    override val arrivalShort = "ARR"
    override val today = "Today"
    override val tomorrow = "Tomorrow"
    override val dayPattern = "EEE d MMM"
    override val choose = "CHOOSE"

    override val dataTitle = "Data from Transitous"
    override val dataDetail = "Sources: transitous.org/sources"
    override val timetablesTitle = "Timetables and live data"
    override val timetablesDetail = "Provided by Rejsekort & Rejseplan A/S. This tool is unofficial."
    override val mapTitle = "Map and addresses"
    override val mapDetail = "© OpenStreetMap contributors"
    override val privacyTitle = "Privacy"
    override val privacyDetail =
        "Your searches are sent to Transitous, and your location when you choose it. Favourites stay on the phone."

    override val offline = "No connection. Check it and try again."
    override val unreadable = "The answer could not be read."
    override val gone = "It no longer exists. Search again."
    override val tooMany = "Too many searches right now. Wait a little and try again."
    override val noRide = "There is no information about this ride."
    override val locationNotAllowed = "The tool may not use your location. Tap My location under New trip to allow it."
    override val locationNotFound = "Your location could not be found. Try again outside."
    override fun serviceError(status: Int) = "The service answered with an error ($status)."
}
