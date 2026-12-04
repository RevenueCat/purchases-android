//  Purchases
//
//  Copyright © 2019 RevenueCat, Inc. All rights reserved.
//

package com.revenuecat.purchases

import android.net.Uri
import android.os.Parcelable
import com.revenuecat.purchases.common.CustomerInfoFactory
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.identity.IdentitySource
import com.revenuecat.purchases.models.RawDataContainer
import com.revenuecat.purchases.models.Transaction
import com.revenuecat.purchases.utils.DateHelper
import com.revenuecat.purchases.utils.JSONObjectParceler
import dev.drewhamilton.poko.Poko
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler
import org.json.JSONObject
import java.util.Date

/**
 * Internal enum representing the original source of CustomerInfo.
 */
internal enum class CustomerInfoOriginalSource {
    MAIN,
    LOAD_SHEDDER,
    OFFLINE_ENTITLEMENTS,
    ;

    companion object {
        val DEFAULT = MAIN

        fun fromString(originalSourceString: String?): CustomerInfoOriginalSource {
            return if (originalSourceString != null) {
                try {
                    CustomerInfoOriginalSource.valueOf(originalSourceString)
                } catch (e: IllegalArgumentException) {
                    errorLog(e) { "Invalid CustomerInfo original source deserializing from cache" }
                    DEFAULT
                }
            } else {
                DEFAULT
            }
        }
    }
}

/**
 * Class containing all information regarding the customer
 * @property entitlements Entitlements attached to this customer info
 * @property allExpirationDatesByProduct Map of productIds to expiration dates
 * For Google subscriptions, productIds are subscriptionId:basePlanId
 * For Amazon subscriptions, productsIds are termSkus
 * @property allPurchaseDatesByProduct Map of productIds to purchase dates
 * For Google subscriptions, productIds are subscriptionId:basePlanId
 * For Google and Amazon INAPPs, productsIds are simply productId.
 * For Amazon subscriptions, productsIds are termSkus
 * @property requestDate Date when this info was requested
 * @property firstSeen The date this user was first seen in RevenueCat.
 * @property originalAppUserId The original App User Id recorded for this user.
 * @property managementURL URL to manage the active subscription of the user. If this user has an active iOS
 * subscription, this will point to the App Store, if the user has an active Play Store subscription
 * it will point there. If there are no active subscriptions it will be null.
 * If there are multiple for different platforms, it will point to the Play Store
 * @property originalPurchaseDate the purchase date for the version of the application when the user bought the app.
 * Use this for grandfathering users when migrating to subscriptions. This can be null, see -Purchases.restorePurchases
 */
