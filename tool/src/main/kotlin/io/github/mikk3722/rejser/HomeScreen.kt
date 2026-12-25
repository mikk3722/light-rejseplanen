package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(store: Store) : LightViewModel<Unit>() {
    /** null until they have been read from the phone */
    val shortcuts: StateFlow<Shortcuts?> =
        store.shortcuts.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/** Opens on what the user has saved or used lately, so the next departure is one tap away. */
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
        val shortcuts by viewModel.shortcuts.collectAsState()

        ToolPage(
            title = "Rejser",
            onBack = null,
            rightButton = LightBarButton.LightIcon(
                LightIcons.ELLIPSES,
                onClick = { navigateTo(::AboutScreen) },
                contentDescription = "Om toolet",
            ),
            bottomItems = listOf(
                LightBarButton.Text("NY REJSE") { navigateTo(::NewTripScreen) },
                LightBarButton.Text("AFGANGE") {
                    navigateTo({ PlaceScreen(it, "Afgange fra", stopsOnly = true) }) { stop ->
                        open(Shortcut(stop))
                    }
                },
            ),
        ) {
            val shown = shortcuts ?: return@ToolPage
            if (shown.saved.isEmpty() && shown.recent.isEmpty()) {
                Message("Dine rejser og stoppesteder kommer til at ligge her.")
            } else {
                ScrollList {
                    shown.saved.forEach { Row2(it.title, it.detail) { open(it) } }
                    if (shown.recent.isNotEmpty()) {
                        LightText("SENESTE", LightTextVariant.Fine)
                        shown.recent.forEach { Row2(it.title, it.detail) { open(it) } }
                    }
                }
            }
        }
    }
}
