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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FavouriteViewModel(private val store: Store, first: Shortcut) : LightViewModel<Unit>() {
    val favourite: StateFlow<Shortcut> = store.shortcuts
        .map { it.find(first) ?: first }
        .stateIn(viewModelScope, SharingStarted.Eagerly, first)

    fun rename(name: String) {
        viewModelScope.launch { store.save(favourite.value.named(name)) }
    }

    fun moveToTop(done: () -> Unit) = change(done) { store.moveToTop(favourite.value) }

    fun remove(done: () -> Unit) = change(done) { store.forget(favourite.value) }

    private fun change(done: () -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            done()
        }
    }
}

/** Rename, move or remove a favourite. */
class FavouriteScreen(sealedActivity: SealedLightActivity, private val first: Shortcut) :
    LightScreen<Unit, FavouriteViewModel>(sealedActivity) {

    override val viewModelClass: Class<FavouriteViewModel> get() = FavouriteViewModel::class.java

    override fun createViewModel() = FavouriteViewModel(Store(lightContext.dataStore), first)

    private fun rename() = editText(
        title = texts.name,
        text = viewModel.favourite.value.title,
        singleLine = true,
        submitLabel = texts.saveName,
    ) { result -> if (result is LightTextEditResult.Submitted) viewModel.rename(result.text) }

    @Composable
    override fun Content() {
        val favourite by viewModel.favourite.collectAsState()

        ToolPage(title = texts.favourite, onBack = { goBack() }) {
            ScrollList {
                Row2(favourite.title, texts.name, onClick = ::rename)
                Row2(texts.moveToTop, null) { viewModel.moveToTop { goBack() } }
                Row2(texts.removeFavourite, null) { viewModel.remove { goBack() } }
            }
        }
    }
}
