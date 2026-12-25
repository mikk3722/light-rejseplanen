package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class DeparturesViewModel(
    private val store: Store,
    private val api: RejseplanApi,
    private val stop: Place,
) : LightViewModel<Unit>() {
    val departures = MutableStateFlow<Load<List<Departure>>>(Load.Idle)
    private var loading: Job? = null

    init {
        load()
    }

    fun load() {
        loading?.cancel()
        departures.value = Load.Busy
        loading = viewModelScope.launch {
            departures.value = try {
                Load.Done(api.departures(store.requireKey(), stop))
            } catch (e: RejseplanException) {
                Load.Failed(e.message.orEmpty())
            }
        }
    }
}

class DeparturesScreen(sealedActivity: SealedLightActivity, private val stop: Place) :
    LightScreen<Unit, DeparturesViewModel>(sealedActivity) {

    override val viewModelClass: Class<DeparturesViewModel> get() = DeparturesViewModel::class.java

    override fun createViewModel() =
        DeparturesViewModel(Store(lightContext.dataStore), RejseplanApi.shared, stop)

    @Composable
    override fun Content() {
        val departures by viewModel.departures.collectAsState()

        ToolPage(
            title = stop.name,
            onBack = { goBack() },
            rightButton = LightBarButton.LightIcon(
                LightIcons.REFRESH,
                onClick = viewModel::load,
                contentDescription = "Opdater",
            ),
        ) {
            when (val state = departures) {
                Load.Idle, Load.Busy -> Message("Henter afgange…")
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.isEmpty() -> Message("Ingen afgange den næste time.")
                is Load.Done -> ScrollList {
                    state.value.forEach { departure ->
                        Row2(
                            main = "${departure.time.label()} ${departure.line}",
                            detail = departure.describe(),
                            strikethrough = departure.cancelled,
                        )
                    }
                }
            }
        }
    }
}
