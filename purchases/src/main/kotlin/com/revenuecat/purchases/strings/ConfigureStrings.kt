package com.revenuecat.purchases.strings

internal object ConfigureStrings {
    const val APP_BACKGROUNDED = "App backgrounded"
    const val APP_FOREGROUNDED = "App foregrounded"
    const val CONFIGURING_PURCHASES_PROXY_URL_SET = "Purchases is being configured using a proxy for RevenueCat"
    const val DEBUG_ENABLED = "Debug logging enabled"
    const val INITIAL_APP_USER_ID = "Initial App User ID - %s"
    const val VERIFICATION_MODE_SELECTED = "Purchases configured with response verification: %s"
    const val LISTENER_SET = "Listener set"
    const val NO_SINGLETON_INSTANCE = "There is no singleton instance. " +
        "Make sure you configure Purchases before trying to get the default instance. " +
        "More info here: https://errors.rev.cat/configuring-sdk"
    const val SDK_VERSION = "SDK Version - %s"
    const val PACKAGE_NAME = "Package name - %s"
    const val LEGACY_API_KEY = "Looks like you're using a legacy API key.\n" +
        "This is still supported, but it's recommended to migrate to using platform-specific API key, " +
        "which should look like 'goog_1a2b3c4d5e6f7h', 'amzn_1a2b3c4d5e6f7h', " +
        "or 'galx_1a2b3c4d5e6f7h'.\n" +
        "See https://rev.cat/auth for more details."
    const val AMAZON_API_KEY_GOOGLE_STORE = "Looks like you're using an Amazon API key but have configured the SDK " +
        "for the Google play store.\nEither use a Google API key which should look like 'goog_1a2b3c4d5e6f7h' or " +
        "configure the SDK to use Amazon.\nSee https://rev.cat/auth for more details."
    const val GOOGLE_API_KEY_AMAZON_STORE = "Looks like you're using a Google API key but have configured the SDK " +
        "for the Amazon app store.\nEither use an Amazon API key which should look like 'amzn_1a2b3c4d5e6f7h' or " +
        "configure the SDK to use Google.\nSee https://rev.cat/auth for more details."
    const val GALAXY_API_KEY_GOOGLE_STORE = "Looks like you're using a Galaxy Store API key but have configured the " +
        "SDK for the Google Play Store.\nEither use a Google API key which should look like 'goog_1a2b3c4d5e6f7h' or " +
        "configure the SDK to use the Galaxy Store.\nSee https://rev.cat/auth for more details."
    const val GOOGLE_API_KEY_GALAXY_STORE = "Looks like you're using a Google API key but have configured the SDK " +
        "for the Galaxy Store.\nEither use a Galaxy Store API key which should look like 'galx_1a2b3c4d5e6f7h' or " +
        "configure the SDK to use the Play Store.\nSee https://rev.cat/auth for more details."
    const val GALAXY_API_KEY_AMAZON_STORE = "Looks like you're using a Galaxy Store API key but have configured " +
        "the SDK for the Amazon App Store.\nEither use an Amazon API key which should look like " +
        "'amzn_1a2b3c4d5e6f7h' or configure the SDK to use the Galaxy Store.\nSee https://rev.cat/auth for " +
        "more details."
    const val AMAZON_API_KEY_GALAXY_STORE = "Looks like you're using an Amazon API key but have configured the SDK " +
        "for the Galaxy Store.\nEither use a Galaxy Store API key which should look like 'galx_1a2b3c4d5e6f7h' or " +
        "configure the SDK to use Amazon.\nSee https://rev.cat/auth for more details."
    const val SIMULATED_STORE_API_KEY = "Using a Test Store API key.\n" +
        "The Test Store is for development only. Never use a Test Store API key in production. " +
        "Our SDK will crash if using it in production. Test Store purchases are simulated, " +
        "do not use Google Play or Amazon store, and generate no revenue. " +
        "Apps submitted with a Test Store API key will be rejected during App Review."
    const val INVALID_API_KEY = "The specified API Key is not recognized.\n" +
        "Ensure that you are using the public app-specific API key, " +
        "which should look like 'goog_1a2b3c4d5e6f7h', 'amzn_1a2b3c4d5e6f7h', " +
        "or 'galx_1a2b3c4d5e6f7h'.\n" +
        "See https://rev.cat/auth for more details."
    const val AUTO_SYNC_PURCHASES_DISABLED = "Automatic syncing of purchases has been disabled. \n" +
        "RevenueCat won’t observe the new purchases from the store, and it will not sync any purchase \n" +
        "automatically. Call syncPurchases whenever a new transaction is completed so the \n" +
        "receipt is sent to RevenueCat’s backend. Consumables disappear from the receipt \n" +
        "after the transaction is finished, so make sure purchases are synced before \n" +
        "finishing any consumable transaction, otherwise RevenueCat won’t register the \n" +
        "purchase."
    const val INSTANCE_ALREADY_EXISTS = "Purchases instance already set. " +
        "Did you mean to configure two Purchases objects?"
    const val INSTANCE_ALREADY_EXISTS_WITH_SAME_CONFIG = "Purchases instance already set with the same " +
        "configuration. Ignoring duplicate call."
    const val IGNORING_INVALID_ADDITIONAL_HEADER = "Ignoring additional header '%s'. Its name must be an HTTP " +
        "token, and its value can only contain visible ASCII characters, spaces and tabs."
    const val IGNORING_DUPLICATE_ADDITIONAL_HEADER = "Ignoring additional header '%s'. Another additional header " +
        "has the same name with different letter case."
}
