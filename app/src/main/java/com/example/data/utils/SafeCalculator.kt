package com.example.data.utils

/**
 * Safe recursive-descent arithmetic evaluator supporting +, -, *, /, %, and parentheses.
 * Avoids any script engine or dynamic code execution.
 */
object SafeCalculator {

    sealed interface Result {
        data class Value(val number: Double, val formatted: String) : Result
        data class Error(val message: String) : Result
    }

    fun evaluate(rawInput: String): Result {
        val cleaned = rawInput
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("\\s+".toRegex(), "")
        if (cleaned.isEmpty()) return Result.Error("Enter an expression")
        if (!Regex("^[0-9.+*/()%\\-]+$").matches(cleaned)) {
            return Result.Error("Unsupported character in expression")
        }
        return try {
            val parser = Parser(cleaned)
            val value = parser.parseExpression()
            if (!parser.isAtEnd) {
                return Result.Error("Unexpected token near '${parser.peekChar()}'")
            }
            if (!value.isFinite()) return Result.Error("Result is undefined")
            val formatted = if (value == value.toLong().toDouble() && kotlin.math.abs(value) < 1e15) {
                value.toLong().toString()
            } else {
                String.format("%.6f", value).trimEnd('0').trimEnd('.')
            }
            Result.Value(value, formatted)
        } catch (e: IllegalArgumentException) {
            Result.Error(e.message ?: "Invalid expression")
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        val isAtEnd: Boolean get() = pos >= src.length
        fun peekChar(): Char? = src.getOrNull(pos)

        fun parseExpression(): Double {
            var left = parseTerm()
            while (!isAtEnd) {
                when (src[pos]) {
                    '+' -> { pos++; left += parseTerm() }
                    '-' -> { pos++; left -= parseTerm() }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (!isAtEnd) {
                when (src[pos]) {
                    '*' -> { pos++; left *= parseFactor() }
                    '/' -> {
                        pos++
                        val right = parseFactor()
                        require(right != 0.0) { "Cannot divide by zero" }
                        left /= right
                    }
                    '%' -> {
                        pos++
                        val right = parseFactor()
                        require(right != 0.0) { "Cannot modulo by zero" }
                        left %= right
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseFactor(): Double {
            if (isAtEnd) throw IllegalArgumentException("Unexpected end of expression")
            return when (src[pos]) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val value = parseExpression()
                    require(!isAtEnd && src[pos] == ')') { "Missing closing parenthesis" }
                    pos++
                    value
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (!isAtEnd && (src[pos].isDigit() || src[pos] == '.')) {
                if (src[pos] == '.') {
                    require(!hasDot) { "Invalid decimal number" }
                    hasDot = true
                }
                pos++
            }
            require(pos > start) { "Expected a number" }
            val text = src.substring(start, pos)
            return text.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number: $text")
        }
    }
}
