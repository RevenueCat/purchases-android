package com.revenuecat.purchases.integration.offlineentitlements

import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.Constants
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.CustomerInfoOriginalSource
import com.revenuecat.purchases.ForceServerErrorStrategy
import com.revenuecat.purchases.MainActivity
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.localrules.CustomerInfoDimensionProvider.Companion.KEY_IS_SYNCED
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.sha1
import com.revenuecat.purchases.configureSdk
import com.revenuecat.purchases.factories.StoreProductFactory
import com.revenuecat.purchases.factories.StoreTransactionFactory
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.helpers.mockQueryProductDetails
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.resetSingleton
import com.revenuecat.purchases.restorePurchasesWith
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.Before
import org.junit.Test

abstract class BaseOfflineEntitlementsWithInitialRequestsCompletedIntegrationTest :
    BaseOfflineEntitlementsIntegrationTest() {

    @Before
    fun setUp() {
        ensureBlockFinishes { latch ->
            setUpTestWaitingForInitialRequests {
                latch.countDown()
            }
        }
    }

    // region helpers

    private fun setUpTestWaitingForInitialRequests(
        postSetupTestCallback: (MainActivity) -> Unit = {},
    ) {
        setUpTest {
            mockBillingAbstract.mockQueryProductDetails()

            waitForInitialRequestsToEnd {
                postSetupTestCallback(it)
            }
        }
    }

    private fun waitForInitialRequestsToEnd(completion: () -> Unit) {
        waitForProductEntitlementMappingToUpdate {
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = { customerInfoError ->
                    fail("Expected to succeed getting customer info. Got $customerInfoError")
                },
                onSuccess = {
                    completion()
                },
            )
        }
    }

    // endregion helpers
}

