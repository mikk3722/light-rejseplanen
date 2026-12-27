package io.github.mikk3722.rejser

import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SimpleLightScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STALE_MS = 60_000L

/** Loads something from the network, and again when it has gone old. */
abstract class LoadingViewModel<T> : LightViewModel<Unit>() {
    val content = MutableStateFlow<Load<T>>(Load.Busy)

    /** True while [content] is shown but a newer answer is on its way. */
    val refreshing = MutableStateFlow(false)
    private var loading: Job? = null
    private var loadedAt: Long? = null
    private var cursor: String? = null

    /** [cursor] is where to continue from, or null for the first page. */
    protected abstract suspend fun fetch(cursor: String?): T

    protected open suspend fun onLoaded() = Unit

    // Also called when the phone wakes with the tool open, where old times would mislead.
    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        val age = loadedAt?.let { System.currentTimeMillis() - it }
        if (loading?.isActive != true && (age == null || age > STALE_MS)) refresh()
    }

    /** Shows something else, so what was there goes away at once. */
    fun load(cursor: String? = null) {
        this.cursor = cursor
        content.value = Load.Busy
        refresh()
    }

    /** Gets the same page again. What is shown stays until the answer is there, so the screen doesn't blink. */
    fun refresh() {
        loading?.cancel()
        if (content.value is Load.Failed) content.value = Load.Busy
        refreshing.value = content.value is Load.Done
        loading = viewModelScope.launch {
            content.value = try {
                val result = fetch(cursor)
                loadedAt = System.currentTimeMillis()
                onLoaded()
                Load.Done(result)
            } catch (e: TravelException) {
                loadedAt = null
                Load.Failed(e.message.orEmpty())
            }
            refreshing.value = false
        }
    }
}

/** What the trip list and the departure list share: being remembered and made a favourite. */
abstract class ShortcutViewModel<T>(private val store: Store, first: Shortcut) : LoadingViewModel<T>() {
    protected val shortcut = MutableStateFlow(first)

    /** The favourite for what is shown, or null when it isn't one. */
    val favourite: StateFlow<Shortcut?> = combine(store.shortcuts, shortcut) { all, shown -> all.find(shown) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    override suspend fun onLoaded() = store.used(shortcut.value)

    fun addFavourite() {
        viewModelScope.launch { store.save(shortcut.value) }
    }
}
