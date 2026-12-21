package com.revenuecat.apitester.kotlin

import android.content.Context
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.identity.AuthenticationConfiguration
import com.revenuecat.purchases.identity.AuthenticationDelegate

@OptIn(InternalRevenueCatAPI::class)
@Suppress("unused", "UNUSED_VARIABLE")
private class AuthenticationConfigurationAPI {
    fun check(context: Context, delegate: AuthenticationDelegate) {
        val config: AuthenticationConfiguration = AuthenticationConfiguration.Builder()
            .delegate(delegate)
            .delegate(null)
            .build()
        val configDelegate: AuthenticationDelegate? = config.delegate

        val configuration: PurchasesConfiguration = PurchasesConfiguration.Builder(context, apiKey = "")
            .authenticationConfiguration(config)
            .build()
    }

    @Deprecated("Checks deprecated APIs")
    fun checkDeprecated(context: Context) {
        val builder: PurchasesConfiguration.Builder = PurchasesConfiguration.Builder(context, apiKey = "")
            .iamEnabled(true)
            .iamEnabled(false)
    }

    fun checkDelegate() {
        val delegate = object : AuthenticationDelegate {
            override fun authenticatorDidEncounterError(error: PurchasesError) = Unit
            override fun authenticatorDidUpdateAccessToken(newAccessToken: String?) = Unit
        }
    }
}
