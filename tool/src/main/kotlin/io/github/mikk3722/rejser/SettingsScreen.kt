package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val store: Store) : LightViewModel<Unit>() {
    val key: StateFlow<String> = store.key.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    fun setKey(value: String) {
        viewModelScope.launch { store.setKey(value) }
    }
}

class SettingsScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, SettingsViewModel>(sealedActivity) {

    override val viewModelClass: Class<SettingsViewModel> get() = SettingsViewModel::class.java

    override fun createViewModel() = SettingsViewModel(Store(lightContext.dataStore))

    private fun editKey() = editText(
        title = "Nøgle (accessId)",
        text = viewModel.key.value,
        singleLine = true,
        autoCapitalize = false,
        submitLabel = "GEM",
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.setKey(result.text) }

    @Composable
    override fun Content() {
        val key by viewModel.key.collectAsState()

        ToolPage(title = "Indstillinger", onBack = { goBack() }) {
            ScrollList {
                Row2(
                    main = "Nøgle til Rejseplan",
                    detail = if (key.isEmpty()) "Ikke indtastet" else "Slutter på ${key.takeLast(4)}",
                    onClick = ::editKey,
                )
                Row2("Få en nøgle", "Søg om API 2.0 på labs.rejseplan.dk. Den er gratis til privat brug.")
                Row2(
                    "Privatliv",
                    "Søgninger og nøglen sendes kun til Rejseplan. Resten bliver på telefonen.",
                )
                Row2("Data", "Rejseplan, CC BY 4.0. Toolet er uofficielt.")
            }
        }
    }
}
