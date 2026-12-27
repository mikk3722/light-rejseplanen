package io.github.mikk3722.rejser

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.LocalDateTime

class TripsViewModel(store: Store, private val source: TravelSource, first: TripQuery) :
    ShortcutViewModel<TripPage>(store, Shortcut(first.from, first.to)) {
    val query = MutableStateFlow(first)

    /** The trips closest to what was asked for are last when looking back in time. */
    var startAtEnd = first.time.arriveBy
        private set

    // Kept for the pages that continue from the first one
    private var here: Position? = null

    override suspend fun fetch(cursor: String?): TripPage {
        val asked = query.value
        if (asked.usesLocation && (cursor == null || here == null)) here = locator.locate()
        return source.trips(asked.copy(from = asked.from.at(here), to = asked.to.at(here)), cursor)
    }

    private fun Place.at(position: Position?) =
        if (isHere && position != null) copy(id = position.id, name = title) else this

    fun showEarlier(cursor: String) {
        startAtEnd = true
        load(cursor)
    }

    fun showLater(cursor: String) {
        startAtEnd = false
        load(cursor)
    }

    private fun showFirst() {
        startAtEnd = query.value.time.arriveBy
        load()
    }

    fun setTime(time: TripTime) {
        query.value = query.value.copy(time = time)
        showFirst()
    }

    fun turnAround() {
        val turned = query.value.copy(from = query.value.to, to = query.value.from)
        query.value = turned
        shortcut.value = Shortcut(turned.from, turned.to)
        showFirst()
    }
}

class TripsScreen(sealedActivity: SealedLightActivity, private val first: TripQuery) :
    LightScreen<Unit, TripsViewModel>(sealedActivity) {

    override val viewModelClass: Class<TripsViewModel> get() = TripsViewModel::class.java

    override fun createViewModel() = TripsViewModel(Store(lightContext.dataStore), travelSource, first)

    @Composable
    override fun Content() {
        val content by viewModel.content.collectAsState()
        val refreshing by viewModel.refreshing.collectAsState()
        val query by viewModel.query.collectAsState()
        val favourite by viewModel.favourite.collectAsState()

        ToolPage(
            title = favourite?.title ?: query.to.title,
            onBack = { goBack() },
            rightButton = starButton(
                isFavourite = favourite != null,
                onAdd = viewModel::addFavourite,
                onEdit = { favourite?.let { chosen -> navigateTo({ FavouriteScreen(it, chosen) }) } },
            ),
            bottomItems = listOf(
                LightBarButton.LightIcon(
                    LightIcons.REVERSE_ORDER,
                    onClick = viewModel::turnAround,
                    contentDescription = texts.turnAround,
                ),
                LightBarButton.Text(query.time.shortLabel()) {
                    navigateTo({ TimeScreen(it, query.time) }, viewModel::setTime)
                },
                LightBarButton.LightIcon(
                    LightIcons.REFRESH,
                    onClick = { viewModel.refresh() },
                    contentDescription = texts.refresh,
                ),
            ),
        ) {
            when (val state = content) {
                Load.Busy -> Message(if (query.usesLocation) texts.locating else texts.findingTrips)
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.trips.isEmpty() -> Message(texts.noTrips)
                is Load.Done -> {
                    // Those that have left are above, in reach but out of the way.
                    val now = LocalDateTime.now(DANISH_TIME)
                    val next = state.value.trips.firstOrNull { !it.hasLeft(now) }
                        ?.takeIf { query.time.at == null && !viewModel.startAtEnd && it != state.value.trips.first() }
                    val start = rememberStart(next != null)
                    val atEnd = rememberScrollState(Int.MAX_VALUE)
                    ScrollList(refreshing, if (viewModel.startAtEnd) atEnd else start.scroll, start.list) {
                        if (query.time.at != null) Heading(query.time.label(LocalDate.now(DANISH_TIME)))
                        state.value.earlier?.let { Row2(texts.earlier, null) { viewModel.showEarlier(it) } }
                        ByDay(state.value.trips, { it.departure.planned }) { trip ->
                            Row2(
                                main = "${trip.departure.label()} – ${trip.arrival.label()}",
                                detail = trip.summary(),
                                strikethrough = trip.cancelled,
                                lighten = trip.hasLeft(now),
                                modifier = if (trip == next) start.row else Modifier,
                            ) { navigateTo({ TripScreen(it, trip) }) }
                        }
                        state.value.later?.let { Row2(texts.later, null) { viewModel.showLater(it) } }
                    }
                }
            }
        }
    }
}

private val TripQuery.usesLocation: Boolean get() = from.isHere || to.isHere

/** One trip, leg by leg. */
class TripScreen(sealedActivity: SealedLightActivity, private val trip: Trip) :
    SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        ToolPage(title = formatDuration(trip.durationMinutes), onBack = { goBack() }) {
            ScrollList {
                trip.legs.forEach { leg ->
                    Row2(
                        main = "${leg.from.time.label()} ${leg.from.name}",
                        detail = leg.describe(),
                        strikethrough = leg.cancelled,
                        onClick = leg.rideId?.let { id ->
                            {
                                val ride = RideRef(id, leg.name, leg.from.stopId, leg.to.stopId)
                                navigateTo({ RideScreen(it, ride) })
                            }
                        },
                    )
                }
                val end = trip.legs.last().to
                Row2("${end.time.label()} ${end.name}", texts.arrived)
            }
        }
    }
}