@Parcelize
@TypeParceler<JSONObject, JSONObjectParceler>()
@Poko
@Suppress("TooManyFunctions")
public class CustomerInfo internal constructor(
    public val entitlements: EntitlementInfos,
    public val allExpirationDatesByProduct: Map<String, Date?>,
    public val allPurchaseDatesByProduct: Map<String, Date?>,
    public val requestDate: Date,
    public val schemaVersion: Int,
    public val firstSeen: Date,
    public val originalAppUserId: String,
    public val managementURL: Uri?,
    public val originalPurchaseDate: Date?,
    private val jsonObject: JSONObject,
    internal val originalSource: CustomerInfoOriginalSource = CustomerInfoOriginalSource.DEFAULT,
    internal val loadedFromCache: Boolean = false,
    internal val unsyncedProductIdentifiers: Set<String> = emptySet(),
) : Parcelable, RawDataContainer<JSONObject> {

    public constructor(
        entitlements: EntitlementInfos,
        allExpirationDatesByProduct: Map<String, Date?>,
        allPurchaseDatesByProduct: Map<String, Date?>,
        requestDate: Date,
        schemaVersion: Int,
        firstSeen: Date,
        originalAppUserId: String,
        managementURL: Uri?,
        originalPurchaseDate: Date?,
        jsonObject: JSONObject,
    ) : this(
        entitlements = entitlements,
        allExpirationDatesByProduct = allExpirationDatesByProduct,
        allPurchaseDatesByProduct = allPurchaseDatesByProduct,
        requestDate = requestDate,
        schemaVersion = schemaVersion,
        firstSeen = firstSeen,
        originalAppUserId = originalAppUserId,
        managementURL = managementURL,
        originalPurchaseDate = originalPurchaseDate,
        jsonObject = jsonObject,
        originalSource = CustomerInfoOriginalSource.DEFAULT,
        loadedFromCache = true,
    )

    /** Returns a copy for checkpoint delivery with detached, unmodifiable entitlement maps. */
    @InternalRevenueCatAPI
    public fun snapshotForCheckpointResult(): CustomerInfo = CustomerInfo(
        entitlements = entitlements.immutableSnapshot(),
        allExpirationDatesByProduct = allExpirationDatesByProduct,
        allPurchaseDatesByProduct = allPurchaseDatesByProduct,
        requestDate = requestDate,
        schemaVersion = schemaVersion,
        firstSeen = firstSeen,
        originalAppUserId = originalAppUserId,
        managementURL = managementURL,
        originalPurchaseDate = originalPurchaseDate,
        jsonObject = jsonObject,
        originalSource = originalSource,
        loadedFromCache = loadedFromCache,
        unsyncedProductIdentifiers = unsyncedProductIdentifiers,
    )

    /**
     * @return Set of active subscription productIds
     *
     * For Google subscriptions, productIds will be subscriptionId:basePlanId
     * For Amazon subscriptions, productIds will be termSku
     */
    @IgnoredOnParcel
    public val activeSubscriptions: Set<String> by lazy {
        activeIdentifiers(allExpirationDatesByProduct)
    }

    /**
     * @return Set of purchased skus, active and inactive
     */
    @IgnoredOnParcel
    @Deprecated(
        "Use allPurchasedProductIds instead",
        ReplaceWith("allPurchasedProductIds"),
    )
    public val allPurchasedSkus: Set<String> by lazy {
        this.nonSubscriptionTransactions.map { it.productIdentifier }.toSet() + allExpirationDatesByProduct.keys
    }

    /**
     * @return Set of purchased productIds, active and inactive
     *
     * For Google subscriptions, productIds are subscriptionId:basePlanId
     * For Google and Amazon INAPPs, productsIds are simply productId.
     * For Amazon subscriptions, productsIds are termSkus
     */
    @IgnoredOnParcel
    public val allPurchasedProductIds: Set<String> by lazy {
        this.nonSubscriptionTransactions.map { it.productIdentifier }.toSet() + allExpirationDatesByProduct.keys
    }

    /**
     * @return The latest expiration date of all purchased productIds
     */
    @IgnoredOnParcel
    public val latestExpirationDate: Date? by lazy {
        allExpirationDatesByProduct.values.sortedBy { it }.takeUnless { it.isEmpty() }?.last()
    }

    /**
     * @return List of all non subscription transactions. Use this to fetch the history of
     * non-subscription purchases
     */
    @IgnoredOnParcel
    public val nonSubscriptionTransactions: List<Transaction> by lazy {
        val nonSubscriptionTransactionList = mutableListOf<Transaction>()
        val nonSubscriptions = subscriberJSONObject.getJSONObject("non_subscriptions")
        nonSubscriptions.keys().forEach { productId ->
            val arrayOfNonSubscriptions = nonSubscriptions.getJSONArray(productId)
            for (i in 0 until arrayOfNonSubscriptions.length()) {
                val transactionJSONObject = arrayOfNonSubscriptions.getJSONObject(i)
                val transaction =
                    Transaction(productId, transactionJSONObject)
                nonSubscriptionTransactionList.add(transaction)
            }
        }
        nonSubscriptionTransactionList.sortedBy { it.purchaseDate }
    }

    @IgnoredOnParcel
    public val subscriptionsByProductIdentifier: Map<String, SubscriptionInfo> by lazy {
        CustomerInfoFactory.parseSubscriptionInfos(subscriberJSONObject, requestDate)
    }

    /**
     * Get the expiration date for a given sku
     * @param sku Sku for which to retrieve expiration date
     * @return Expiration date for given sku
     */
    @Deprecated(
        "Use getExpirationDateForProductId instead",
        ReplaceWith("getExpirationDateForProductId"),
    )
    public fun getExpirationDateForSku(sku: String): Date? {
        return allExpirationDatesByProduct[sku]
    }

    /**
     * Get the expiration date for a given productId
     * @param productId productId for which to retrieve expiration date
     * For Google subscriptions, productIds are subscriptionId:basePlanId
     *
     * For Amazon subscriptions, productsIds are termSkus
     * @return Expiration date for given productId
     */
    public fun getExpirationDateForProductId(productId: String): Date? {
        return allExpirationDatesByProduct[productId]
    }

    /**
     * Get the latest purchase or renewal date for given sku
     * @param sku Sku for which to retrieve expiration date
     * @return Purchase date for given sku
     */
    @Deprecated(
        "Use getPurchaseDateForProductId instead",
        ReplaceWith("getPurchaseDateForProductId"),
    )
    public fun getPurchaseDateForSku(sku: String): Date? {
        return allPurchaseDatesByProduct[sku]
    }

    /**
     * Get the latest purchase or renewal date for given productId
     * @param productId productId for which to retrieve expiration date
     * For Google subscriptions, productIds are subscriptionId:basePlanId
     * For Google and Amazon INAPPs, productsIds are simply productId.
     * For Amazon subscriptions, productsIds are termSkus
     * @return Purchase date for given productId
     */
    public fun getPurchaseDateForProductId(productId: String): Date? {
        return allPurchaseDatesByProduct[productId]
    }

    /**
     * Get the expiration date for a given entitlement identifier.
     * @param entitlement Entitlement for which to return expiration date
     * @return Expiration date for a given entitlement
     */
    public fun getExpirationDateForEntitlement(entitlement: String): Date? {
        return entitlements.all[entitlement]?.expirationDate
    }

    /**
     * Get the latest purchase or renewal date for a given entitlement identifier.
     * @param entitlement Entitlement for which to return purchase date
     * @return Purchase date for given entitlement
     */
    public fun getPurchaseDateForEntitlement(entitlement: String): Date? {
        return entitlements.all[entitlement]?.latestPurchaseDate
    }

    @IgnoredOnParcel
    override val rawData: JSONObject
        get() = jsonObject

    private fun activeIdentifiers(expirations: Map<String, Date?>): Set<String> {
        return expirations.filter { (productId, expirationDate) ->
            val store = subscriptionStoresByProduct[productId] ?: Store.UNKNOWN_STORE
            DateHelper.isDateActive(expirationDate, requestDate, store).isActive
        }.keys
    }

    @IgnoredOnParcel
    private val subscriberJSONObject = jsonObject.getJSONObject("subscriber")

    @IgnoredOnParcel
    private val subscriptionStoresByProduct: Map<String, Store> by lazy {
        CustomerInfoFactory.parseSubscriptionStores(subscriberJSONObject)
    }

    // IAM responses carry the user's `amr`; true only when it's non-empty and every entry is anonymous.
    @OptIn(InternalRevenueCatAPI::class)
    internal val allIdentitiesAreAnonymous: Boolean
        get() {
            val amr = jsonObject.optJSONObject("user")?.optJSONArray("amr") ?: return false
            return amr.length() > 0 &&
                (0 until amr.length()).all { amr.optString(it) == IdentitySource.ANONYMOUS.rawValue }
        }

    /**
     * @hide
     */
    override fun toString(): String =
        "<CustomerInfo\n " +
            "latestExpirationDate: $latestExpirationDate\n" +
            "activeSubscriptions:  ${activeSubscriptions.map {
                it to mapOf("expiresDate" to getExpirationDateForProductId(it))
            }.toMap()},\n" +
            "activeEntitlements: ${entitlements.active.map { it.toString() }},\n" +
            "entitlements: ${entitlements.all.map { it.toString() }},\n" +
            "nonSubscriptionTransactions: $nonSubscriptionTransactions,\n" +
            "requestDate: $requestDate\n>"

    override fun equals(other: Any?): Boolean = other is CustomerInfo && ComparableData(this) == ComparableData(other)
    override fun hashCode(): Int = ComparableData(this).hashCode()
}

/**
 * Contains fields to be used for equality, which ignores requestDate and jsonObject.
 * requestDate is excluded so that two CustomerInfo objects that are otherwise identical
 * won't be considered different if they were refreshed at a different point in time
 * jsonObject is excluded because we're already using the parsed fields for comparisons.
 */
private data class ComparableData(
    val entitlements: EntitlementInfos,
    val allExpirationDatesByProduct: Map<String, Date?>,
    val allPurchaseDatesByProduct: Map<String, Date?>,
    val schemaVersion: Int,
    val firstSeen: Date,
    val originalAppUserId: String,
    val originalPurchaseDate: Date?,
) {
    constructor(
        customerInfo: CustomerInfo,
    ) : this(
        entitlements = customerInfo.entitlements,
        allExpirationDatesByProduct = customerInfo.allExpirationDatesByProduct,
        allPurchaseDatesByProduct = customerInfo.allPurchaseDatesByProduct,
        schemaVersion = customerInfo.schemaVersion,
        firstSeen = customerInfo.firstSeen,
        originalAppUserId = customerInfo.originalAppUserId,
        originalPurchaseDate = customerInfo.originalPurchaseDate,
        // Note: originalSource and loadedFromCache are excluded from equality comparison as they are metadata
    )
}
