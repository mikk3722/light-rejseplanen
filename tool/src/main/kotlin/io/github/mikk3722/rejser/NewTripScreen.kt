package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime

data class NewTrip(
    val from: Place? = null,
    val to: Place? = null,
    val time: LocalDateTime? = null,
    val arriveBy: Boolean = false,
    val badTime: Boolean = false,
) {
    val query: TripQuery?
        get() = if (from != null && to != null) TripQuery(from, to, time, arriveBy) else null
}

class NewTripViewModel : LightViewModel<Unit>() {
    val trip = MutableStateFlow(NewTrip())

    fun setFrom(place: Place) = trip.update { it.copy(from = place) }
    fun setTo(place: Place) = trip.update { it.copy(to = place) }
    fun toggleArriveBy() = trip.update { it.copy(arriveBy = !it.arriveBy) }

    fun setTime(text: String) {
        val time = parseTime(text, LocalDateTime.now(DANISH_TIME))
        trip.update { it.copy(time = time, badTime = time == null && text.isNotBlank()) }
    }
}

class NewTripScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, NewTripViewModel>(sealedActivity) {

    override val viewModelClass: Class<NewTripViewModel> get() = NewTripViewModel::class.java

    override fun createViewModel() = NewTripViewModel()

    // Choosing where from goes straight on to where to, the first time.
    private fun pickFrom() = navigateTo({ PlaceScreen(it, "Fra", stopsOnly = false) }) { place ->
        viewModel.setFrom(place)
        if (viewModel.trip.value.to == null) pickTo()
    }

    private fun pickTo() =
        navigateTo({ PlaceScreen(it, "Til", stopsOnly = false) }, viewModel::setTo)

    private fun editTime(current: LocalDateTime?) = editText(
        title = "Klokken (tom = nu)",
        text = current?.clock().orEmpty(),
        singleLine = true,
        submitLabel = "OK",
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.setTime(result.text) }

    @Composable
    override fun Content() {
        val trip by viewModel.trip.collectAsState()

        ToolPage(
            title = "Ny rejse",
            onBack = { goBack() },
            bottomItems = listOf(
                trip.query?.let { query ->
                    LightBarButton.Text("FIND REJSE") { navigateTo({ TripsScreen(it, query) }) }
                },
            ),
        ) {
            ScrollList {
                Row2(trip.from?.name ?: "Vælg sted", "Fra", onClick = ::pickFrom)
                Row2(trip.to?.name ?: "Vælg sted", "Til", onClick = ::pickTo)
                Row2(
                    trip.time?.clock() ?: "Nu",
                    if (trip.badTime) "Skriv klokken som 8:30" else "Tid",
                ) { editTime(trip.time) }
                if (trip.time != null) {
                    Row2(if (trip.arriveBy) "Ankomst" else "Afgang", "Tiden gælder") {
                        viewModel.toggleArriveBy()
                    }
                }
            }
        }
    }
}
