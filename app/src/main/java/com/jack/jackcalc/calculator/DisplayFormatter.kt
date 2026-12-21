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

    /**
     * 主畫面算式的顯示文字（千分位逗號 + 換行點），並記錄游標位置的對應關係。
     *
     * 【新手說明】顯示的字串比原始算式多了逗號和零寬空白，所以「第幾個字」在兩邊不一樣。
     * 例如原始 "1234" 的游標在 1 後面（位置 1），顯示成 "1,234" 時要畫在逗號前面（也是位置 1）；
     * 但原始的位置 4（結尾）在顯示字串裡是位置 5。DisplayText 就是負責這兩種位置的換算。
     */
    fun forDisplay(expr: String): DisplayText {
        // 先找出哪些原始位置的「前面」要插逗號
        val commaBefore = BooleanArray(expr.length + 1)
        NUMBER.findAll(expr).forEach { m ->
            val n = m.value.substringBefore('.').length
            for (k in 1 until n) if ((n - k) % 3 == 0) commaBefore[m.range.first + k] = true
        }
        val rawToDisplay = IntArray(expr.length + 1)
        val text = buildString {
            expr.forEachIndexed { i, c ->
                if (commaBefore[i]) append(',')
                append(c)
                if (c in "+−×÷") append(BREAK)
                rawToDisplay[i + 1] = length
            }
        }
        return DisplayText(text, rawToDisplay)
    }

    private fun group(digits: String) = digits.reversed().chunked(3).joinToString(",").reversed()
}

/**
 * 顯示用的算式文字。rawToDisplay[i] 是原始算式第 i 個位置（0..length）在 text 中的位置；
 * 游標畫在某個字元後面，所以位置會落在它後面的逗號之前。
 */
class DisplayText(val text: String, private val rawToDisplay: IntArray) {
    fun toDisplay(raw: Int): Int = rawToDisplay[raw.coerceIn(0, rawToDisplay.size - 1)]

    /** 使用者點在顯示文字的某個位置時，換算回原始算式的位置。 */
    fun toRaw(display: Int): Int = rawToDisplay.indexOfLast { it <= display }.coerceAtLeast(0)
}
