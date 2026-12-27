package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class NewTrip(val from: Place? = null, val to: Place? = null, val time: TripTime = TripTime.NOW) {
    val query: TripQuery?
        get() = if (from != null && to != null) TripQuery(from, to, time) else null
}

class NewTripViewModel : LightViewModel<Unit>() {
    val trip = MutableStateFlow(NewTrip())

    fun setFrom(place: Place) = trip.update { it.copy(from = place) }
    fun setTo(place: Place) = trip.update { it.copy(to = place) }
    fun setTime(time: TripTime) = trip.update { it.copy(time = time) }
}

class NewTripScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, NewTripViewModel>(sealedActivity) {

    override val viewModelClass: Class<NewTripViewModel> get() = NewTripViewModel::class.java

    override fun createViewModel() = NewTripViewModel()

    // Choosing where from goes straight on to where to, the first time.
    private fun pickFrom() = navigateTo({ PlaceScreen(it, texts.from, stopsOnly = false, offerLocation = true) }) { place ->
        viewModel.setFrom(place)
        if (viewModel.trip.value.to == null) pickTo()
    }

    private fun pickTo() =
        navigateTo({ PlaceScreen(it, texts.to, stopsOnly = false) }, viewModel::setTo)

    @Composable
    override fun Content() {
        val trip by viewModel.trip.collectAsState()

        ToolPage(
            title = texts.newTripTitle,
            onBack = { goBack() },
            bottomItems = listOf(
                trip.query?.let { query ->
                    LightBarButton.Text(texts.findTrip) { navigateTo({ TripsScreen(it, query) }) }
                },
            ),
        ) {
            ScrollList {
                Row2(trip.from?.title ?: texts.pickPlace, texts.from, onClick = ::pickFrom)
                Row2(trip.to?.title ?: texts.pickPlace, texts.to, onClick = ::pickTo)
                Row2(trip.time.label(LocalDate.now(DANISH_TIME)), texts.time) {
                    navigateTo({ TimeScreen(it, trip.time) }, viewModel::setTime)
                }
            }
        }
    }
}
