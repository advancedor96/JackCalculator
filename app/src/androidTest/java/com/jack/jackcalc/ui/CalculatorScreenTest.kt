package com.jack.jackcalc.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jack.jackcalc.calculator.CalculatorViewModel
import com.jack.jackcalc.calculator.DisplayFormatter
import com.jack.jackcalc.calculator.InMemoryHistoryRepository
import com.jack.jackcalc.ui.theme.JackCalcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 【新手說明】UI 測試（像 Playwright / Testing Library），必須在模擬器或手機上執行：
 *   ./gradlew connectedAndroidTest
 * - createComposeRule() 會開一個空白畫面，setContent 把要測的元件放上去。
 * - onNodeWithTag("key_1") 用 testTag 找元素（像 getByTestId），performClick() 模擬點擊。
 */
@RunWith(AndroidJUnit4::class)
class CalculatorScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private var clipboard: ClipboardManager? = null

    private fun setUp() = rule.setContent {
        clipboard = LocalClipboardManager.current
        JackCalcTheme { CalculatorScreen(CalculatorViewModel(InMemoryHistoryRepository())) }
    }

    /** 比對顯示文字，忽略換行用的零寬空白。 */
    private fun assertShown(tag: String, expected: String) =
        rule.onNodeWithTag(tag).assert(
            SemanticsMatcher("text == $expected") { node ->
                node.config.getOrNull(SemanticsProperties.Text)
                    ?.joinToString("") { it.text }
                    ?.replace(DisplayFormatter.BREAK.toString(), "") == expected
            },
        )

    private fun tap(vararg keys: String) = keys.forEach { rule.onNodeWithTag("key_$it").performClick() }

    @Test
    fun onePlusTwoEqualsThree() {
        setUp()

        tap("1", "+", "2")
        assertShown("expression", "1+2")
        assertShown("preview", "3")

        tap("=")
        assertShown("expression", "3")
    }

    @Test
    fun longPressBackspaceDeletesRepeatedly() {
        setUp()

        tap("1", "2", "3", "4", "5", "6", "7", "8")
        rule.onNodeWithTag("key_backspace").performClick()
        assertShown("expression", "1,234,567")

        // 按住約 0.6 秒：400ms 後開始連刪，之後每 60ms 刪一個，所以會刪掉好幾個但不會全刪
        rule.onNodeWithTag("key_backspace").performTouchInput { longClick(durationMillis = 600) }
        val left = rule.onNodeWithTag("expression").fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString("") { it.text }
            .replace(DisplayFormatter.BREAK.toString(), "")
            .replace(",", "")
        assert(left.length in 1..5) { "expression after long press: $left" }
        assert("1234567".startsWith(left)) { "expression after long press: $left" }
    }

    @Test
    fun expressionShowsThousandsSeparators() {
        setUp()
        tap("4", "6", "5", "00", "+", "3", "0", "00")
        assertShown("expression", "46,500+3,000")
        assertShown("preview", "49,500")
    }

    @Test
    fun historySavedWithoutEqualsAndRestoredOnTap() {
        setUp()
        tap("6", "×", "7", "C")
        rule.onNodeWithTag("history_button").performClick()
        rule.onNodeWithText("6×7").assertExists()
        rule.onNodeWithText("42").assertExists()

        rule.onNodeWithTag("history_item").performClick()
        rule.onNodeWithTag("history_dialog").assertDoesNotExist()
        assertShown("expression", "6×7")
        assertShown("preview", "42")
    }

    @Test
    fun deleteHistoryItem() {
        setUp()
        tap("1", "+", "1", "C")
        rule.onNodeWithTag("history_button").performClick()
        rule.onNodeWithTag("history_delete").performClick()
        rule.onNodeWithTag("history_item").assertDoesNotExist()
        rule.onNodeWithTag("history_cancel").performClick()
        rule.onNodeWithTag("history_dialog").assertDoesNotExist()
    }

    @Test
    fun tapDisplayAndPasteConvertsNumber() {
        setUp()
        rule.runOnIdle { clipboard!!.setText(AnnotatedString("NT$ 1,234 元")) }
        tap("2", "×")
        rule.onNodeWithTag("expression").performTouchInput { click(centerRight) } // 點在算式最右邊 → 游標在結尾
        rule.onNodeWithTag("paste").performClick()
        assertShown("expression", "2×1,234")
        assertShown("preview", "2,468")
        rule.onNodeWithTag("paste").assertDoesNotExist()
    }
}
