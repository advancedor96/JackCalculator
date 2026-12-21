package com.jack.jackcalc.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class PasteNormalizerTest {
    private fun n(s: String) = PasteNormalizer.normalize(s)

    @Test fun dropsThousandsSeparatorsAndCurrency() = assertEquals("1234567.89", n("NT$ 1,234,567.89 元"))
    @Test fun fullWidthDigits() = assertEquals("123", n("１２３"))
    @Test fun asciiOperators() = assertEquals("3×4÷2−1+5", n("3*4/2-1+5"))
    @Test fun keepsParenAndPercent() = assertEquals("(1+2)×10%", n("(1 + 2) * 10%"))
    @Test fun xBetweenNumbersIsTimes() = assertEquals("3×4", n("3 x 4"))
    @Test fun xInWordsIsDropped() = assertEquals("100", n("Text 100"))
    @Test fun leadingDotGetsZero() = assertEquals("0.5", n(".5"))
    @Test fun nothingUsable() = assertEquals("", n("hello"))
}
