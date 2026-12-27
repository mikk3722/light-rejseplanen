package io.github.mikk3722.rejser

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBottomBarItem
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarButton
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.LocalDateTime

// What is shown is dimmed while a newer answer is on its way.
private const val REFRESHING_ALPHA = 0.5f

/** The state of a list that is fetched from the network. */
sealed interface Load<out T> {
    data object Busy : Load<Nothing>
    data class Failed(val message: String) : Load<Nothing>
    data class Done<T>(val value: T) : Load<T>
}

@Composable
fun ToolPage(
    title: String,
    onBack: (() -> Unit)?,
    rightButton: LightTopBarButton? = null,
    bottomItems: List<LightBottomBarItem?> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val themeColors by LightThemeController.colors.collectAsState()
    LightTheme(colors = themeColors) {
        Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
            LightTopBar(
                leftButton = onBack?.let {
                    LightBarButton.LightIcon(LightIcons.BACK, onClick = it, contentDescription = texts.back)
                },
                center = LightTopBarCenter.Text(title),
                rightButton = rightButton,
                modifier = Modifier.padding(bottom = 0.5f.gridUnitsAsDp()),
            )
            Column(Modifier.weight(1f).fillMaxWidth(), content = content)
            if (bottomItems.isNotEmpty()) LightBottomBar(items = bottomItems)
        }
    }
}

/** An empty star makes a favourite in one tap. A full one opens it to rename, move or remove. */
fun starButton(isFavourite: Boolean, onAdd: () -> Unit, onEdit: () -> Unit) = LightBarButton.LightIcon(
    if (isFavourite) LightIcons.STAR else LightIcons.STAR_OUTLINE,
    onClick = if (isFavourite) onEdit else onAdd,
    contentDescription = if (isFavourite) texts.editFavourite else texts.addFavourite,
)

@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    LightText(
        text = text,
        variant = LightTextVariant.Copy,
        underline = selected,
        modifier = Modifier.lightClickable(onClick = onClick).padding(vertical = 0.5f.gridUnitsAsDp()),
    )
}

@Composable
fun ColumnScope.ScrollList(
    refreshing: Boolean = false,
    scrollState: ScrollState = rememberScrollState(),
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    LightScrollView(
        modifier = modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(start = 1f.gridUnitsAsDp())
            .alpha(if (refreshing) REFRESHING_ALPHA else 1f),
        scrollState = scrollState,
        content = content,
    )
}

@Composable
fun ColumnScope.Message(text: String) {
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        LightText(
            text = text,
            variant = LightTextVariant.Copy,
            align = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2f.gridUnitsAsDp()),
        )
    }
}

/** Calls [row] for each item, with the day above the first one of every day but today. */
@Composable
fun <T> ByDay(items: List<T>, time: (T) -> LocalDateTime, row: @Composable (T) -> Unit) {
    val today = LocalDate.now(DANISH_TIME)
    items.forEachIndexed { index, item ->
        val day = time(item).toLocalDate()
        val before = if (index == 0) today else time(items[index - 1]).toLocalDate()
        if (day != before) Heading(dayLabel(day, today).uppercase())
        row(item)
    }
}

@Composable
fun Heading(text: String) =
    LightText(text, LightTextVariant.Fine, Modifier.padding(bottom = 0.5f.gridUnitsAsDp()))

/** Two lines of text, the usual row of the tool. */
@Composable
fun Row2(
    main: String,
    detail: String?,
    strikethrough: Boolean = false,
    lighten: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.lightClickable(onClick = onClick) else it }
            .padding(bottom = 1f.gridUnitsAsDp()),
    ) {
        LightText(text = main, variant = LightTextVariant.Copy, strikethrough = strikethrough, lighten = lighten)
        if (!detail.isNullOrEmpty()) LightText(text = detail, variant = LightTextVariant.Detail, lighten = lighten)
    }
}
