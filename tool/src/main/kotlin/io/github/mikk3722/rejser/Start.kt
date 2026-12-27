package io.github.mikk3722.rejser

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent

/** Makes a list open at one of its rows: [list] goes on the list and [row] on that row. */
class Start(val scroll: ScrollState, val list: Modifier, val row: Modifier)

/** [hasRow] is false when there is no such row. The list then opens at the top. */
@Composable
fun rememberStart(hasRow: Boolean): Start {
    val scroll = rememberScrollState()
    // Only when it opens. A newer answer must not move what the user is looking at.
    val opensAtRow = remember { hasRow }
    var rowY by remember { mutableStateOf<Int?>(null) }
    // Nothing is drawn until it is in place, or the list would be seen to jump.
    var inPlace by remember { mutableStateOf(!opensAtRow) }
    LaunchedEffect(rowY) {
        rowY?.let {
            scroll.scrollTo(it)
            inPlace = true
        }
    }
    return Start(
        scroll = scroll,
        list = Modifier.drawWithContent { if (inPlace) drawContent() },
        row = if (!opensAtRow) Modifier else Modifier.onGloballyPositioned {
            if (rowY == null) rowY = it.positionInParent().y.toInt()
        },
    )
}
