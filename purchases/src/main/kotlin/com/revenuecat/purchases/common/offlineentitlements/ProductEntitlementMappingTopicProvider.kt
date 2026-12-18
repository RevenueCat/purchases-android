package com.revenuecat.purchases.common.offlineentitlements

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.readConsistent
import com.revenuecat.purchases.common.warnLog
import org.json.JSONException
import org.json.JSONObject

@OptIn(InternalRevenueCatAPI::class)
internal data class ProductEntitlementMappingSnapshot(
    val mapping: ProductEntitlementMapping,
    val configGeneration: Int,
)

/** Decodes the `product_entitlement_mapping.default` remote-config blob. */
@OptIn(InternalRevenueCatAPI::class)
internal class ProductEntitlementMappingTopicProvider(
    private val manager: RemoteConfigManager,
) {
    suspend fun getProductEntitlementMapping(): ProductEntitlementMappingSnapshot? {
        // Avoid reading a stale committed mapping while a newer Remote Config refresh is in flight.
        manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
            ?: manager.topic(RemoteConfigTopic.ProductEntitlementMapping)
            ?: return null
        return manager.readConsistent(what = { "the product entitlement mapping topic" }) { generation ->
            var foundBlob = false
            val snapshot = manager.blobData(RemoteConfigTopic.ProductEntitlementMapping, ITEM_KEY) { bytes ->
                foundBlob = true
                try {
                    ProductEntitlementMappingSnapshot(
                        ProductEntitlementMapping.fromJson(JSONObject(bytes.decodeToString())),
                        generation,
                    )
                } catch (e: JSONException) {
                    warnLog {
                        "Failed decoding product entitlement mapping from Remote Config: ${e.message}"
                    }
                    null
                }
            }
            if (!foundBlob) {
                debugLog { "Product entitlement mapping not found in Remote Config." }
            }
            snapshot
        }
    }

    fun isCurrent(snapshot: ProductEntitlementMappingSnapshot): Boolean =
        manager.configGeneration == snapshot.configGeneration

    private companion object {
        private const val ITEM_KEY = "default"
    }
}