abstract class BaseOfflineEntitlementsWithInitialRequestsAndInitialPurchasesTest :
    BaseOfflineEntitlementsWithInitialRequestsCompletedIntegrationTest() {

    override val initialActivePurchasesToUse: Map<String, StoreTransaction> get() = initialActivePurchases

    @Test
    fun entersOfflineEntitlementsModeAfterSdkRestartUsingCachedProductEntitlementMapping() {
        Purchases.sharedInstance.invalidateCustomerInfoCache()
        simulateSdkRestart(
            activity,
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll,
            initialActivePurchases = initialActivePurchases,
        )

        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.getCustomerInfoWith(
                fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
                onError = {
                    fail("Expected success but got error: $it")
                },
                onSuccess = { customerInfo ->
                    assertCustomerInfoHasExpectedPurchaseData(customerInfo)
                    assertThat(customerInfo.originalSource)
                        .isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                    assertThat(customerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
            )
        }
    }

    @Test
    fun entersOfflineEntitlementsModeIfNoCachedCustomerInfoAndPostingPendingPurchasesReturns500() {
        ensureBlockFinishes { latch ->
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll

            Purchases.sharedInstance.invalidateCustomerInfoCache()

            Purchases.sharedInstance.getCustomerInfoWith(
                fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
                onError = {
                    fail("Expected success but got error: $it")
                },
                onSuccess = { receivedCustomerInfo ->
                    assertCustomerInfoHasExpectedPurchaseData(receivedCustomerInfo)
                    assertThat(
                        receivedCustomerInfo.originalSource,
                    ).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                    assertThat(receivedCustomerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
            )
        }
    }

    @Test
    fun entersOfflineEntitlementsModeIfCachedCustomerInfoAndPostingPendingPurchasesReturns500() {
        ensureBlockFinishes { latch ->
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll

            Purchases.sharedInstance.getCustomerInfoWith(
                fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
                onError = {
                    fail("Expected success but got error: $it")
                },
                onSuccess = { receivedCustomerInfo ->
                    assertCustomerInfoHasExpectedPurchaseData(receivedCustomerInfo)
                    assertThat(
                        receivedCustomerInfo.originalSource,
                    ).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                    assertThat(receivedCustomerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
            )
        }
    }
}

abstract class BaseOfflineEntitlementsWithInitialRequestsAndNoInitialPurchasesTest :
    BaseOfflineEntitlementsWithInitialRequestsCompletedIntegrationTest() {

    @Test
    fun doesNotEnterOfflineEntitlementsModeIfCachedCustomerInfoAndCustomerInfoRequestReturns500() {
        // It would fail in load shedder, since it fails to try to cache an initial CustomerInfo
        // without making a purchase
        confirmProductionBackendEnvironment()

        ensureBlockFinishes { latch ->
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll

            Purchases.sharedInstance.getCustomerInfoWith(
                fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
                onError = {
                    assertThat(it.code).isEqualTo(PurchasesErrorCode.UnknownBackendError)
                    Purchases.sharedInstance.getCustomerInfoWith(
                        fetchPolicy = CacheFetchPolicy.CACHE_ONLY,
                        onError = {
                            fail("Expected success but got error: $it")
                        },
                        onSuccess = {
                            assertCustomerInfoDoesNotHavePurchaseData(it)
                            assertThat(it.originalSource).isEqualTo(CustomerInfoOriginalSource.MAIN)
                            assertThat(it.loadedFromCache).isTrue
                            latch.countDown()
                        },
                    )
                },
                onSuccess = {
                    fail("Expected error but got success: $it")
                },
            )
        }
    }

    @Test
    fun purchaseWhileBackendIsDownUsesProductEntitlementMappingFetchedFromRemoteConfig() {
        val storeProduct = StoreProductFactory.createGoogleStoreProduct()

        ensureBlockFinishes { latch ->
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll

            val receivedCustomerInfosInListener = mutableListOf<CustomerInfo>()
            Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener {
                receivedCustomerInfosInListener.add(it)
            }
            mockPurchaseResult()
            mockBillingAbstract.mockQueryProductDetails(queryProductDetailsSubsReturn = listOf(storeProduct))
            Purchases.sharedInstance.purchaseWith(
                PurchaseParams.Builder(activity, storeProduct).build(),
                onError = { error, _ ->
                    fail("Expected success but got error: $error")
                },
                onSuccess = { _, customerInfo ->
                    assertCustomerInfoHasExpectedPurchaseData(customerInfo)
                    assertThat(receivedCustomerInfosInListener).hasSize(2)
                    assertCustomerInfoDoesNotHavePurchaseData(receivedCustomerInfosInListener.first())
                    assertCustomerInfoHasExpectedPurchaseData(receivedCustomerInfosInListener.last())
                    assertAcknowledgePurchaseDidNotHappen()
                    assertThat(customerInfo.originalSource).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                    assertThat(customerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
            )
        }
    }

    @Test
    fun doesNotEnterOfflineEntitlementsModeIfPurchasesConsumable() {
        val inAppProduct = StoreProductFactory.createGoogleStoreProduct(type = ProductType.INAPP)
        val inAppTransaction = StoreTransactionFactory.createStoreTransaction(
            skus = listOf(inAppProduct.id),
            type = ProductType.INAPP,
        )

        ensureBlockFinishes { latch ->
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll

            mockPurchaseResult(activePurchases = mapOf(inAppTransaction.purchaseToken.sha1() to inAppTransaction))
            mockBillingAbstract.mockQueryProductDetails(
                queryProductDetailsSubsReturn = emptyList(),
                queryProductDetailsInAppReturn = listOf(inAppProduct),
            )
            Purchases.sharedInstance.purchaseWith(
                PurchaseParams.Builder(activity, inAppProduct).build(),
                onError = { error, _ ->
                    assertThat(error.code).isEqualTo(PurchasesErrorCode.UnknownBackendError)
                    latch.countDown()
                },
                onSuccess = { _, _ ->
                    fail("Expected error")
                },
            )
        }
    }

    @Test
    fun gettingCustomerInfoWhileInOfflineEntitlementsModeReturnsOfflineCustomerInfo() {
        val storeProduct = StoreProductFactory.createGoogleStoreProduct()

        ensureBlockFinishes { latch ->
            forceServerErrorsStrategy = ForceServerErrorStrategy.failAll

            mockPurchaseResult()
            mockBillingAbstract.mockQueryProductDetails(queryProductDetailsSubsReturn = listOf(storeProduct))
            Purchases.sharedInstance.purchaseWith(
                PurchaseParams.Builder(activity, storeProduct).build(),
                onError = { error, _ ->
                    fail("Expected success but got error: $error")
                },
                onSuccess = { _, customerInfo ->
                    assertCustomerInfoHasExpectedPurchaseData(customerInfo)
                    assertAcknowledgePurchaseDidNotHappen()
                    assertThat(customerInfo.originalSource).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                    assertThat(customerInfo.loadedFromCache).isFalse

                    Purchases.sharedInstance.getCustomerInfoWith(
                        onError = {
                            fail("Expected success but got error: $it")
                        },
                        onSuccess = {
                            assertCustomerInfoHasExpectedPurchaseData(it)
                            assertThat(
                                customerInfo.originalSource,
                            ).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
                            assertThat(customerInfo.loadedFromCache).isFalse
                            latch.countDown()
                        },
                    )
                },
            )
        }
    }

    @Test
    fun sendsOfflinePurchasesAfterForegroundingApp() {
        purchaseInOfflineEntitlementsMode()

        forceServerErrorsStrategy = ForceServerErrorStrategy.doNotFail
        mockActivePurchases(initialActivePurchases)
        onActivityReady { Purchases.sharedInstance.onAppForegrounded() }

        assertAcknowledgePurchaseDidHappen()
    }

    @Test
    fun localRulesReportSyncedAndUnsyncedPurchases() {
        val productId = Constants.productIdToPurchase

        val offlineCustomerInfo = purchaseInOfflineEntitlementsMode()
        assertThat(offlineCustomerInfo.unsyncedProductIdentifiers).containsExactly(productId)
        assertThat(localRulesPurchases(offlineCustomerInfo)[productId]?.get(KEY_IS_SYNCED))
            .isEqualTo(RulesDimensionValue.BoolValue(false))

        forceServerErrorsStrategy = ForceServerErrorStrategy.doNotFail
        val onlineCustomerInfo = restorePurchases()

        assertAcknowledgePurchaseDidHappen()
        assertThat(onlineCustomerInfo.originalSource).isEqualTo(expectedCustomerInfoOriginalSource)
        assertThat(onlineCustomerInfo.loadedFromCache).isFalse
        assertThat(onlineCustomerInfo.unsyncedProductIdentifiers).isEmpty()
        if (entitlementsToVerify.isNotEmpty()) {
            val onlinePurchases = localRulesPurchases(onlineCustomerInfo).values
            assertThat(onlinePurchases).isNotEmpty
            assertThat(onlinePurchases.map { it[KEY_IS_SYNCED] })
                .containsOnly(RulesDimensionValue.BoolValue(true))
        }
    }

    @Test
    fun sendsOfflinePurchasesAfterRestartingApp() {
        purchaseInOfflineEntitlementsMode()

        onActivityReady {
            Purchases.resetSingleton()
            mockActivePurchases(initialActivePurchases)
            Purchases.configureSdk(it, testUserId, mockBillingAbstract, forceServerErrorStrategy = null)
        }

        assertAcknowledgePurchaseDidHappen()
    }

    @Test
    fun recoversFromOfflineEntitlementsModeIfRestoreSucceeds() {
        purchaseInOfflineEntitlementsMode()

        forceServerErrorsStrategy = ForceServerErrorStrategy.doNotFail
        val customerInfo = restorePurchases()

        assertThat(customerInfo.entitlements.active.keys).containsExactlyInAnyOrderElementsOf(entitlementsToVerify)
        assertAcknowledgePurchaseDidHappen()
        assertThat(customerInfo.originalSource).isEqualTo(expectedCustomerInfoOriginalSource)
        assertThat(customerInfo.loadedFromCache).isFalse
    }

    // region helpers

    // Callbacks run on the main thread: they only hand the result over, and all assertions run on the test
    // thread, so a failure fails this test instead of crashing the instrumentation process.
    private fun purchaseInOfflineEntitlementsMode(): CustomerInfo {
        val storeProduct = StoreProductFactory.createGoogleStoreProduct()
        forceServerErrorsStrategy = ForceServerErrorStrategy.failAll
        mockPurchaseResult()
        mockBillingAbstract.mockQueryProductDetails(queryProductDetailsSubsReturn = listOf(storeProduct))

        var receivedCustomerInfo: CustomerInfo? = null
        var receivedError: PurchasesError? = null
        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.purchaseWith(
                PurchaseParams.Builder(activity, storeProduct).build(),
                onError = { error, _ ->
                    receivedError = error
                    latch.countDown()
                },
                onSuccess = { _, customerInfo ->
                    receivedCustomerInfo = customerInfo
                    latch.countDown()
                },
            )
        }
        receivedError?.let { fail<Unit>("Expected success but got error: $it") }
        val customerInfo = checkNotNull(receivedCustomerInfo)

        assertCustomerInfoHasExpectedPurchaseData(customerInfo)
        assertAcknowledgePurchaseDidNotHappen()
        assertThat(customerInfo.originalSource).isEqualTo(CustomerInfoOriginalSource.OFFLINE_ENTITLEMENTS)
        assertThat(customerInfo.loadedFromCache).isFalse
        return customerInfo
    }

    private fun restorePurchases(): CustomerInfo {
        var receivedCustomerInfo: CustomerInfo? = null
        var receivedError: PurchasesError? = null
        ensureBlockFinishes { latch ->
            Purchases.sharedInstance.restorePurchasesWith(
                onError = {
                    receivedError = it
                    latch.countDown()
                },
                onSuccess = {
                    receivedCustomerInfo = it
                    latch.countDown()
                },
            )
        }
        receivedError?.let { fail<Unit>("Expected success but got error: $it") }
        return checkNotNull(receivedCustomerInfo)
    }

    // endregion helpers
}
