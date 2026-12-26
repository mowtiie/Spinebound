package com.mowtiie.spinebound.data.importer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import kotlinx.coroutines.flow.first

// The picked files still to be added, kept so that they are not lost if Android closes the app.
class PendingImports @Inject constructor(private val dataStore: DataStore<Preferences>) {
    // In the order they were picked.
    suspend fun read(): List<String> = dataStore.data.first()[FILES].toFiles()

    suspend fun add(uris: List<String>) {
        if (uris.isEmpty()) return
        dataStore.edit { it[FILES] = (it[FILES].toFiles() + uris).distinct().joinToString(SEPARATOR) }
    }

    // Counted at each resume and cleared by any progress, so that a file that takes the app down with it can be
    // given up on.
    suspend fun countAttempt(): Int {
        var attempts = 0
        dataStore.edit {
            attempts = (it[ATTEMPTS] ?: 0) + 1
            it[ATTEMPTS] = attempts
        }
        return attempts
    }

    suspend fun remove(uris: Collection<String>) {
        val gone = uris.toSet()
        if (gone.isEmpty()) return
        dataStore.edit {
            it[FILES] = (it[FILES].toFiles() - gone).joinToString(SEPARATOR)
            it.remove(ATTEMPTS)
        }
    }

    suspend fun clear() {
        dataStore.edit {
            it.remove(FILES)
            it.remove(ATTEMPTS)
        }
    }

    private fun String?.toFiles() = this?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    private companion object {
        const val SEPARATOR = "\n"
        val FILES = stringPreferencesKey("pending_imports")
        val ATTEMPTS = intPreferencesKey("pending_imports_attempts")
    }
}
