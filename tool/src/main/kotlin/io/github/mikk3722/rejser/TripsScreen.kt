package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

class TripsViewModel(store: Store, private val source: TravelSource, first: TripQuery) :
    ShortcutViewModel<TripPage>(store, Shortcut(first.from, first.to)) {
    val query = MutableStateFlow(first)

    override suspend fun fetch(cursor: String?) = source.trips(query.value, cursor)

    fun setTime(time: TripTime) {
        query.value = query.value.copy(time = time)
        load()
    }

    fun turnAround() {
        val turned = query.value.copy(from = query.value.to, to = query.value.from)
        query.value = turned
        shortcut.value = Shortcut(turned.from, turned.to)
        load()
    }
}

class TripsScreen(sealedActivity: SealedLightActivity, private val first: TripQuery) :
    LightScreen<Unit, TripsViewModel>(sealedActivity) {

    override val viewModelClass: Class<TripsViewModel> get() = TripsViewModel::class.java

    override fun createViewModel() = TripsViewModel(Store(lightContext.dataStore), travelSource, first)

    @Composable
    override fun Content() {
        val content by viewModel.content.collectAsState()
        val query by viewModel.query.collectAsState()
        val favourite by viewModel.favourite.collectAsState()

        ToolPage(
            title = favourite?.title ?: query.to.name,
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
                    onClick = { viewModel.load() },
                    contentDescription = texts.refresh,
                ),
            ),
        ) {
            when (val state = content) {
                Load.Busy -> Message(texts.findingTrips)
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.trips.isEmpty() -> Message(texts.noTrips)
                is Load.Done -> ScrollList {
                    if (query.time.at != null) {
                        Heading(query.time.label(LocalDate.now(DANISH_TIME)))
                    }
                    state.value.earlier?.let { Row2(texts.earlier, null) { viewModel.load(it) } }
                    state.value.trips.forEach { trip ->
                        Row2(
                            main = "${trip.departure.label()} – ${trip.arrival.label()}",
                            detail = trip.summary(),
                            strikethrough = trip.cancelled,
                        ) { navigateTo({ TripScreen(it, trip) }) }
                    }
                    state.value.later?.let { Row2(texts.later, null) { viewModel.load(it) } }
                }
            }
        }
    }
}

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
