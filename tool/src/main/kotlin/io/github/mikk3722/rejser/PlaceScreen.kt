package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.rememberPermissionRequestLauncher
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
    val results = MutableStateFlow<Load<List<Place>>?>(null)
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

    /** Set when LightOS has been asked to let the user decide, so the answer is looked up on return. */
    private var asked = false

    fun pickLocation(ask: () -> Unit, done: () -> Unit) {
        viewModelScope.launch {
            if (locator.isAllowed()) {
                done()
            } else {
                asked = true
                ask()
            }
        }
    }

    override fun onScreenShow(screen: SimpleLightScreen<Place>) {
        if (!asked) return
        asked = false
        viewModelScope.launch { if (locator.isAllowed()) screen.goBack(Place.MY_LOCATION) }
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
    private val offerLocation: Boolean = false,
) : LightScreen<Place, PlaceViewModel>(sealedActivity) {

    override val viewModelClass: Class<PlaceViewModel> get() = PlaceViewModel::class.java

    override fun createViewModel() =
        PlaceViewModel(Store(lightContext.dataStore), travelSource, stopsOnly)

    private val prompt = if (stopsOnly) texts.searchStop else texts.searchPlace

    private fun openSearch() = editText(
        title = prompt,
        text = viewModel.lastText,
        singleLine = true,
        // Or every key changes after the first letter
        autoCapitalize = false,
        submitIcon = LightIcons.SEARCH,
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.search(result.text) }

    // One of these can follow right after another. Without the key it would show the places of the first.
    @Composable
    override fun Content() = key(this) { Page() }

    @Composable
    private fun Page() {
        val results by viewModel.results.collectAsState()
        val permission = rememberPermissionRequestLauncher(LOCATION_PERMISSION)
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
                Load.Busy -> Message(texts.searching)
                is Load.Failed -> Message(state.message)
                is Load.Done if state.value.isEmpty() -> Message(texts.noPlaces)
                is Load.Done -> ScrollList { Places(state.value) }
                null -> ScrollList {
                    Row2(prompt, null, onClick = ::openSearch)
                    if (offerLocation) {
                        Row2(texts.myLocation, null) {
                            viewModel.pickLocation(ask = { permission?.launch() }) { goBack(Place.MY_LOCATION) }
                        }
                    }
                    Places(recent)
                }
            }
        }
    }

    @Composable
    private fun Places(places: List<Place>) {
        places.forEach { place ->
            Row2(place.name, place.description) {
                viewModel.pick(place) { goBack(place) }
            }
        }
    }
}
