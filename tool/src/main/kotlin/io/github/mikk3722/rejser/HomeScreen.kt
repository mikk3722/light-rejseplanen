package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime

data class HomeState(
    val from: Place? = null,
    val to: Place? = null,
    val time: LocalDateTime? = null,
    val arriveBy: Boolean = false,
    val badTime: Boolean = false,
) {
    val query: TripQuery?
        get() = if (from != null && to != null) TripQuery(from, to, time, arriveBy) else null
}

class HomeViewModel(store: Store) : LightViewModel<Unit>() {
    val state = MutableStateFlow(HomeState())
    val saved: StateFlow<List<SavedTrip>> =
        store.saved.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** null until it has been read from the phone */
    val key: StateFlow<String?> = store.key.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setFrom(place: Place) = state.update { it.copy(from = place) }
    fun setTo(place: Place) = state.update { it.copy(to = place) }
    fun swap() = state.update { it.copy(from = it.to, to = it.from) }
    fun toggleArriveBy() = state.update { it.copy(arriveBy = !it.arriveBy) }

    fun setTime(text: String) {
        val time = parseTime(text, LocalDateTime.now())
        state.update { it.copy(time = time, badTime = time == null && text.isNotBlank()) }
    }
}

@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, HomeViewModel>(sealedActivity) {

    override val viewModelClass: Class<HomeViewModel> get() = HomeViewModel::class.java

    override fun createViewModel() = HomeViewModel(Store(lightContext.dataStore))

    private fun pick(title: String, stopsOnly: Boolean = false, onPicked: (Place) -> Unit) =
        navigateTo({ PlaceScreen(it, title, stopsOnly) }, onPicked)

    private fun editTime(current: LocalDateTime?) = editText(
        title = "Klokken (tom = nu)",
        text = current?.clock().orEmpty(),
        singleLine = true,
        submitLabel = "OK",
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.setTime(result.text) }

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val saved by viewModel.saved.collectAsState()
        val key by viewModel.key.collectAsState()

        ToolPage(
            title = "Rejser",
            onBack = null,
            bottomItems = listOf(
                LightBarButton.LightIcon(
                    LightIcons.SETTINGS,
                    onClick = { navigateTo(::SettingsScreen) },
                    contentDescription = "Indstillinger",
                ),
                LightBarButton.Text("AFGANGE") {
                    pick("Afgange fra", stopsOnly = true) { stop ->
                        navigateTo({ DeparturesScreen(it, stop) })
                    }
                },
                LightBarButton.LightIcon(
                    LightIcons.REVERSE_ORDER,
                    onClick = viewModel::swap,
                    contentDescription = "Byt om på fra og til",
                ),
            ),
        ) {
            ScrollList {
                if (key == "") {
                    Row2("Indtast nøgle", "Du skal bruge en gratis nøgle fra Rejseplan Labs") {
                        navigateTo(::SettingsScreen)
                    }
                }
                Row2(state.from?.name ?: "Vælg sted", "Fra") { pick("Fra", onPicked = viewModel::setFrom) }
                Row2(state.to?.name ?: "Vælg sted", "Til") { pick("Til", onPicked = viewModel::setTo) }
                Row2(
                    state.time?.clock() ?: "Nu",
                    if (state.badTime) "Skriv klokken som 8:30" else "Tid",
                ) { editTime(state.time) }
                if (state.time != null) {
                    Row2(if (state.arriveBy) "Ankomst" else "Afgang", "Tiden gælder") {
                        viewModel.toggleArriveBy()
                    }
                }
                state.query?.let { query ->
                    Row2("Find rejse", null) { navigateTo({ TripsScreen(it, query) }) }
                }
                if (saved.isNotEmpty()) {
                    LightText("GEMTE REJSER", LightTextVariant.Fine)
                    saved.forEach { trip ->
                        Row2(trip.to.name, "fra ${trip.from.name}") {
                            navigateTo({ TripsScreen(it, TripQuery(trip.from, trip.to)) })
                        }
                    }
                }
            }
        }
    }
}
