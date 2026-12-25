package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TripsViewModel(
    private val store: Store,
    private val api: RejseplanApi,
    private val query: TripQuery,
) : LightViewModel<Unit>() {
    private val savedTrip = SavedTrip(query.from, query.to)
    val isSaved: StateFlow<Boolean> = store.saved
        .map { savedTrip in it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val page = MutableStateFlow<Load<TripPage>>(Load.Idle)
    private var loading: Job? = null

    init {
        load()
    }

    /** [scroll] is where to continue from, taken from the page being shown. */
    fun load(scroll: String? = null) {
        loading?.cancel()
        page.value = Load.Busy
        loading = viewModelScope.launch {
            page.value = try {
                Load.Done(api.trips(store.requireKey(), query, scroll))
            } catch (e: RejseplanException) {
                Load.Failed(e.message.orEmpty())
            }
        }
    }

    fun toggleSaved() {
        viewModelScope.launch { store.toggleSaved(savedTrip) }
    }
}

class TripsScreen(sealedActivity: SealedLightActivity, private val query: TripQuery) :
    LightScreen<Unit, TripsViewModel>(sealedActivity) {

    override val viewModelClass: Class<TripsViewModel> get() = TripsViewModel::class.java

    override fun createViewModel() =
        TripsViewModel(Store(lightContext.dataStore), RejseplanApi.shared, query)

    @Composable
    override fun Content() {
        val page by viewModel.page.collectAsState()
        val isSaved by viewModel.isSaved.collectAsState()
        val shown = (page as? Load.Done)?.value

        ToolPage(
            title = query.to.name,
            onBack = { goBack() },
            rightButton = LightBarButton.LightIcon(
                if (isSaved) LightIcons.STAR else LightIcons.STAR_OUTLINE,
                onClick = viewModel::toggleSaved,
                contentDescription = if (isSaved) "Glem rejsen" else "Gem rejsen",
            ),
            bottomItems = listOf(
                shown?.earlier?.let { LightBarButton.Text("FØR") { viewModel.load(it) } },
                LightBarButton.LightIcon(
                    LightIcons.REFRESH,
                    onClick = { viewModel.load() },
                    contentDescription = "Opdater",
                ),
                shown?.later?.let { LightBarButton.Text("SENERE") { viewModel.load(it) } },
            ),
        ) {
            when (val state = page) {
                Load.Idle, Load.Busy -> Message("Finder rejser…")
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.trips.isEmpty() -> Message("Ingen rejser fundet.")
                is Load.Done -> ScrollList {
                    state.value.trips.forEach { trip ->
                        Row2(
                            main = "${trip.departure.label()} – ${trip.arrival.label()}",
                            detail = trip.summary(),
                            strikethrough = trip.cancelled,
                        ) { navigateTo({ TripScreen(it, trip) }) }
                    }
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
                    Row2("${leg.from.time.label()} ${leg.from.name}", leg.describe(), leg.cancelled)
                }
                val end = trip.legs.last().to
                Row2("${end.time.label()} ${end.name}", "Fremme")
            }
        }
    }
}
