package com.jack.jackcalc.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayFormatterTest {
    private fun f(s: String) = DisplayFormatter.withGrouping(s)

    @Test fun groupsEachNumberInExpression() = assertEquals("46,500+3,000+500", f("46500+3000+500"))
    @Test fun leavesDecimalPartAlone() = assertEquals("1,234.56789", f("1234.56789"))
    @Test fun trailingDot() = assertEquals("1,000.", f("1000."))
    @Test fun negativeResult() = assertEquals("−1,000,000", f("−1000000"))
    @Test fun shortNumbersUnchanged() = assertEquals("(12)×999%", f("(12)×999%"))
    @Test fun empty() = assertEquals("", f(""))

    @Test fun lineBreaksOnlyAfterOperators() =
        assertEquals("46,500+\u200B3,000×\u200B(2−\u200B1)", DisplayFormatter.withLineBreaks("46,500+3,000×(2−1)"))

    @Test fun forDisplayMapsCursorPositions() {
        val d = DisplayFormatter.forDisplay("1234+5")
        assertEquals("1,234+\u200B5", d.text)
        assertEquals(0, d.toDisplay(0))
        assertEquals(1, d.toDisplay(1)) // 1|,234：游標在逗號前面
        assertEquals(5, d.toDisplay(4)) // 1,234|+
        assertEquals(7, d.toDisplay(5)) // 運算子後面（換行點之後）
        assertEquals(8, d.toDisplay(6))
        assertEquals(1, d.toRaw(2)) // 點在逗號後面 → 原始位置 1
        assertEquals(6, d.toRaw(8))
    }
}
