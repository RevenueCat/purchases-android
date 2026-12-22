package com.revenuecat.purchases.common

import com.revenuecat.purchases.InternalRevenueCatAPI
import dev.drewhamilton.poko.Poko

/**
 * @property additionalHeaders Sent with every request to RevenueCat. Headers that the SDK sets take precedence
 * regardless of case. Headers with an invalid name or value, or whose name appears more than once regardless of
 * case, are ignored.
 */
@Poko
public class PlatformInfo @InternalRevenueCatAPI constructor(
    public val flavor: String,
    public val version: String?,
    internal val additionalHeaders: Map<String, String>,
) {
    @Suppress("ForbiddenPublicConstructor")
    @OptIn(InternalRevenueCatAPI::class)
    public constructor(flavor: String, version: String?) : this(flavor, version, emptyMap())
}
