package com.jack.jackcalc.ui

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jack.jackcalc.ui.theme.JackCalcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalculatorScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private fun tap(vararg keys: String) = keys.forEach { rule.onNodeWithTag("key_$it").performClick() }

    @Test
    fun onePlusTwoEqualsThree() {
        rule.setContent { JackCalcTheme { CalculatorScreen() } }

        tap("1", "+", "2")
        rule.onNodeWithTag("expression").assertTextEquals("1+2")
        rule.onNodeWithTag("preview").assertTextEquals("3")

        tap("=")
        rule.onNodeWithTag("expression").assertTextEquals("3")
    }

    @Test
    fun historySheetListsCalculation() {
        rule.setContent { JackCalcTheme { CalculatorScreen() } }

        tap("6", "×", "7", "=")
        rule.onNodeWithTag("history_button").performClick()
        rule.onNodeWithText("= 42").assertExists()
    }
}
