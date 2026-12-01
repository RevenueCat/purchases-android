package com.revenuecat.purchases.ui.revenuecatui.utils

import android.os.Build
import androidx.annotation.RequiresApi
import java.text.DateFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

internal interface DateFormatter {

    fun format(date: Date, locale: Locale): String
}

internal class DefaultDateFormatter : DateFormatter {

    override fun format(date: Date, locale: Locale): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            formatUsingDateTimeFormatter(date, locale)
        } else {
            formatUsingDateFormat(date, locale)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun formatUsingDateTimeFormatter(date: Date, locale: Locale): String {
        val localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return localDate.format(formatter)
    }

    private fun formatUsingDateFormat(date: Date, locale: Locale): String {
        val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
        return formatter.format(date)
    }
}
