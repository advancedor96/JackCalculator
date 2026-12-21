package com.jack.jackcalc.calculator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 【新手說明】整個計算機畫面需要的所有狀態，像 Redux 裡的 state 物件。
 *
 * - data class 是 Kotlin 的「資料物件」：自動有相等比較、toString、copy()。
 * - 所有欄位都是 val（不可變）。要改狀態時用 copy() 產生一個新物件，
 *   像 JS 的 { ...state, expression: "1+1" }。畫面就是靠「物件換了」來知道要重畫。
 */
data class CalcState(
    /** 目前輸入的算式，例如 "12+3×4"（不含千分位逗號，逗號是顯示時才加的）。 */
    val expression: String = "",
    /** 灰色小字的預覽結果；算不出來或只有一個數字時是空字串。 */
    val preview: String = "",
    /** 最新的在最前面。 */
    val history: List<HistoryItem> = emptyList(),
    /** 按 = 但算式有誤（例如除以 0）時為 true，畫面會顯示紅色「錯誤」。 */
    val error: Boolean = false,
    /** 剛按完 =；下一個數字會從頭開始輸入。 */
    val justEvaluated: Boolean = false,
    /** 目前這題對應的歷史紀錄 id；輸入時會即時更新該筆。null 表示下次有預覽時新增一筆。 */
    val liveEntryId: String? = null,
)

/**
 * 【新手說明】計算機的「大腦」，像一個 store（Redux / Zustand / Pinia）。
 *
 * - 畫面上每個按鍵都對應這裡的一個函式（onDigit、onOperator、onEquals…），像 dispatch 一個 action。
 * - 每個函式算出新的 CalcState，寫進 _state；畫面訂閱了 state，就會自動更新。
 * - 這裡完全不碰畫面（沒有 Compose 的東西），所以可以在電腦上直接寫單元測試
 *   （見 app/src/test/.../CalculatorViewModelTest.kt）。
 * - 繼承 ViewModel 的好處：手機旋轉螢幕時畫面會被重建，但 ViewModel 會保留，算式不會消失。
 *
 * 建構參數：
 * - repository：歷史紀錄要存去哪。正式 app 存到手機（DataStore），測試時存在記憶體。
 *   這種「從外面傳進來」的寫法叫依賴注入（dependency injection），方便測試替換。
 * - newId：產生歷史紀錄 id 的函式，測試時可以換成固定的 id。
 *
 * 歷史紀錄不需要按 =：算式一有預覽結果就新增一筆，之後繼續輸入會即時更新同一筆。
 * 按 C、按 =、或從歷史還原之後，這一題就結束，下一題會新增新的一筆。
 */
