package com.jack.jackcalc.calculator

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

data class HistoryItem(val id: String, val expression: String, val result: String)

interface HistoryRepository {
    suspend fun load(): List<HistoryItem>
    suspend fun save(items: List<HistoryItem>)
}

/** 測試與 Compose Preview 用。 */
class InMemoryHistoryRepository(initial: List<HistoryItem> = emptyList()) : HistoryRepository {
    var items: List<HistoryItem> = initial
        private set

    override suspend fun load() = items
    override suspend fun save(items: List<HistoryItem>) {
        this.items = items
    }
}

private val Context.historyDataStore by preferencesDataStore(name = "history")

/**
 * 以 DataStore Preferences 保存歷史。整份清單編成一個字串：
 * 每筆一行，欄位以 tab 分隔（算式和結果都不會含 tab 或換行）。
 */
class DataStoreHistoryRepository(context: Context) : HistoryRepository {
    private val dataStore = context.applicationContext.historyDataStore
    private val key = stringPreferencesKey("items")

    override suspend fun load(): List<HistoryItem> =
        decode(dataStore.data.first()[key].orEmpty())

    override suspend fun save(items: List<HistoryItem>) {
        dataStore.edit { it[key] = encode(items) }
    }

    companion object {
        fun encode(items: List<HistoryItem>) =
            items.joinToString("\n") { "${it.id}\t${it.expression}\t${it.result}" }

        fun decode(text: String) = text.lineSequence()
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size == 3) HistoryItem(parts[0], parts[1], parts[2]) else null
            }
            .toList()
    }
}
