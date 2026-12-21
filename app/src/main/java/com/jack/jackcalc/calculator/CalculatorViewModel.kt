package com.jack.jackcalc.calculator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class CalcState(
    val expression: String = "",
    val preview: String = "",
    /** 最新的在最前面。 */
    val history: List<HistoryItem> = emptyList(),
    val error: Boolean = false,
    /** 剛按完 =；下一個數字會從頭開始輸入。 */
    val justEvaluated: Boolean = false,
    /** 目前這題對應的歷史紀錄 id；輸入時會即時更新該筆。null 表示下次有預覽時新增一筆。 */
    val liveEntryId: String? = null,
)

/**
 * 歷史紀錄不需要按 =：算式一有預覽結果就新增一筆，之後繼續輸入會即時更新同一筆。
 * 按 C、按 =、或從歷史還原之後，這一題就結束，下一題會新增新的一筆。
 */
class CalculatorViewModel(
    private val repository: HistoryRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    private val _state = MutableStateFlow(CalcState())
    val state: StateFlow<CalcState> = _state.asStateFlow()

    /** 載入完成前不寫入，避免用不完整的清單覆蓋掉已保存的紀錄。 */
    private var historyLoaded = false

    init {
        viewModelScope.launch {
            val loaded = repository.load()
            val current = _state.value
            val ids = current.history.map { it.id }.toSet()
            _state.value = current.copy(history = current.history + loaded.filter { it.id !in ids })
            historyLoaded = true
            persist()
        }
    }

    fun onDigit(d: Char) = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        if (currentNumber(expr) == "0") expr.dropLast(1) + d else expr + implicitTimes(expr) + d
    }

    fun onDoubleZero() = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        when (currentNumber(expr)) {
            "" -> expr + implicitTimes(expr) + "0"
            "0" -> expr
            else -> expr + "00"
        }
    }

    fun onDot() = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        val number = currentNumber(expr)
        when {
            '.' in number -> expr
            number.isEmpty() -> expr + implicitTimes(expr) + "0."
            else -> "$expr."
        }
    }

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

    fun onParenthesis() = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        val last = expr.lastOrNull()
        if (openCount(expr) == 0 || last == null || isOperator(last) || last == '(') "$expr(" else "$expr)"
    }

    fun onPercent() = edit { s ->
        val last = s.expression.lastOrNull()
        if (last != null && (last.isDigit() || last == ')')) s.expression + "%" else s.expression
    }

    fun onBackspace() = edit { s -> s.expression.dropLast(1) }

    fun onClear() {
        _state.value = _state.value.copy(
            expression = "", preview = "", error = false, justEvaluated = false, liveEntryId = null,
        )
    }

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

    fun onDeleteHistoryItem(item: HistoryItem) {
        val s = _state.value
        _state.value = s.copy(
            history = s.history.filterNot { it.id == item.id },
            liveEntryId = s.liveEntryId.takeUnless { it == item.id },
        )
        persist()
    }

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