class CalculatorViewModel(
    private val repository: HistoryRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    // 常見寫法：內部用可修改的 _state（MutableStateFlow），對外只公開唯讀的 state。
    // 這樣畫面只能讀、不能直接改狀態，所有修改都必須透過下面的 onXxx 函式。
    // StateFlow 可以想成「一個隨時有目前值、而且可以被訂閱的變數」（類似 RxJS 的 BehaviorSubject）。
    private val _state = MutableStateFlow(CalcState())
    val state: StateFlow<CalcState> = _state.asStateFlow()

    /** 載入完成前不寫入，避免用不完整的清單覆蓋掉已保存的紀錄。 */
    private var historyLoaded = false

    // init 區塊在建立 ViewModel 時執行一次，像 constructor 的內容。
    init {
        // viewModelScope.launch { } 開一個非同步工作（coroutine），像呼叫一個 async 函式但不 await。
        // ViewModel 被銷毀時，這些工作會自動取消，不用自己清理。
        viewModelScope.launch {
            // repository.load() 是 suspend 函式（像 async），這裡會「等」它讀完，但不會卡住畫面。
            val loaded = repository.load()
            val current = _state.value
            val ids = current.history.map { it.id }.toSet()
            _state.value = current.copy(history = current.history + loaded.filter { it.id !in ids })
            historyLoaded = true
            persist()
        }
    }

    // ---- 以下是每個按鍵對應的函式（畫面上按鍵的 action 會呼叫它們）----
    // 大部分都透過 edit { s -> 新算式 } 實作：lambda 收到目前狀態 s，回傳「按下之後的新算式字串」，
    // 其他事情（更新預覽、同步歷史紀錄、存檔）由 edit() 統一處理。

    /** 數字鍵 0–9。 */
    fun onDigit(d: Char) = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        if (currentNumber(expr) == "0") expr.dropLast(1) + d else expr + implicitTimes(expr) + d
    }

    /** 「00」鍵。 */
    fun onDoubleZero() = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        when (currentNumber(expr)) {
            "" -> expr + implicitTimes(expr) + "0"
            "0" -> expr
            else -> expr + "00"
        }
    }

    /** 小數點：每個數字最多一個；直接按「.」會自動補成「0.」。 */
    fun onDot() = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        val number = currentNumber(expr)
        when {
            '.' in number -> expr
            number.isEmpty() -> expr + implicitTimes(expr) + "0."
            else -> "$expr."
        }
    }

    /** 運算子 + − × ÷：結尾已經是運算子時會替換掉，算式開頭只允許負號。 */
    fun onOperator(op: Char) = edit { s ->
        val expr = s.expression
        val last = expr.lastOrNull()
        when {
            last == null || last == '(' -> if (op == '−') expr + op else expr
            isOperator(last) -> {
                val trimmed = expr.dropLast(1)
                // 只剩開頭的負號（或 "(−"）時，不能換成其他運算子
                if (trimmed.isEmpty() || trimmed.last() == '(') {
                    if (op == '−') expr else trimmed
                } else {
                    trimmed + op
                }
            }
            last == '.' -> expr + "0" + op
            else -> expr + op
        }
    }

    /** 智慧括號「( )」：根據目前算式自動判斷要插入左括號還是右括號。 */
    fun onParenthesis() = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        val last = expr.lastOrNull()
        if (openCount(expr) == 0 || last == null || isOperator(last) || last == '(') "$expr(" else "$expr)"
    }

    /** 百分比：只能接在數字或右括號後面，計算時代表除以 100。 */
    fun onPercent() = edit { s ->
        val last = s.expression.lastOrNull()
        if (last != null && (last.isDigit() || last == ')')) s.expression + "%" else s.expression
    }

    /** ⌫：刪掉最後一個字元。 */
    fun onBackspace() = edit { s -> s.expression.dropLast(1) }

    /** C：清空算式，歷史紀錄保留。 */
    fun onClear() {
        _state.value = _state.value.copy(
            expression = "", preview = "", error = false, justEvaluated = false, liveEntryId = null,
        )
    }

    /** =：算出結果並讓結果成為新的算式；算式有誤時顯示錯誤。 */
    fun onEquals() {
        val s = _state.value
        if (s.expression.isEmpty() || isPlainNumber(s.expression)) return
        val result = tryEvaluate(s.expression)
        _state.value = if (result == null) {
            s.copy(error = true, preview = "")
        } else {
            // 這題的紀錄在輸入過程中已經存好，這裡只結束這一題
            s.copy(expression = result, preview = "", error = false, justEvaluated = true, liveEntryId = null)
        }
    }

    /** 把該筆的算式與結果還原到主畫面，可以接著編輯；編輯後會成為新的一筆。 */
    fun onHistorySelected(item: HistoryItem) {
        _state.value = _state.value.copy(
            expression = item.expression,
            preview = item.result,
            error = false,
            justEvaluated = false,
            liveEntryId = null,
        )
    }

    /** 歷史視窗中，每筆左側的垃圾桶：刪除單筆。 */
    fun onDeleteHistoryItem(item: HistoryItem) {
        val s = _state.value
        _state.value = s.copy(
            history = s.history.filterNot { it.id == item.id },
            liveEntryId = s.liveEntryId.takeUnless { it == item.id },
        )
        persist()
    }

    /** 歷史視窗標題列的垃圾桶：清除全部。 */
    fun onClearHistory() {
        _state.value = _state.value.copy(history = emptyList(), liveEntryId = null)
        persist()
    }

    /** 套用一次編輯，重新計算預覽，並同步更新這一題的歷史紀錄。 */
    private inline fun edit(transform: (CalcState) -> String) {
        val s = _state.value
        val expr = transform(s)
        if (expr == s.expression) return
        val preview = previewFor(expr)
        val next = syncLiveEntry(
            s.copy(expression = expr, preview = preview, error = false, justEvaluated = false),
        )
        _state.value = next
        if (next.history !== s.history) persist()
    }

    private fun syncLiveEntry(s: CalcState): CalcState {
        if (s.preview.isEmpty()) {
            // 算式變得無法計算（例如刪到只剩一個數字）：移除這題尚在進行中的紀錄
            val id = s.liveEntryId ?: return s
            return s.copy(history = s.history.filterNot { it.id == id }, liveEntryId = null)
        }
        val entryExpr = completedExpression(s.expression)
        val id = s.liveEntryId
        val existing = id?.let { liveId -> s.history.indexOfFirst { it.id == liveId } } ?: -1
        return if (existing >= 0) {
            val updated = s.history.toMutableList().apply {
                this[existing] = this[existing].copy(expression = entryExpr, result = s.preview)
            }
            s.copy(history = updated)
        } else {
            val item = HistoryItem(newId(), entryExpr, s.preview)
            s.copy(history = (listOf(item) + s.history).take(MAX_HISTORY), liveEntryId = item.id)
        }
    }

    /** 把目前的歷史清單存到手機（非同步，不會卡住畫面）。 */
    private fun persist() {
        if (!historyLoaded) return
        val items = _state.value.history
        viewModelScope.launch { repository.save(items) }
    }

    /** 預覽時忽略結尾還沒輸入完的運算子，例如 "12+3+" 仍顯示 15。 */
    private fun previewFor(expr: String): String {
        val trimmed = expr.trimEnd { isOperator(it) }
        return if (trimmed.isEmpty() || isPlainNumber(trimmed)) "" else tryEvaluate(trimmed) ?: ""
    }

    /** 自動補上缺少的右括號後計算；失敗回傳 null。 */
    private fun tryEvaluate(expr: String): String? = try {
        CalculatorEngine.format(CalculatorEngine.evaluate(closeParens(expr)))
    } catch (e: CalcException) {
        null
    } catch (e: ArithmeticException) {
        null
    }

    // companion object 像 JS class 的 static 區塊：這些是不需要 this 的小工具函式。
    private companion object {
        const val MAX_HISTORY = 200

        fun isOperator(c: Char) = c in "+−×÷"

        fun isPlainNumber(expr: String) = expr.removePrefix("−").all { it.isDigit() || it == '.' }

        fun openCount(expr: String) = expr.count { it == '(' } - expr.count { it == ')' }

        fun closeParens(expr: String) = expr + ")".repeat(openCount(expr).coerceAtLeast(0))

        /** 存進歷史的算式：去掉結尾運算子並補齊右括號，與預覽結果一致。 */
        fun completedExpression(expr: String) = closeParens(expr.trimEnd { isOperator(it) })

        /** 算式結尾正在輸入的數字。 */
        fun currentNumber(expr: String) = expr.takeLastWhile { it.isDigit() || it == '.' }

        /** 在 ) 或 % 之後直接輸入數字時，自動補上 ×。 */
        fun implicitTimes(expr: String) = if (expr.lastOrNull() == ')' || expr.lastOrNull() == '%') "×" else ""
    }
}
