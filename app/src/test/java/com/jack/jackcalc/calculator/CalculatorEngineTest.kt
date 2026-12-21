package com.jack.jackcalc.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 【新手說明】單元測試（像 Jest），在電腦上直接執行，不需要手機。
 * 執行方式：./gradlew test，或在 Android Studio 點函式左邊的綠色 ▶。
 * 每個 @Test 函式是一個測試案例；assertEquals(預期值, 實際值) 像 expect(實際值).toBe(預期值)。
 * @Test(expected = CalcException::class) 表示這個測試「預期會丟出錯誤」。
 */
class CalculatorEngineTest {

    private fun calc(expr: String) = CalculatorEngine.format(CalculatorEngine.evaluate(expr))

    @Test fun precedence() = assertEquals("14", calc("2+3×4"))
    @Test fun parentheses() = assertEquals("20", calc("(2+3)×4"))
    @Test fun nestedParentheses() = assertEquals("21", calc("((1+2)×(3+4))"))
    @Test fun unaryMinus() = assertEquals("−3", calc("−5+2"))
    @Test fun minusInsideParentheses() = assertEquals("−6", calc("3×(−2)"))
    @Test fun percentOfProduct() = assertEquals("20", calc("200×10%"))
    @Test fun percentAlone() = assertEquals("0.5", calc("50%"))
    @Test fun decimalPrecision() = assertEquals("0.3", calc("0.1+0.2"))
    @Test fun division() = assertEquals("2.5", calc("5÷2"))
    @Test fun repeatingDivision() = assertEquals("0.333333333333333", calc("1÷3"))
    @Test fun implicitMultiplication() = assertEquals("6", calc("2(3)"))
    @Test fun implicitMultiplicationBetweenParentheses() = assertEquals("6", calc("(2)(3)"))
    @Test fun asciiOperators() = assertEquals("4", calc("10-2*3"))
    @Test fun noScientificNotation() = assertEquals("100000000000000000000", calc("10000000000×10000000000"))
    @Test fun zeroResult() = assertEquals("0", calc("0.5−0.5"))

    @Test(expected = CalcException::class)
    fun divideByZero() { calc("5÷0") }

    @Test(expected = CalcException::class)
    fun unclosedParenthesis() { calc("(2+3") }

    @Test(expected = CalcException::class)
    fun trailingOperator() { calc("2+") }

    @Test(expected = CalcException::class)
    fun empty() { calc("") }
}
