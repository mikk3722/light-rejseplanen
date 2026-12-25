package io.github.mikk3722.rejser

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(private val store: Store) : LightViewModel<Unit>() {
    /** null until they have been read from the phone */
    val shortcuts: StateFlow<Shortcuts?> = store.shortcuts
        .onStart { language = store.language.first() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun addFavourite(shortcut: Shortcut) {
        viewModelScope.launch { store.save(shortcut) }
    }
}

/** Opens on the favourites and what was used lately, so the next departure is one tap away. */
@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, HomeViewModel>(sealedActivity) {

    override val viewModelClass: Class<HomeViewModel> get() = HomeViewModel::class.java

    override fun createViewModel() = HomeViewModel(Store(lightContext.dataStore))

    private fun open(shortcut: Shortcut) {
        val to = shortcut.to
        if (to == null) {
            navigateTo({ DeparturesScreen(it, shortcut.from) })
        } else {
            navigateTo({ TripsScreen(it, TripQuery(shortcut.from, to)) })
        }
    }

    @Composable
    override fun Content() {
        // Until they have been read, the language isn't known either.
        val shown = viewModel.shortcuts.collectAsState().value

        ToolPage(
            title = "Rejseplan",
            onBack = null,
            rightButton = LightBarButton.LightIcon(
                LightIcons.ELLIPSES,
                onClick = { navigateTo(::SettingsScreen) },
                contentDescription = texts.settings,
            ),
            bottomItems = if (shown == null) emptyList() else listOf(
                LightBarButton.Text(texts.newTrip) { navigateTo(::NewTripScreen) },
                LightBarButton.Text(texts.departuresButton) {
                    navigateTo({ PlaceScreen(it, texts.departuresFrom, stopsOnly = true) }) { stop ->
                        open(Shortcut(stop))
                    }
                },
            ),
        ) {
            if (shown == null) return@ToolPage
            if (shown.saved.isEmpty() && shown.recent.isEmpty()) {
                Message(texts.nothingYet)
            } else {
                ScrollList {
                    if (shown.saved.isNotEmpty()) {
                        Heading(texts.favourites)
                        shown.saved.forEach { favourite ->
                            ShortcutRow(favourite, isFavourite = true) {
                                navigateTo({ FavouriteScreen(it, favourite) })
                            }
                        }
                    }
                    if (shown.recent.isNotEmpty()) {
                        Heading(texts.recent)
                        shown.recent.forEach { recent ->
                            ShortcutRow(recent, isFavourite = false) { viewModel.addFavourite(recent) }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ShortcutRow(shortcut: Shortcut, isFavourite: Boolean, onStar: () -> Unit) {
        Row {
            Row2(shortcut.title, shortcut.detail, modifier = Modifier.weight(1f)) { open(shortcut) }
            LightIcon(
                icon = if (isFavourite) LightIcons.STAR else LightIcons.STAR_OUTLINE,
                contentDescription = if (isFavourite) texts.editFavourite else texts.addFavourite,
                modifier = Modifier
                    .lightClickable(onClick = onStar)
                    .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
            )
        }
    }
}
