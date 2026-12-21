package com.jack.jackcalc.calculator

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class HistoryItem(val expression: String, val result: String)

data class CalcState(
    val expression: String = "",
    val preview: String = "",
    val history: List<HistoryItem> = emptyList(),
    val error: Boolean = false,
    /** 剛按完 = 或載入歷史；下一個數字會從頭開始輸入。 */
    val justEvaluated: Boolean = false,
)

class CalculatorViewModel : ViewModel() {

    private val _state = MutableStateFlow(CalcState())
    val state: StateFlow<CalcState> = _state.asStateFlow()

    fun onDigit(d: Char) = edit { s ->
        val expr = if (s.justEvaluated) "" else s.expression
        val number = currentNumber(expr)
        when {
            number == "0" -> expr.dropLast(1) + d
            else -> expr + implicitTimes(expr) + d
        }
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
        if (openCount(expr) == 0 || last == null || isOperator(last) || last == '(') {
            "$expr("
        } else {
            "$expr)"
        }
    }

    fun onPercent() = edit { s ->
        val last = s.expression.lastOrNull()
        if (last != null && (last.isDigit() || last == ')')) s.expression + "%" else s.expression
    }

    fun onBackspace() = edit { s -> s.expression.dropLast(1) }

    fun onClear() = _state.update { it.copy(expression = "", preview = "", error = false, justEvaluated = false) }

    fun onEquals() = _state.update { s ->
        if (s.expression.isEmpty() || isPlainNumber(s.expression)) return@update s
        val result = tryEvaluate(s.expression)
            ?: return@update s.copy(error = true, preview = "")
        s.copy(
            expression = result,
            preview = "",
            error = false,
            justEvaluated = true,
            history = listOf(HistoryItem(s.expression, result)) + s.history,
        )
    }

    fun onHistorySelected(item: HistoryItem) = _state.update {
        it.copy(expression = item.result, preview = "", error = false, justEvaluated = true)
    }

    fun onClearHistory() = _state.update { it.copy(history = emptyList()) }

    /** 套用一次編輯，並重新計算預覽。 */
    private inline fun edit(crossinline transform: (CalcState) -> String) = _state.update { s ->
        val expr = transform(s)
        val changed = expr != s.expression
        s.copy(
            expression = expr,
            preview = previewFor(expr),
            error = false,
            justEvaluated = s.justEvaluated && !changed,
        )
    }

    /** 預覽時忽略結尾還沒輸入完的運算子，例如 "12+3+" 仍顯示 15。 */
    private fun previewFor(expr: String): String {
        val trimmed = expr.trimEnd { isOperator(it) }
        return if (trimmed.isEmpty() || isPlainNumber(trimmed)) "" else tryEvaluate(trimmed) ?: ""
    }

    /** 自動補上缺少的右括號後計算；失敗回傳 null。 */
    private fun tryEvaluate(expr: String): String? = try {
        CalculatorEngine.format(CalculatorEngine.evaluate(expr + ")".repeat(openCount(expr).coerceAtLeast(0))))
    } catch (e: CalcException) {
        null
    } catch (e: ArithmeticException) {
        null
    }

    private companion object {
        fun isOperator(c: Char) = c in "+−×÷"

        fun isPlainNumber(expr: String) = expr.removePrefix("−").all { it.isDigit() || it == '.' }

        fun openCount(expr: String) = expr.count { it == '(' } - expr.count { it == ')' }

        /** 算式結尾正在輸入的數字。 */
        fun currentNumber(expr: String) = expr.takeLastWhile { it.isDigit() || it == '.' }

        /** 在 ) 或 % 之後直接輸入數字時，自動補上 ×。 */
        fun implicitTimes(expr: String) = if (expr.lastOrNull() == ')' || expr.lastOrNull() == '%') "×" else ""
    }
}
