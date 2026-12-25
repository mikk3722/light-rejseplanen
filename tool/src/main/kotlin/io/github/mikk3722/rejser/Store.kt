package io.github.mikk3722.rejser

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Everything the tool remembers. It stays on the phone. */
class Store(private val data: DataStore<Preferences>) {
    val key: Flow<String> = data.data.map { it[KEY].orEmpty() }
    val saved: Flow<List<SavedTrip>> = data.data.map { decode(it[SAVED], SAVED_LIST) }
    val recent: Flow<List<Place>> = data.data.map { decode(it[RECENT], PLACE_LIST) }

    suspend fun setKey(value: String) {
        data.edit { it[KEY] = value.trim() }
    }

    suspend fun requireKey(): String = key.first().ifEmpty {
        throw RejseplanException("Indtast først din nøgle til Rejseplan under indstillinger.")
    }

    suspend fun toggleSaved(trip: SavedTrip) {
        data.edit {
            val current = decode(it[SAVED], SAVED_LIST)
            val next = if (trip in current) current - trip else current + trip
            it[SAVED] = Json.encodeToString(SAVED_LIST, next)
        }
    }

    suspend fun addRecent(place: Place) {
        data.edit {
            val others = decode(it[RECENT], PLACE_LIST).filterNot { old -> old.name == place.name }
            it[RECENT] = Json.encodeToString(PLACE_LIST, (listOf(place) + others).take(MAX_RECENT))
        }
    }

    private fun <T> decode(text: String?, serializer: kotlinx.serialization.KSerializer<List<T>>): List<T> =
        text?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()

    private companion object {
        const val MAX_RECENT = 10
        val KEY = stringPreferencesKey("access_id")
        val SAVED = stringPreferencesKey("saved_trips")
        val RECENT = stringPreferencesKey("recent_places")
        val SAVED_LIST = ListSerializer(SavedTrip.serializer())
        val PLACE_LIST = ListSerializer(Place.serializer())
    }
}
