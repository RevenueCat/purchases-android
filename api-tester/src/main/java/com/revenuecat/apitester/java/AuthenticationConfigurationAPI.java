package com.revenuecat.apitester.java;

import android.content.Context;

import androidx.annotation.OptIn;

import com.revenuecat.purchases.InternalRevenueCatAPI;
import com.revenuecat.purchases.PurchasesConfiguration;
import com.revenuecat.purchases.identity.AuthenticationConfiguration;
import com.revenuecat.purchases.identity.AuthenticationDelegate;

@OptIn(markerClass = InternalRevenueCatAPI.class)
final class AuthenticationConfigurationAPI {
    static void check(final Context context, final AuthenticationDelegate delegate) {
        final AuthenticationConfiguration config = new AuthenticationConfiguration.Builder()
                .delegate(delegate)
                .delegate(null)
                .build();
        final AuthenticationDelegate configDelegate = config.getDelegate();

        final PurchasesConfiguration configuration = new PurchasesConfiguration.Builder(context, "")
                .authenticationConfiguration(config)
                .build();
    }

    @SuppressWarnings("deprecation")
    static void checkDeprecated(final Context context) {
        final PurchasesConfiguration.Builder builder = new PurchasesConfiguration.Builder(context, "")
                .iamEnabled(true)
                .iamEnabled(false);
    }
}
