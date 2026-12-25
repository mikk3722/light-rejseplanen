package io.github.mikk3722.rejser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

// About as far ahead as the timetables go
private const val DAYS_AHEAD = 60

/** Choose now, or a day and time to leave or arrive. Closes with the choice. */
class TimeScreen(sealedActivity: SealedLightActivity, current: TripTime) :
    SimpleLightScreen<TripTime>(sealedActivity) {

    private val today = LocalDateTime.now(DANISH_TIME).toLocalDate()
    private val start = current.at ?: LocalDateTime.now(DANISH_TIME).roundUpToStep()
    private var day = ChronoUnit.DAYS.between(today, start.toLocalDate()).toInt().coerceIn(0, DAYS_AHEAD)
    private var hour = start.hour
    private var minute = start.minute / MINUTE_STEP
    private var arriveBy by mutableStateOf(current.arriveBy)

    private fun chosen() =
        TripTime(today.plusDays(day.toLong()).atTime(LocalTime.of(hour, minute * MINUTE_STEP)), arriveBy)

    @Composable
    override fun Content() {
        ToolPage(
            title = texts.time,
            onBack = { goBack() },
            bottomItems = listOf(LightBarButton.Text(texts.choose) { goBack(chosen()) }),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2f.gridUnitsAsDp()),
            ) {
                Choice(texts.now, selected = false) { goBack(TripTime.NOW) }
                Choice(texts.departure, selected = !arriveBy) { arriveBy = false }
                Choice(texts.arrival, selected = arriveBy) { arriveBy = true }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(Modifier.padding(horizontal = 1f.gridUnitsAsDp())) {
                    Wheel(
                        count = DAYS_AHEAD + 1,
                        initial = day,
                        label = { dayLabel(today.plusDays(it.toLong()), today) },
                        onChange = { day = it },
                        modifier = Modifier.weight(2.4f),
                    )
                    Wheel(
                        count = 24,
                        initial = hour,
                        label = { "%02d".format(it) },
                        onChange = { hour = it },
                        modifier = Modifier.weight(1f),
                        wraps = true,
                    )
                    Wheel(
                        count = 60 / MINUTE_STEP,
                        initial = minute,
                        label = { "%02d".format(it * MINUTE_STEP) },
                        onChange = { minute = it },
                        modifier = Modifier.weight(1f),
                        wraps = true,
                    )
                }
            }
        }
    }
}
