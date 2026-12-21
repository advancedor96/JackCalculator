package com.jack.jackcalc.calculator

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 【新手說明】ViewModel 的單元測試：模擬「依序按下一串按鍵」，檢查算式、預覽、歷史紀錄。
 * - @Before 在每個測試前執行（像 Jest 的 beforeEach），@After 在每個測試後執行。
 * - Dispatchers.setMain(...)：ViewModel 裡的 viewModelScope 預設要在 Android 的主執行緒上跑，
 *   電腦上沒有，所以測試時換成一個會「立刻執行」的替代品。
 * - 用 InMemoryHistoryRepository 代替真正的手機儲存空間（像 Jest 的 mock）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalculatorViewModelTest {

    private lateinit var repo: InMemoryHistoryRepository
    private lateinit var vm: CalculatorViewModel
    private val state get() = vm.state.value
    private val historyPairs get() = state.history.map { it.expression to it.result }

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = InMemoryHistoryRepository()
        vm = newViewModel()
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun newViewModel(): CalculatorViewModel {
        var n = 0
        return CalculatorViewModel(repo) { "id${n++}" }
    }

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

    @Test fun equalsShowsResult() {
        press("1+2=")
        assertEquals("3", state.expression)
        assertEquals("", state.preview)
        assertEquals(listOf("1+2" to "3"), historyPairs)
    }

    @Test fun operatorAfterEqualsContinuesAsNewEntry() {
        press("1+2=×4")
        assertEquals("3×4", state.expression)
        assertEquals("12", state.preview)
        assertEquals(listOf("3×4" to "12", "1+2" to "3"), historyPairs)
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

    // ---- 不按 = 自動存入歷史 ----

    @Test fun historySavedWithoutEquals() {
        press("12+3")
        assertEquals(listOf("12+3" to "15"), historyPairs)
    }

    @Test fun sameCalculationUpdatesSingleEntry() {
        press("12+3×4")
        assertEquals(listOf("12+3×4" to "24"), historyPairs)
    }

    @Test fun trailingOperatorAndOpenParenStoredAsCompleteExpression() {
        press("12+3+")
        assertEquals(listOf("12+3" to "15"), historyPairs)
        press("(4+1")
        assertEquals(listOf("12+3+(4+1)" to "20"), historyPairs)
    }

    @Test fun plainNumberCreatesNoEntry() {
        press("12")
        assertTrue(state.history.isEmpty())
    }

    @Test fun backspacingToPlainNumberRemovesLiveEntry() {
        press("12+3<<")
        assertTrue(state.history.isEmpty())
        press("+5")
        assertEquals(listOf("12+5" to "17"), historyPairs)
    }

    @Test fun clearEndsCalculationAndNextOneIsNewEntry() {
        press("1+1C2+2")
        assertEquals(listOf("2+2" to "4", "1+1" to "2"), historyPairs)
    }

    @Test fun clearKeepsHistory() {
        press("1+1C")
        assertEquals("", state.expression)
        assertEquals(1, state.history.size)
        assertNull(state.liveEntryId)
    }

    // ---- 還原、刪除、清除 ----

    @Test fun selectingHistoryRestoresExpressionAndResult() {
        press("8×6C1+1")
        vm.onHistorySelected(state.history[1])
        assertEquals("8×6", state.expression)
        assertEquals("48", state.preview)
        assertEquals(2, state.history.size)
    }

    @Test fun editingRestoredEntryCreatesNewEntryAndKeepsOriginal() {
        press("8×6C")
        vm.onHistorySelected(state.history[0])
        press("+2")
        assertEquals(listOf("8×6+2" to "50", "8×6" to "48"), historyPairs)
    }

    @Test fun deleteSingleEntry() {
        press("1+1C2+2C")
        vm.onDeleteHistoryItem(state.history[0])
        assertEquals(listOf("1+1" to "2"), historyPairs)
    }

    @Test fun deletingLiveEntryThenTypingCreatesNewOne() {
        press("1+1")
        vm.onDeleteHistoryItem(state.history[0])
        press("1")
        assertEquals(listOf("1+11" to "12"), historyPairs)
    }

    @Test fun clearHistory() {
        press("1+1C2+2")
        vm.onClearHistory()
        assertTrue(state.history.isEmpty())
        assertTrue(repo.items.isEmpty())
    }

    // ---- 永久保存 ----

    @Test fun historyIsPersistedAndReloaded() {
        press("1+1C2+2")
        assertEquals(listOf("2+2" to "4", "1+1" to "2"), repo.items.map { it.expression to it.result })
        vm = newViewModel()
        assertEquals(listOf("2+2" to "4", "1+1" to "2"), historyPairs)
    }

    @Test fun backspace() {
        press("12+3<<")
        assertEquals("12", state.expression)
    }

    // ---- 游標 ----

    /** 把游標移到第 pos 個字元前面（像點顯示區）。 */
    private fun at(pos: Int) = vm.onCursorMove(pos)

    private val withCursor get() = state.expression.substring(0, state.cursor) + "|" + state.expression.substring(state.cursor)

    @Test fun cursorFollowsTyping() {
        press("12+3")
        assertEquals("12+3|", withCursor)
        press("=")
        assertEquals("15|", withCursor)
        press("C")
        assertEquals("|", withCursor)
    }

    @Test fun digitsInsertAtCursor() {
        press("12+3")
        at(2)
        press("5")
        assertEquals("125|+3", withCursor)
        assertEquals("128", state.preview)
    }

    @Test fun backspaceDeletesBeforeCursor() {
        press("12+3")
        at(2)
        press("<")
        assertEquals("1|+3", withCursor)
        at(0)
        press("<")
        assertEquals("|1+3", withCursor)
    }

    @Test fun operatorAtCursorReplacesNeighbourOperator() {
        press("5+3")
        at(1)
        press("×")
        assertEquals("5×|3", withCursor)
    }

    @Test fun dotRespectsWholeNumber() {
        press("1.5")
        at(1)
        press(".")
        assertEquals("1|.5", withCursor)
    }

    @Test fun movingCursorAfterEqualsKeepsResult() {
        press("1+2=")
        at(0)
        press("9")
        assertEquals("9|3", withCursor)
    }

    // ---- 游標下的智慧括號 ----

    @Test fun parenOpensBeforeNumberAtStart() {
        press("2+3")
        at(0)
        press("(")
        assertEquals("(|2+3", withCursor)
    }

    @Test fun parenClosesInMiddle() {
        press("2+3×4")
        at(0)
        press("(")
        at(4)
        press("(")
        assertEquals("(2+3)|×4", withCursor)
        assertEquals("20", state.preview)
    }

    @Test fun parenDoesNotCloseWhatIsAlreadyClosed() {
        press("(2+3(")
        assertEquals("(2+3)|", withCursor)
        at(4)
        press("(")
        assertEquals("(2+3(|)", withCursor)
    }

    @Test fun parenInsideNumberClosesAfterNumber() {
        press("(1+234")
        at(4)
        press("(")
        assertEquals("(1+234)|", withCursor)
    }

    @Test fun parenInsideNumberOpensBeforeNumber() {
        press("1+234")
        at(3)
        press("(")
        assertEquals("1+(|234", withCursor)
    }

    @Test fun parenInsideNumberClosesAfterPercent() {
        press("(1+50%")
        at(4)
        press("(")
        assertEquals("(1+50%)|", withCursor)
    }

    // ---- 貼上 ----

    @Test fun pasteInsertsNormalizedNumberAtCursor() {
        press("2×")
        vm.onPaste("NT$ 1,234 元")
        assertEquals("2×1234|", withCursor)
        assertEquals("2468", state.preview)
        assertEquals(listOf("2×1234" to "2468"), historyPairs)
    }

    @Test fun pasteInMiddle() {
        press("1+2")
        at(2)
        vm.onPaste("３０")
        assertEquals("1+30|2", withCursor)
    }

    @Test fun pasteAfterEqualsStartsOverUnlessOperator() {
        press("1+2=")
        vm.onPaste("50")
        assertEquals("50|", withCursor)
        press("+1=")
        vm.onPaste("*2")
        assertEquals("51×2|", withCursor)
    }

    @Test fun pasteOperatorReplacesTrailingOperator() {
        press("5+")
        vm.onPaste("*3")
        assertEquals("5×3|", withCursor)
    }

    @Test fun pasteAfterParenAddsTimes() {
        press("(2(")
        vm.onPaste("3")
        assertEquals("(2)×3|", withCursor)
    }

    @Test fun pasteWithNothingUsableDoesNothing() {
        press("5")
        vm.onPaste("hello")
        assertEquals("5|", withCursor)
    }
}
