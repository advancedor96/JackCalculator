package com.jack.jackcalc.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CalculatorViewModelTest {

    private lateinit var vm: CalculatorViewModel
    private val state get() = vm.state.value

    @Before fun setUp() { vm = CalculatorViewModel() }

    /** 依序按下按鍵：數字、. 、運算子、( 代表 ()、% 、= 、C、< 代表倒退、D 代表 00。 */
    private fun press(keys: String) = keys.forEach { k ->
        when (k) {
            in '0'..'9' -> vm.onDigit(k)
            'D' -> vm.onDoubleZero()
            '.' -> vm.onDot()
            '+', '−', '×', '÷' -> vm.onOperator(k)
            '(' -> vm.onParenthesis()
            '%' -> vm.onPercent()
            '=' -> vm.onEquals()
            'C' -> vm.onClear()
            '<' -> vm.onBackspace()
            else -> error("unknown key $k")
        }
    }

    @Test fun operatorReplacesTrailingOperator() {
        press("5+×")
        assertEquals("5×", state.expression)
    }

    @Test fun onlyMinusAllowedAtStart() {
        press("×+−")
        assertEquals("−", state.expression)
        press("+")
        assertEquals("", state.expression)
    }

    @Test fun singleDotPerNumber() {
        press("1.2.3")
        assertEquals("1.23", state.expression)
        press("+.")
        assertEquals("1.23+0.", state.expression)
    }

    @Test fun leadingZeroIsReplaced() {
        press("07")
        assertEquals("7", state.expression)
    }

    @Test fun doubleZeroRules() {
        press("D")
        assertEquals("0", state.expression)
        press("D")
        assertEquals("0", state.expression)
        press("C5D")
        assertEquals("500", state.expression)
    }

    @Test fun smartParentheses() {
        press("((2+3")
        assertEquals("((2+3", state.expression)
        press("((")
        assertEquals("((2+3))", state.expression)
        press("(")
        assertEquals("((2+3))(", state.expression)
    }

    @Test fun digitAfterCloseParenAddsTimes() {
        press("(2+3(4")
        assertEquals("(2+3)×4", state.expression)
        assertEquals("20", state.preview)
    }

    @Test fun percentOnlyAfterNumberOrParen() {
        press("%")
        assertEquals("", state.expression)
        press("200×10%")
        assertEquals("20", state.preview)
    }

    @Test fun previewUpdatesWhileTyping() {
        press("12")
        assertEquals("", state.preview)
        press("+3")
        assertEquals("15", state.preview)
        press("+")
        assertEquals("15", state.preview)
    }

    @Test fun previewAutoClosesParentheses() {
        press("(2+3")
        assertEquals("5", state.preview)
    }

    @Test fun equalsShowsResultAndAddsHistory() {
        press("1+2=")
        assertEquals("3", state.expression)
        assertEquals("", state.preview)
        assertEquals(listOf(HistoryItem("1+2", "3")), state.history)
    }

    @Test fun operatorAfterEqualsContinues() {
        press("1+2=×4")
        assertEquals("3×4", state.expression)
        assertEquals("12", state.preview)
    }

    @Test fun digitAfterEqualsStartsOver() {
        press("1+2=7")
        assertEquals("7", state.expression)
    }

    @Test fun divideByZeroShowsErrorAndKeepsExpression() {
        press("5÷0=")
        assertTrue(state.error)
        assertEquals("5÷0", state.expression)
        assertTrue(state.history.isEmpty())
        press("<")
        assertFalse(state.error)
    }

    @Test fun clearKeepsHistory() {
        press("1+1=C")
        assertEquals("", state.expression)
        assertEquals(1, state.history.size)
    }

    @Test fun historyNewestFirstAndSelectable() {
        press("1+1=C2+2=")
        assertEquals(listOf("2+2", "1+1"), state.history.map { it.expression })
        vm.onHistorySelected(state.history[1])
        assertEquals("2", state.expression)
        press("+1")
        assertEquals("3", state.preview)
        vm.onClearHistory()
        assertTrue(state.history.isEmpty())
    }

    @Test fun backspace() {
        press("12+3<<")
        assertEquals("12", state.expression)
    }
}
