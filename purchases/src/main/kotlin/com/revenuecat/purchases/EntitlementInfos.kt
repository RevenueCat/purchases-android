package com.revenuecat.purchases

import android.os.Parcelable
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import java.util.Collections

/**
 * This class contains all the entitlements associated to the user.
 * @property all Map of all EntitlementInfo [EntitlementInfo] objects (active and inactive) keyed by
 * entitlement identifier.
 * @property verification If entitlement verification was enabled, the result of that verification.
 * If not, [VerificationResult.NOT_REQUESTED]
 */
@Parcelize
@Suppress("PROPERTY_WONT_BE_SERIALIZED")
public class EntitlementInfos private constructor(
    public val all: Map<String, EntitlementInfo>,
    public val verification: VerificationResult,
    @IgnoredOnParcel private val activeSnapshot: Map<String, EntitlementInfo>? = null,
) : Parcelable {

    @Suppress("ForbiddenPublicConstructor")
    public constructor(all: Map<String, EntitlementInfo>, verification: VerificationResult) :
        this(all, verification, null)

    @Deprecated(
        "Use the constructor with the verification parameter",
        ReplaceWith("EntitlementInfos(all, verification)"),
    )
    public constructor(
        all: Map<String, EntitlementInfo>,
    ) : this(all, VerificationResult.NOT_REQUESTED)

    /**
     * Dictionary of active [EntitlementInfo] objects keyed by entitlement identifier.
     */
    public val active: Map<String, EntitlementInfo> = activeSnapshot ?: all.filter { it.value.isActive }

    internal fun immutableSnapshot(): EntitlementInfos = EntitlementInfos(
        all = Collections.unmodifiableMap(LinkedHashMap(all)),
        verification = verification,
        activeSnapshot = Collections.unmodifiableMap(LinkedHashMap(active)),
    )

    /**
     * Retrieves a specific entitlementInfo by its entitlement identifier. It's equivalent to
     * accessing the `all` map by entitlement identifier.
     */
    public operator fun get(s: String): EntitlementInfo? = all[s]

    /** @suppress */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as EntitlementInfos

        if (all != other.all) return false
        if (active != other.active) return false
        if (verification != other.verification) return false

        return true
    }

    override fun hashCode(): Int {
        var result = all.hashCode()
        result = 31 * result + active.hashCode()
        return result
    }
}
