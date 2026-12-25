package io.github.mikk3722.rejser

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.lightClickable
import com.thelightphone.sdk.ui.verticalGridUnitsAsDp
import kotlinx.coroutines.launch

private const val ROW_UNITS = 3.4f
private const val ROWS_BESIDE = 2
private const val TURNS = 1000

/**
 * A list to drag, where the row in the middle is the chosen one. Rows can also be tapped.
 * [wraps] makes it start over after the last row, as minutes do.
 */
@Composable
fun Wheel(
    count: Int,
    initial: Int,
    label: (Int) -> String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    wraps: Boolean = false,
) {
    val state = rememberLazyListState(if (wraps) count * (TURNS / 2) + initial else initial)
    val scope = rememberCoroutineScope()
    val changed by rememberUpdatedState(onChange)
    val rowHeight = ROW_UNITS.verticalGridUnitsAsDp()
    val halfRowPx = with(LocalDensity.current) { rowHeight.toPx() / 2 }
    val middle by remember {
        derivedStateOf {
            state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > halfRowPx) 1 else 0
        }
    }
    LaunchedEffect(state) { snapshotFlow { middle }.collect { changed(it % count) } }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = rowHeight * ROWS_BESIDE),
        modifier = modifier.height(rowHeight * (2 * ROWS_BESIDE + 1)),
    ) {
        items(if (wraps) count * TURNS else count) { index ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .lightClickable { scope.launch { state.animateScrollToItem(index) } },
            ) {
                LightText(
                    text = label(index % count),
                    variant = if (index == middle) LightTextVariant.Subheading else LightTextVariant.Copy,
                    lighten = index != middle,
                    maxLines = 1,
                )
            }
        }
    }
}
