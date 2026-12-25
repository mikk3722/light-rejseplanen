package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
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

    private fun save() = editText(
        title = "Gem som",
        text = stop.name,
        singleLine = true,
        submitLabel = "GEM",
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.save(result.text) }

    @Composable
    override fun Content() {
        val content by viewModel.content.collectAsState()
        val saved by viewModel.saved.collectAsState()

        ToolPage(
            title = saved?.title ?: stop.name,
            onBack = { goBack() },
            rightButton = saveButton(saved != null, onSave = ::save, viewModel::forget),
            bottomItems = listOf(
                LightBarButton.LightIcon(
                    LightIcons.REFRESH,
                    onClick = { viewModel.load() },
                    contentDescription = "Opdater",
                ),
            ),
        ) {
            when (val state = content) {
                Load.Busy -> Message("Henter afgange…")
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.isEmpty() -> Message("Ingen afgange fundet.")
                is Load.Done -> ScrollList {
                    state.value.forEach { departure ->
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
