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
    private var loading: Job? = null
    private var loadedAt: Long? = null

    /** [cursor] is where to continue from, or null for the newest. */
    protected abstract suspend fun fetch(cursor: String?): T

    protected open suspend fun onLoaded() = Unit

    // Also called when the phone wakes with the tool open, where old times would mislead.
    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        val age = loadedAt?.let { System.currentTimeMillis() - it }
        if (loading?.isActive != true && (age == null || age > STALE_MS)) load()
    }

    fun load(cursor: String? = null) {
        loading?.cancel()
        content.value = Load.Busy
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
        }
    }
}

/** What the trip list and the departure list share: being remembered and saved on the front page. */
abstract class ShortcutViewModel<T>(private val store: Store, first: Shortcut) : LoadingViewModel<T>() {
    protected val shortcut = MutableStateFlow(first)

    /** The saved shortcut for what is shown, or null when it isn't saved. */
    val saved: StateFlow<Shortcut?> = combine(store.shortcuts, shortcut) { all, shown -> all.find(shown) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    override suspend fun onLoaded() = store.used(shortcut.value)

    fun save(label: String) {
        val default = shortcut.value.title
        val named = shortcut.value.copy(label = label.trim().takeIf { it.isNotEmpty() && it != default })
        viewModelScope.launch { store.save(named) }
    }

    fun forget() {
        viewModelScope.launch { store.forget(shortcut.value) }
    }
}
