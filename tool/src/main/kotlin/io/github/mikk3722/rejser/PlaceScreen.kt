package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaceViewModel(
    private val store: Store,
    private val source: TravelSource,
    private val stopsOnly: Boolean,
) : LightViewModel<Place>() {
    val recent: StateFlow<List<Place>> = store.recentPlaces
        .map { places -> places.filter { it.isStop || !stopsOnly } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val results = MutableStateFlow<Load<List<Place>>>(Load.Idle)
    var lastText = ""
        private set
    private var search: Job? = null

    fun search(text: String) {
        if (text.isBlank()) return
        lastText = text.trim()
        search?.cancel()
        results.value = Load.Busy
        search = viewModelScope.launch {
            results.value = try {
                Load.Done(source.searchPlaces(lastText, stopsOnly))
            } catch (e: TravelException) {
                Load.Failed(e.message.orEmpty())
            }
        }
    }

    fun pick(place: Place, done: () -> Unit) {
        viewModelScope.launch {
            store.addRecentPlace(place)
            done()
        }
    }
}

/** Search for a stop or an address. Closes with the chosen place. */
class PlaceScreen(
    sealedActivity: SealedLightActivity,
    private val title: String,
    private val stopsOnly: Boolean,
) : LightScreen<Place, PlaceViewModel>(sealedActivity) {

    override val viewModelClass: Class<PlaceViewModel> get() = PlaceViewModel::class.java

    override fun createViewModel() =
        PlaceViewModel(Store(lightContext.dataStore), travelSource, stopsOnly)

    private val prompt = if (stopsOnly) "Søg stoppested" else "Søg stop eller adresse"

    private fun openSearch() = editText(
        title = prompt,
        text = viewModel.lastText,
        singleLine = true,
        submitIcon = LightIcons.SEARCH,
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.search(result.text) }

    @Composable
    override fun Content() {
        val results by viewModel.results.collectAsState()
        val recent by viewModel.recent.collectAsState()

        ToolPage(
            title = title,
            onBack = { goBack() },
            rightButton = LightBarButton.LightIcon(
                LightIcons.SEARCH,
                onClick = ::openSearch,
                contentDescription = prompt,
            ),
        ) {
            when (val state = results) {
                Load.Busy -> Message("Søger…")
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.isEmpty() -> Message("Ingen steder fundet.")
                is Load.Done -> ScrollList { Places(state.value) }
                Load.Idle -> ScrollList {
                    Row2(prompt, null, onClick = ::openSearch)
                    Places(recent)
                }
            }
        }
    }

    @Composable
    private fun Places(places: List<Place>) {
        places.forEach { place ->
            Row2(place.name, if (place.isStop) place.area else listOfNotNull("Adresse eller sted", place.area).joinToString(" · ")) {
                viewModel.pick(place) { goBack(place) }
            }
        }
    }
}
