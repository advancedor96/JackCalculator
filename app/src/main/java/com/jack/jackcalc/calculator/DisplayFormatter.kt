package com.jack.jackcalc.calculator

/**
 * 只用於顯示：替算式或結果中每個數字的整數部分加上千分位逗號。
 *
 * 【新手說明】計算用的字串（ViewModel 裡的 expression）一律不含逗號，
 * 只有在畫面上顯示前才呼叫這裡加上逗號，避免逗號干擾計算。
 * 類似前端常見的做法：資料存原始值，顯示時才用 Intl.NumberFormat 格式化。
 */
object DisplayFormatter {
    private val NUMBER = Regex("""\d+(\.\d*)?""")

    fun withGrouping(text: String): String = NUMBER.replace(text) { m ->
        val intPart = m.value.substringBefore('.')
        group(intPart) + m.value.substring(intPart.length)
    }

    /** 顯示用的換行點：在運算子後插入零寬空白，換行時才不會把數字從中間切斷。 */
    const val BREAK = '\u200B'

    fun withLineBreaks(text: String): String = buildString {
        text.forEach { c ->
            append(c)
            if (c in "+−×÷") append(BREAK)
        }
    }

    private fun group(digits: String) = digits.reversed().chunked(3).joinToString(",").reversed()
}
