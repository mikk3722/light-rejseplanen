package io.github.mikk3722.rejser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlinx.coroutines.launch

class SettingsViewModel(private val store: Store) : LightViewModel<Unit>() {
    fun choose(chosen: Language) {
        language = chosen
        viewModelScope.launch { store.setLanguage(chosen) }
    }
}

/** The language, and where the data comes from. */
class SettingsScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, SettingsViewModel>(sealedActivity) {

    override val viewModelClass: Class<SettingsViewModel> get() = SettingsViewModel::class.java

    override fun createViewModel() = SettingsViewModel(Store(lightContext.dataStore))

    @Composable
    override fun Content() {
        ToolPage(title = texts.settings, onBack = { goBack() }) {
            ScrollList {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2f.gridUnitsAsDp()),
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                ) {
                    Language.entries.forEach {
                        Choice(it.ownName, selected = it == language) { viewModel.choose(it) }
                    }
                }
                Row2(texts.dataTitle, texts.dataDetail)
                Row2(texts.timetablesTitle, texts.timetablesDetail)
                Row2(texts.mapTitle, texts.mapDetail)
                Row2(texts.privacyTitle, texts.privacyDetail)
            }
        }
    }
}
