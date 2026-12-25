package io.github.mikk3722.rejser

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.LocalDateTime

/** Which train, bus and so on to show, and where the user gets on and off, if known. */
data class RideRef(val id: String, val name: String, val boardAt: String? = null, val leaveAt: String? = null)

class RideViewModel(private val source: TravelSource, private val id: String) : LoadingViewModel<Ride>() {
    override suspend fun fetch(cursor: String?) = source.ride(id)
}

/** One train, bus and so on, with every stop it makes. */
class RideScreen(sealedActivity: SealedLightActivity, private val ref: RideRef) :
    LightScreen<Unit, RideViewModel>(sealedActivity) {

    override val viewModelClass: Class<RideViewModel> get() = RideViewModel::class.java

    override fun createViewModel() = RideViewModel(travelSource, ref.id)

    @Composable
    override fun Content() {
        val content by viewModel.content.collectAsState()

        ToolPage(
            title = ref.name,
            onBack = { goBack() },
            rightButton = LightBarButton.LightIcon(
                LightIcons.REFRESH,
                onClick = { viewModel.load() },
                contentDescription = texts.refresh,
            ),
        ) {
            when (val state = content) {
                Load.Busy -> Message(texts.findingStops)
                is Load.Failed -> Message(state.message)
                is Load.Done -> Stops(state.value, Modifier.weight(1f))
            }
        }
    }

    @Composable
    private fun Stops(ride: Ride, modifier: Modifier) {
        val now = LocalDateTime.now(DANISH_TIME)
        val scroll = rememberScrollState()
        // Start at the user's own stop, or else at the next one.
        val startAt = ride.stops.indexOfFirst { it.id == ref.boardAt }.takeIf { it >= 0 }
            ?: ride.stops.indexOfFirst { !it.isPassed(now) }
        var startY by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(startY) { startY?.let { scroll.scrollTo(it) } }

        LightScrollView(
            modifier = modifier.fillMaxWidth().padding(start = 1f.gridUnitsAsDp()),
            scrollState = scroll,
        ) {
            Row2(ride.title(), ride.operator)
            ride.stops.forEachIndexed { index, stop ->
                Row2(
                    main = "${stop.time.label()} ${stop.name}",
                    detail = stop.describe(
                        role = when (stop.id) {
                            ref.boardAt -> texts.getOnHere
                            ref.leaveAt -> texts.getOffHere
                            else -> null
                        },
                    ),
                    strikethrough = stop.cancelled || ride.cancelled,
                    lighten = stop.isPassed(now),
                    modifier = if (index != startAt) Modifier else Modifier.onGloballyPositioned {
                        if (startY == null) startY = it.positionInParent().y.toInt()
                    },
                )
            }
        }
    }
}
