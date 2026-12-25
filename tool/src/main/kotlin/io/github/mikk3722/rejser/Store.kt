package io.github.mikk3722.rejser

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Everything the tool remembers. It stays on the phone. */
class Store(private val data: DataStore<Preferences>) {
    val shortcuts: Flow<Shortcuts> = data.data.map(::read)
    val recentPlaces: Flow<List<Place>> = data.data.map { decode(it[PLACES], PLACE_LIST) }

    val language: Flow<Language> = data.data.map { saved ->
        Language.entries.firstOrNull { it.code == saved[LANGUAGE] } ?: Language.DANISH
    }

    suspend fun setLanguage(language: Language) {
        data.edit { it[LANGUAGE] = language.code }
    }

    suspend fun save(shortcut: Shortcut) = change { it.save(shortcut) }

    suspend fun moveToTop(shortcut: Shortcut) = change { it.moveToTop(shortcut) }

    suspend fun forget(shortcut: Shortcut) = change { it.forget(shortcut) }

    suspend fun used(shortcut: Shortcut) = change { it.used(shortcut) }

    suspend fun addRecentPlace(place: Place) {
        data.edit {
            val others = decode(it[PLACES], PLACE_LIST).filterNot { old -> old.id == place.id }
            it[PLACES] = Json.encodeToString(PLACE_LIST, (listOf(place) + others).take(MAX_PLACES))
        }
    }

    private suspend fun change(block: (Shortcuts) -> Shortcuts) {
        data.edit {
            val next = block(read(it))
            it[SAVED] = Json.encodeToString(SHORTCUT_LIST, next.saved)
            it[RECENT] = Json.encodeToString(SHORTCUT_LIST, next.recent)
        }
    }

    private fun read(from: Preferences) =
        Shortcuts(saved = decode(from[SAVED], SHORTCUT_LIST), recent = decode(from[RECENT], SHORTCUT_LIST))

    private fun <T> decode(text: String?, serializer: KSerializer<List<T>>): List<T> =
        text?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()

    private companion object {
        const val MAX_PLACES = 10
        val SAVED = stringPreferencesKey("saved")
        val RECENT = stringPreferencesKey("recent")
        val LANGUAGE = stringPreferencesKey("language")
        val PLACES = stringPreferencesKey("recent_places")
        val SHORTCUT_LIST = ListSerializer(Shortcut.serializer())
        val PLACE_LIST = ListSerializer(Place.serializer())
    }
}
