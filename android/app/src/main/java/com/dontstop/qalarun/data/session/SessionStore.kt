package com.dontstop.qalarun.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dontstop.qalarun.di.ApiJson
import com.dontstop.qalarun.model.Player
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class StoredSession(
    val token: String,
    val player: Player,
    val needsSetup: Boolean = false,
)

interface SessionStore {
    suspend fun read(): StoredSession?
    suspend fun write(session: StoredSession)
    suspend fun clear()
}

@Singleton
class DataStoreSessionStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SessionStore {

    override suspend fun read(): StoredSession? {
        val raw = dataStore.data.first()[SESSION_KEY] ?: return null
        return runCatching { ApiJson.decodeFromString<StoredSession>(raw) }.getOrNull()
    }

    override suspend fun write(session: StoredSession) {
        val raw = ApiJson.encodeToString(session)
        dataStore.edit { it[SESSION_KEY] = raw }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(SESSION_KEY) }
    }

    private companion object {
        val SESSION_KEY = stringPreferencesKey("stored_session")
    }
}
