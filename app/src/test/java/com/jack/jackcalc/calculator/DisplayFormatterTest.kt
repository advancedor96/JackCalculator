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
}
