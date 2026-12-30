package com.example.mvi_compose

import com.example.mvi_compose.util.formatDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatDateTimeTest {

    @Test
    fun acceptsAnyNumberOfDecimals() {
        for (decimals in listOf("", ".12", ".123", ".123456", ".123456789")) {
            assertEquals("2026-12-30 14:05:09", formatDateTime("2026-12-30T14:05:09$decimals"))
        }
    }
}
