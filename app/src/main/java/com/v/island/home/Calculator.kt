package com.v.island.home

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object Calculator {
    private val OPERATOR = Regex("[-+*/^%×÷()]|sqrt|sin|cos|tan|log|ln|pi|π")

    fun evaluate(query: String): String? {
        val text = query.trim().removeSuffix("=").trim()
        if (text.isEmpty() || !OPERATOR.containsMatchIn(text) || text.none { it.isDigit() || it == 'π' }) return null
        val value = runCatching { Parser(text.lowercase()).parse() }.getOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        if (text.toDoubleOrNull() != null) return null
        return BigDecimal(value).round(MathContext(12)).stripTrailingZeros().toPlainString()
    }

    private class Parser(private val text: String) {
        private var position = 0

        fun parse(): Double {
            val value = sum()
            skipSpaces()
            require(position == text.length)
            return value
        }

        private fun sum(): Double {
            var value = product()
            while (true) {
                skipSpaces()
                value = when {
                    take('+') -> value + product()
                    take('-') -> value - product()
                    else -> return value
                }
            }
        }

        private fun product(): Double {
            var value = power()
            while (true) {
                skipSpaces()
                value = when {
                    take('*') || take('×') || take('x') -> value * power()
                    take('/') || take('÷') || take(':') -> value / power()
                    startsFactor() -> value * power()
                    else -> return value
                }
            }
        }

        private fun power(): Double {
            val base = unary()
            skipSpaces()
            return if (take('^')) base.pow(power()) else base
        }

        private fun unary(): Double {
            skipSpaces()
            if (take('-')) return -unary()
            if (take('+')) return unary()
            var value = atom()
            skipSpaces()
            while (take('%')) value /= 100.0
            return value
        }

        private fun atom(): Double {
            skipSpaces()
            if (take('(')) {
                val value = sum()
                skipSpaces()
                take(')')
                return value
            }
            if (take('π')) return PI
            val word = text.substring(position).takeWhile { it.isLetter() }
            if (word.isNotEmpty()) {
                position += word.length
                return when (word) {
                    "pi" -> PI
                    "e" -> E
                    "sqrt" -> sqrt(atom())
                    "sin" -> sin(Math.toRadians(atom()))
                    "cos" -> cos(Math.toRadians(atom()))
                    "tan" -> tan(Math.toRadians(atom()))
                    "log" -> log10(atom())
                    "ln" -> ln(atom())
                    else -> throw IllegalArgumentException(word)
                }
            }
            val number = text.substring(position).takeWhile { it.isDigit() || it == '.' || it == ',' }
            require(number.isNotEmpty())
            position += number.length
            return number.replace(',', '.').toDouble()
        }

        private fun startsFactor(): Boolean = position < text.length && (text[position] == '(' || text[position] == 'π' || text.startsWith("sqrt", position) || text.startsWith("pi", position))

        private fun take(character: Char): Boolean {
            if (position < text.length && text[position] == character) {
                position++
                return true
            }
            return false
        }

        private fun skipSpaces() {
            while (position < text.length && text[position] == ' ') position++
        }
    }
}
