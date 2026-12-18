package com.revenuecat.purchases.strings

internal object AttributionStrings {
    const val RESERVED_ATTRIBUTE = "RevenueCat reserves the '$' prefix used in '%s'. " +
        "Use the dedicated SDK setter when available or choose a custom key without the prefix. " +
        "Using setAttributes for reserved keys can prevent integrations from working."
    const val ATTRIBUTES_SYNC_ERROR = "Error when syncing subscriber attributes. App User ID: %s, Error: %s"
    const val ATTRIBUTES_SYNC_SUCCESS = "Subscriber attributes synced successfully for App User ID: %s"
    const val DELETING_ATTRIBUTES = "Deleting subscriber attributes for %s from cache"
    const val DELETING_ATTRIBUTES_OTHER_USERS = "Deleting old synced subscriber attributes that don't belong to %s"
    const val COPYING_ATTRIBUTES_FROM_TO_USER = "Copying unsynced subscriber attributes from user %s to user %s"
    const val GOOGLE_PLAY_SERVICES_NOT_INSTALLED_FETCHING_ADVERTISING_IDENTIFIER = "GooglePlayServices is not " +
        "installed. Couldn't get advertising identifier. Message: %s"
    const val GOOGLE_PLAY_ADVERTISING_ID_NOT_AVAILABLE = "Google Advertising ID is all zeros, ignoring. " +
        "Make sure you've added the 'com.google.android.gms.permission.AD_ID' permission in your AndroidManifest file."
    const val GOOGLE_PLAY_SERVICES_REPAIRABLE_EXCEPTION_WHEN_FETCHING_ADVERTISING_IDENTIFIER =
        "GooglePlayServicesRepairableException when getting advertising identifier. Message: %s"
    const val ILLEGAL_ARGUMENT_WHEN_FETCHING_ADVERTISING_IDENTIFIER =
        "IllegalArgumentException when getting advertising identifier. Message: %s"
    const val IO_EXCEPTION_WHEN_FETCHING_ADVERTISING_IDENTIFIER = "IOException when getting advertising " +
        "identifier. Message: %s"
    const val NULL_EXCEPTION_WHEN_FETCHING_ADVERTISING_IDENTIFIER = "NullPointerException when getting advertising " +
        "identifier. Message: %s"
    const val NO_SUCH_METHOD_WHEN_FETCHING_ADVERTISING_IDENTIFIER = "NoSuchMethodError when getting advertising " +
        "identifier. com.google.android.gms.ads library is not available."
    const val MARKING_ATTRIBUTES_SYNCED = "Marking the following attributes as synced for App User ID: %s"
    const val METHOD_CALLED = "%s called"
    const val NO_SUBSCRIBER_ATTRIBUTES_TO_SYNCHRONIZE = "No subscriber attributes to synchronize."
    const val SUBSCRIBER_ATTRIBUTES_ERROR = "There were some subscriber attributes errors: %s"
    const val TIMEOUT_EXCEPTION_WHEN_FETCHING_ADVERTISING_IDENTIFIER = "TimeoutException when getting advertising " +
        "identifier. Message: %s"
    const val UNSYNCED_ATTRIBUTES_COUNT = "Found %d unsynced attributes for App User ID: %s"
    const val REMOTE_ATTRIBUTES_UNREADABLE = "The subscriber attributes in CustomerInfo couldn't be read, " +
        "so the cached ones were left as they are."
    const val REMOTE_ATTRIBUTE_ENTRIES_UNREADABLE = "Some subscriber attributes in CustomerInfo couldn't be read, " +
        "so their cached values were left as they are: %s"
    const val MERGING_REMOTE_ATTRIBUTES_FAILED = "Couldn't merge the subscriber attributes in CustomerInfo into the " +
        "cache for App User ID: %s"
    const val READING_ATTRIBUTES_FAILED = "Couldn't read the cached subscriber attributes for App User ID: %s"
    const val AMAZON_COULD_NOT_GET_ADID = "Couldn't get Amazon advertising identifier. Message: %s"
}
