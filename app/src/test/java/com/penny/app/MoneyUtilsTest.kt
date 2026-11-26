package com.penny.app

import com.google.common.truth.Truth.assertThat
import com.penny.app.domain.util.MoneyUtils
import org.junit.Test

class MoneyUtilsTest {

    @Test
    fun `parses INR strings to exact integer paise with HALF_UP rounding`() {
        assertThat(MoneyUtils.parseRupeesToPaise("₹1,234.56")).isEqualTo(123_456L)
        assertThat(MoneyUtils.parseRupeesToPaise("Rs. 99.995")).isEqualTo(10_000L)
        assertThat(MoneyUtils.parseRupeesToPaise("INR 500")).isEqualTo(50_000L)
        assertThat(MoneyUtils.parseRupeesToPaise("invalid")).isNull()
    }

    @Test
    fun `formats paise using Indian numbering system`() {
        assertThat(MoneyUtils.formatInr(12_345_678L)).isEqualTo("₹1,23,456.78")
        assertThat(MoneyUtils.formatInr(-50_000L, includePaise = false)).isEqualTo("-₹500")
        assertThat(MoneyUtils.formatCompactInr(1_250_000L)).isEqualTo("₹12.5k")
    }
}
