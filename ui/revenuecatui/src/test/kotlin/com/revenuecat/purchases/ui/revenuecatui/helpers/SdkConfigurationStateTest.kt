package com.revenuecat.purchases.ui.revenuecatui.helpers

import android.content.Context
import android.os.Bundle
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(InternalRevenueCatAPI::class)
@RunWith(AndroidJUnit4::class)
class SdkConfigurationStateTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val purchases = mockk<Purchases>()

    @Before
    fun setUp() {
        mockkObject(Purchases)
        every { Purchases.configure(any()) } returns purchases
    }

    @After
    fun tearDown() {
        unmockkObject(Purchases)
    }

    @Test
    fun `restore uses the initial ad recording setting after the runtime flag changes`() {
        val configuration = PurchasesConfiguration.Builder(context, "api_key")
            .adTrackingEnabled(false)
            .build()
        every { purchases.adTracker } returns mockk {
            every { isEnabled } returns true
        }

        saveAndRestoreConfiguration(configuration)

        verify(exactly = 1) { Purchases.configure(match { !it.initialAdTrackingEnabled }) }
    }

    @Test
    fun `restore keeps ad recording enabled when using the default configuration`() {
        val configuration = PurchasesConfiguration.Builder(context, "api_key").build()

        saveAndRestoreConfiguration(configuration)

        verify(exactly = 1) { Purchases.configure(match { it.initialAdTrackingEnabled }) }
    }

    private fun saveAndRestoreConfiguration(configuration: PurchasesConfiguration) {
        every { Purchases.isConfigured } returns true
        every { Purchases.sharedInstance } returns purchases
        every { purchases.currentConfiguration } returns configuration

        val state = Bundle()
        saveSdkConfiguration(state)
        every { Purchases.isConfigured } returns false

        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(state)
            parcel.setDataPosition(0)
            val restoredState = parcel.readBundle(SdkConfigurationState::class.java.classLoader)
            restoreSdkConfigurationIfNeeded(context, restoredState)
        } finally {
            parcel.recycle()
        }
    }
}
