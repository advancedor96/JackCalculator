package com.jack.jackcalc.calculator

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** 一筆歷史紀錄。id 用來辨識是哪一筆（刪除、更新時用），像 React list 的 key。 */
data class HistoryItem(val id: String, val expression: String, val result: String)

/**
 * 【新手說明】「歷史紀錄要存去哪」的介面（像 TS 的 interface）。
 * ViewModel 只認得這個介面，不在乎實際存到哪裡：
 * - 正式 app 用 DataStoreHistoryRepository：存到手機，關掉 app 再打開還在。
 * - 測試和預覽用 InMemoryHistoryRepository：只存在記憶體。
 *
 * suspend 表示這是非同步函式，像 async function；呼叫的人要在 coroutine 裡「等」它完成。
 */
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

/*
 * 【新手說明】DataStore 是 Android 官方推薦的小型資料儲存方式，可以想成「非同步版的 localStorage」。
 * 這一行宣告了一個名為 "history" 的儲存空間；`by preferencesDataStore` 確保整個 app 只會有一個實例。
 * `Context.historyDataStore` 這種寫法叫擴充屬性（extension）：替既有的 Context 類別「加上」一個屬性。
 */
private val Context.historyDataStore by preferencesDataStore(name = "history")

/**
 * 以 DataStore Preferences 保存歷史。整份清單編成一個字串：
 * 每筆一行，欄位以 tab 分隔（算式和結果都不會含 tab 或換行）。
 */
class DataStoreHistoryRepository(context: Context) : HistoryRepository {
    private val dataStore = context.applicationContext.historyDataStore
    private val key = stringPreferencesKey("items")

    // dataStore.data 是一個會持續更新的資料流；.first() 只拿目前的值，像 await 一個 Promise。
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
