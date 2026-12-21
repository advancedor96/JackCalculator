package com.jack.jackcalc.calculator

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

class CalcException(message: String) : Exception(message)

/**
 * 解析並計算計算機算式。使用顯示用的符號：+ − × ÷ % ( )，
 * 也接受 ASCII 的 - * /。所有運算都以 BigDecimal 進行。
 */
object CalculatorEngine {

    private val MC = MathContext(15, RoundingMode.HALF_UP)
    private val HUNDRED = BigDecimal(100)

    fun evaluate(expr: String): BigDecimal {
        val tokens = tokenize(expr)
        if (tokens.isEmpty()) throw CalcException("empty")
        val parser = Parser(tokens)
        val result = parser.parseExpr()
        if (!parser.atEnd()) throw CalcException("unexpected token")
        return result
    }

    /** 去掉尾端多餘的 0，不使用科學記號。 */
    fun format(value: BigDecimal): String {
        val rounded = value.round(MC).stripTrailingZeros()
        if (rounded.signum() == 0) return "0"
        return rounded.toPlainString().replace('-', '−')
    }

    private sealed interface Token {
        data class Num(val value: BigDecimal) : Token
        data class Op(val ch: Char) : Token
    }

    private fun tokenize(expr: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) i++
                    val text = expr.substring(start, i)
                    if (text == "." || text.count { it == '.' } > 1) throw CalcException("bad number")
                    out += Token.Num(BigDecimal(text))
                }
                else -> {
                    val op = when (c) {
                        '+' -> '+'
                        '-', '−' -> '−'
                        '*', '×' -> '×'
                        '/', '÷' -> '÷'
                        '%', '(', ')' -> c
                        else -> throw CalcException("bad char: $c")
                    }
                    out += Token.Op(op)
                    i++
                }
            }
        }
        return out
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun atEnd() = pos >= tokens.size
        private fun peekOp(): Char? = (tokens.getOrNull(pos) as? Token.Op)?.ch

        fun parseExpr(): BigDecimal {
            var left = parseTerm()
            while (true) {
                when (peekOp()) {
                    '+' -> { pos++; left = left.add(parseTerm(), MC) }
                    '−' -> { pos++; left = left.subtract(parseTerm(), MC) }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): BigDecimal {
            var left = parseFactor()
            while (true) {
                val next = tokens.getOrNull(pos)
                when {
                    next is Token.Op && next.ch == '×' -> { pos++; left = left.multiply(parseFactor(), MC) }
                    next is Token.Op && next.ch == '÷' -> {
                        pos++
                        val right = parseFactor()
                        if (right.signum() == 0) throw CalcException("divide by zero")
                        left = left.divide(right, MC)
                    }
                    // 隱含乘法：2(3)、(2)(3)、(2)3
                    next is Token.Num || (next is Token.Op && next.ch == '(') ->
                        left = left.multiply(parseFactor(), MC)
                    else -> return left
                }
            }
        }

        private fun parseFactor(): BigDecimal {
            if (peekOp() == '−') {
                pos++
                return parseFactor().negate()
            }
            return parsePostfix()
        }

        private fun parsePostfix(): BigDecimal {
            var v = parsePrimary()
            while (peekOp() == '%') {
                pos++
                v = v.divide(HUNDRED, MC)
            }
            return v
        }

        private fun parsePrimary(): BigDecimal {
            val t = tokens.getOrNull(pos) ?: throw CalcException("unexpected end")
            return when {
                t is Token.Num -> { pos++; t.value }
                t is Token.Op && t.ch == '(' -> {
                    pos++
                    val v = parseExpr()
                    if (peekOp() != ')') throw CalcException("missing )")
                    pos++
                    v
                }
                else -> throw CalcException("unexpected token")
            }
        }
    }
}
