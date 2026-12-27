package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons

class DeparturesViewModel(store: Store, private val source: TravelSource, private val stop: Place) :
    ShortcutViewModel<List<Departure>>(store, Shortcut(stop)) {
    override suspend fun fetch(cursor: String?) = source.departures(stop)
}

class DeparturesScreen(sealedActivity: SealedLightActivity, private val stop: Place) :
    LightScreen<Unit, DeparturesViewModel>(sealedActivity) {

    override val viewModelClass: Class<DeparturesViewModel> get() = DeparturesViewModel::class.java

    override fun createViewModel() = DeparturesViewModel(Store(lightContext.dataStore), travelSource, stop)

    @Composable
    override fun Content() {
        val content by viewModel.content.collectAsState()
        val refreshing by viewModel.refreshing.collectAsState()
        val favourite by viewModel.favourite.collectAsState()

        ToolPage(
            title = favourite?.title ?: stop.name,
            onBack = { goBack() },
            rightButton = starButton(
                isFavourite = favourite != null,
                onAdd = viewModel::addFavourite,
                onEdit = { favourite?.let { chosen -> navigateTo({ FavouriteScreen(it, chosen) }) } },
            ),
            bottomItems = listOf(
                LightBarButton.LightIcon(
                    LightIcons.REFRESH,
                    onClick = { viewModel.refresh() },
                    contentDescription = texts.refresh,
                ),
            ),
        ) {
            when (val state = content) {
                Load.Busy -> Message(texts.findingDepartures)
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.isEmpty() -> Message(texts.noDepartures)
                is Load.Done -> ScrollList(refreshing) {
                    ByDay(state.value, { it.time.planned }) { departure ->
                        Row2(
                            main = "${departure.time.label()} ${departure.line}",
                            detail = departure.describe(),
                            strikethrough = departure.cancelled,
                            onClick = departure.rideId?.let { id ->
                                {
                                    val ride = RideRef(id, departure.line, boardAt = departure.stopId)
                                    navigateTo({ RideScreen(it, ride) })
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
