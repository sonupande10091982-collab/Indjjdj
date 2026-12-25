package com.example

import com.example.data.model.formatBytes
import com.example.data.utils.SafeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeskOsCoreUnitTest {

    @Test
    fun calculator_evaluatesPrecedenceAndParentheses() {
        val result = SafeCalculator.evaluate("(24 × 3) + 18 ÷ 2")
        assertTrue(result is SafeCalculator.Result.Value)
        assertEquals("81", (result as SafeCalculator.Result.Value).formatted)
    }

    @Test
    fun calculator_rejectsDivideByZero() {
        val result = SafeCalculator.evaluate("12 / 0")
        assertTrue(result is SafeCalculator.Result.Error)
    }

    @Test
    fun formatBytes_formatsUnitsCleanly() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("2.0 KB", formatBytes(2048))
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
    }
}
