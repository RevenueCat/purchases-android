package com.revenuecat.apitester.java;

import androidx.annotation.OptIn;

import com.revenuecat.purchases.InternalRevenueCatAPI;
import com.revenuecat.purchases.common.PlatformInfo;

import java.util.HashMap;

final class PlatformInfoAPI {
    static void check(final PlatformInfo platformInfo) {
        final String flavor = platformInfo.getFlavor();
        final String version = platformInfo.getVersion();
        final PlatformInfo withoutAdditionalHeaders = new PlatformInfo("flutter", "9.0.0");
    }

    @OptIn(markerClass = InternalRevenueCatAPI.class)
    static void checkInternalRevenueCatAPIs() {
        final PlatformInfo platformInfo = new PlatformInfo("flutter", "9.0.0", new HashMap<String, String>());
    }
}
