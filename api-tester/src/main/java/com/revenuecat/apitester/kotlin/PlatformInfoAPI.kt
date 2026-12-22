package com.revenuecat.apitester.kotlin

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.PlatformInfo

@Suppress("unused", "UNUSED_VARIABLE")
private class PlatformInfoAPI {
    fun check(platformInfo: PlatformInfo) {
        val flavor: String = platformInfo.flavor
        val version: String? = platformInfo.version
        val withoutAdditionalHeaders = PlatformInfo(flavor = "flutter", version = "9.0.0")
    }

    @OptIn(InternalRevenueCatAPI::class)
    fun checkInternalRevenueCatAPIs() {
        val platformInfo = PlatformInfo(
            flavor = "flutter",
            version = "9.0.0",
            additionalHeaders = mapOf("X-Flutter-Version" to "3.41.0"),
        )
    }
}
