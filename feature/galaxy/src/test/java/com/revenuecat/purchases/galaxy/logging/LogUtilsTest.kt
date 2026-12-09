package com.revenuecat.purchases.galaxy.logging

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.strings.Emojis
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(InternalRevenueCatAPI::class)
class LogUtilsTest {
    private class Handler : LogHandler {
        var errorMessage: String? = null

        override fun v(tag: String, msg: String) = Unit
        override fun d(tag: String, msg: String) = Unit
        override fun i(tag: String, msg: String) = Unit
        override fun w(tag: String, msg: String) = Unit
        override fun e(tag: String, msg: String, throwable: Throwable?) {
            errorMessage = msg
        }
    }

    private val handler = Handler()
    private lateinit var previousHandler: LogHandler

    @Before
    fun setUp() {
        previousHandler = currentLogHandler
        currentLogHandler = handler
    }

    @After
    fun tearDown() {
        currentLogHandler = previousHandler
    }

    @Test
    fun `errorLog reports a store error as a store error`() {
        errorLog(PurchasesError(PurchasesErrorCode.StoreProblemError))

        assertThat(handler.errorMessage).startsWith(Emojis.ROBOT)
    }

    @Test
    fun `errorLog reports a non-store error as a RevenueCat error`() {
        errorLog(PurchasesError(PurchasesErrorCode.NetworkError))

        assertThat(handler.errorMessage).startsWith(Emojis.SAD_CAT_EYES)
    }
}
