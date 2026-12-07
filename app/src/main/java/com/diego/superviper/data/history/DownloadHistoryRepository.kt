package com.diego.superviper.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.widget.SuperViperWidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "super_viper_history"
)

/**
 * Repositorio de historial local de descargas persistido en DataStore Preferences como JSON.
 */
class DownloadHistoryRepository(
    private val appContext: Context
) {

    val historyFlow: Flow<List<DownloadItem>> = appContext.historyDataStore.data.map { prefs ->
        decodeItems(prefs[HISTORY_KEY])
    }

    /**
     * Agrega una nueva descarga al inicio del historial (máximo 200 registros).
     */
    suspend fun addItem(item: DownloadItem) {
        appContext.historyDataStore.edit { prefs ->
            val current = decodeItems(prefs[HISTORY_KEY]).toMutableList()
            current.removeAll { it.id == item.id }
            current.add(0, item)
            val trimmed = current.take(MAX_HISTORY_ITEMS)
            prefs[HISTORY_KEY] = encodeItems(trimmed)
        }
        SuperViperWidgetUpdater.requestUpdate(appContext)
    }

    /**
     * Elimina una entrada puntual del historial por su identificador.
     */
    suspend fun removeItem(id: String) {
        removeItems(setOf(id))
    }

    /**
     * Elimina múltiples entradas del historial en una sola transacción atómica de DataStore.
     */
    suspend fun removeItems(ids: Set<String>) {
        if (ids.isEmpty()) return
        appContext.historyDataStore.edit { prefs ->
            val updated = decodeItems(prefs[HISTORY_KEY]).filterNot { it.id in ids }
            prefs[HISTORY_KEY] = encodeItems(updated)
        }
        SuperViperWidgetUpdater.requestUpdate(appContext)
    }

    /**
     * Borra por completo el historial local.
     */
    suspend fun clearAll() {
        appContext.historyDataStore.edit { prefs ->
            prefs.remove(HISTORY_KEY)
        }
        SuperViperWidgetUpdater.requestUpdate(appContext)
    }

    private fun decodeItems(rawJson: String?): List<DownloadItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val modeName = obj.optString("mode", DownloadMode.VIDEO.name)
                    val mode = runCatching { DownloadMode.valueOf(modeName) }
                        .getOrDefault(DownloadMode.VIDEO)
                    val id = obj.optString("id")
                    val fileUri = obj.optString("fileUri")
                    if (id.isNotBlank() && fileUri.isNotBlank()) {
                        add(
                            DownloadItem(
                                id = id,
                                title = obj.optString("title", "Sin título"),
                                sourceUrl = obj.optString("sourceUrl", ""),
                                thumbnailUrl = obj.optString("thumbnailUrl")
                                    .takeIf { it.isNotBlank() && it != "null" },
                                mode = mode,
                                fileName = obj.optString("fileName", "archivo.${mode.extension}"),
                                fileUri = fileUri,
                                fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                                downloadedAtMillis = obj.optLong("downloadedAtMillis", 0L)
                            )
                        )
                    }
                }
            }.sortedByDescending { it.downloadedAtMillis }
        }.getOrDefault(emptyList())
    }

    private fun encodeItems(items: List<DownloadItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("sourceUrl", item.sourceUrl)
                put("thumbnailUrl", item.thumbnailUrl ?: JSONObject.NULL)
                put("mode", item.mode.name)
                put("fileName", item.fileName)
                put("fileUri", item.fileUri)
                put("fileSizeBytes", item.fileSizeBytes)
                put("downloadedAtMillis", item.downloadedAtMillis)
            }
            array.put(obj)
        }
        return array.toString()
    }

    companion object {
        private val HISTORY_KEY = stringPreferencesKey("download_history_json")
        private const val MAX_HISTORY_ITEMS = 200
    }
}
