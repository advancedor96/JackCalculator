package com.jack.jackcalc.calculator

import java.text.Normalizer

/**
 * 把使用者貼上的文字轉成計算機看得懂的算式。
 *
 * 【新手說明】從別的 app 複製的文字常常夾雜各種東西，例如 "NT$ 1,234 元"、全形的「１２３」、
 * 試算表的 "3*4"。這裡把它整理成只剩 0–9 . + − × ÷ % ( ) 的字串：
 * - 全形字轉半形（NFKC 正規化，像 JS 的 str.normalize('NFKC')）。
 * - 千分位逗號、空白、貨幣符號、中英文字都丟掉。
 * - ASCII 與各種寫法的運算子換成計算機用的符號：- → −、* → ×、/ → ÷。
 *   x 只有夾在兩個數字之間時（例如 "3 x 4"）才當成乘號。
 * - 以小數點開頭的數字補上 0，例如 ".5" → "0.5"。
 * 純 Kotlin，可以直接寫單元測試（見 PasteNormalizerTest）。
 */
object PasteNormalizer {

    fun normalize(text: String): String {
        val s = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val out = StringBuilder()
        s.forEachIndexed { i, c ->
            val mapped = when (c) {
                in '0'..'9', '+', '%', '(', ')' -> c
                '.' -> {
                    if (out.lastOrNull()?.isDigit() != true) out.append('0')
                    '.'
                }
                '-', '−', '–', '—', '‐', '‑' -> '−'
                '*', '×', '✕', '✖' -> '×'
                '/', '÷', '∕' -> '÷'
                'x', 'X' -> if (isTimesX(s, i)) '×' else null
                else -> null // 逗號、空白、貨幣符號、文字都丟掉
            }
            if (mapped != null) out.append(mapped)
        }
        return out.toString()
    }

    /** x 的左邊（略過空白）是數字或 )，右邊是數字或 ( 時，才當成乘號。 */
    private fun isTimesX(s: String, i: Int): Boolean {
        val prev = s.substring(0, i).trimEnd().lastOrNull()
        val next = s.substring(i + 1).trimStart().firstOrNull()
        return (prev?.isDigit() == true || prev == ')') && (next?.isDigit() == true || next == '(')
    }
}
