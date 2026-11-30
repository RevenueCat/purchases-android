package com.revenuecat.purchases.ui.revenuecatui.utils

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
@Config(sdk = [24, 26])
class DefaultDateFormatterTest {

    private lateinit var originalTimeZone: TimeZone
    private val formatter = DefaultDateFormatter()

    // 2026-03-05T12:00:00Z
    private val sampleDate = Date(1772712000000L)

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun `formats date using US locale conventions`() {
        val result = formatter.format(sampleDate, Locale.US)

        assertThat(result).isEqualTo(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.US).format(sampleDate))
        assertThat(result).isEqualTo("Mar 5, 2026")
    }

    @Test
    fun `formats date using Japanese locale conventions`() {
        val result = formatter.format(sampleDate, Locale.JAPAN)

        assertThat(result).isEqualTo(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.JAPAN).format(sampleDate))
        assertThat(result).startsWith("2026")
    }

    @Test
    fun `formats date using German locale conventions`() {
        val result = formatter.format(sampleDate, Locale.GERMANY)

        assertThat(result).isEqualTo(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.GERMANY).format(sampleDate))
    }

    @Test
    fun `formats date using UK locale conventions`() {
        val result = formatter.format(sampleDate, Locale.UK)

        assertThat(result).isEqualTo(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.UK).format(sampleDate))
    }
}
