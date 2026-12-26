package com.mowtiie.spinebound.data.importer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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

    suspend fun remove(uris: Collection<String>) {
        val gone = uris.toSet()
        if (gone.isEmpty()) return
        dataStore.edit { it[FILES] = (it[FILES].toFiles() - gone).joinToString(SEPARATOR) }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(FILES) }
    }

    private fun String?.toFiles() = this?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    private companion object {
        const val SEPARATOR = "\n"
        val FILES = stringPreferencesKey("pending_imports")
    }
}
