package com.revenuecat.purchases.integration.offlineentitlements

import com.revenuecat.purchases.CustomerInfoOriginalSource
import com.revenuecat.purchases.ForceServerErrorStrategy
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.networking.RCHTTPStatusCodes
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.helpers.mockQueryProductDetails
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.Before
import org.junit.Test
import java.net.URL

abstract class BaseOfflineEntitlementsFreshInstallNoPurchasesTest : BaseOfflineEntitlementsIntegrationTest() {

    override var forceServerErrorsStrategy: ForceServerErrorStrategy? = ForceServerErrorStrategy.failAll

    @Before
    fun setUp() {
        clearRemoteConfigCache()
        ensureBlockFinishes { latch ->
            setUpTest {
                latch.countDown()
            }
        }
    }

    @Test
    fun doesNotEnterOfflineEntitlementsModeIfNoProductEntitlementMappingAvailable() {
        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = {
                    assertThat(it.code).isEqualTo(PurchasesErrorCode.UnknownBackendError)
                    latch.countDown()
                },
                onSuccess = {
                    fail("Expected error")
                },
            )
        }
    }
}

abstract class BaseOfflineEntitlementsFreshInstallInitialPurchasesTest : BaseOfflineEntitlementsIntegrationTest() {

    override val initialActivePurchasesToUse get() = initialActivePurchases
    override var forceServerErrorsStrategy: ForceServerErrorStrategy? = null

    @Test
    fun entersOfflineEntitlementsModeUsingProductEntitlementMappingFromRemoteConfig() {
        configureTest(
            ForceServerErrorStrategy { _, endpoint ->
                endpoint !is Endpoint.GetRemoteConfig && endpoint !is Endpoint.GetRemoteConfigFallback
            },
        )

        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = {
                    fail("Expected success but got error: $it")
                },
                onSuccess = { customerInfo ->
                    assertCustomerInfoHasExpectedPurchaseData(customerInfo)
                    assertThat(customerInfo.originalSource).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                    assertThat(customerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
            )
        }
    }

    @Test
    fun doesNotEnterOfflineEntitlementsModeIfRemoteConfigIsUnavailable() {
        configureTest(ForceServerErrorStrategy.failAll)

        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = {
                    assertThat(it.code).isEqualTo(PurchasesErrorCode.UnknownBackendError)
                    latch.countDown()
                },
                onSuccess = {
                    fail("Expected error")
                },
            )
        }
    }

    @Test
    fun doesNotEnterOfflineEntitlementsModeIfRemoteConfigHasNoProductEntitlementMapping() {
        val remoteConfigFake = RemoteConfigWithoutProductEntitlementMappingFake()
        configureTest(remoteConfigFake)
        assertThat(remoteConfigFake.didReturnFallbackConfig).isTrue()

        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = {
                    assertThat(it.code).isEqualTo(PurchasesErrorCode.UnknownBackendError)
                    latch.countDown()
                },
                onSuccess = {
                    fail("Expected error")
                },
            )
        }
    }

    private fun configureTest(serverErrorStrategy: ForceServerErrorStrategy) {
        forceServerErrorsStrategy = serverErrorStrategy
        clearRemoteConfigCache()
        ensureBlockFinishes { latch ->
            setUpTest {
                mockBillingAbstract.mockQueryProductDetails()
                waitForProductEntitlementMappingToUpdate {
                    latch.countDown()
                }
            }
        }
    }

    private class RemoteConfigWithoutProductEntitlementMappingFake : ForceServerErrorStrategy {
        var didReturnFallbackConfig = false
            private set

        override fun shouldForceServerError(baseURL: URL, endpoint: Endpoint): Boolean =
            endpoint !is Endpoint.GetRemoteConfigFallback

        override fun fakeResponseWithoutPerformingRequest(baseURL: URL, endpoint: Endpoint): HTTPResult? {
            if (endpoint !is Endpoint.GetRemoteConfigFallback) return null
            didReturnFallbackConfig = true
            return HTTPResult(
                responseCode = RCHTTPStatusCodes.SUCCESS,
                payload = """
                    {
                      "domain": "app",
                      "manifest": "v1.test.",
                      "active_topics": [],
                      "topics": {}
                    }
                """.trimIndent(),
                origin = HTTPResult.Origin.BACKEND,
                requestDate = null,
                verificationResult = SignatureVerificationResult.NotRequested,
                isLoadShedderResponse = false,
                isFallbackURL = false,
            )
        }
    }
}
