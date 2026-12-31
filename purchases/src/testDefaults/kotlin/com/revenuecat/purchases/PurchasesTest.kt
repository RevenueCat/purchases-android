//  Purchases
//
//  Copyright © 2019 RevenueCat, Inc. All rights reserved.
//

package com.revenuecat.purchases

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.Purchase
import com.revenuecat.purchases.ads.events.AdCaptureMethod
import com.revenuecat.purchases.ads.events.AdEvent
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ads.events.types.AdRewardFailureReason
import com.revenuecat.purchases.ads.rewardverification.Outcome
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationPollLauncher
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationResult as PollResult
import com.revenuecat.purchases.ads.rewardverification.RewardedAdTrackingMetadata
import com.revenuecat.purchases.ads.rewardverification.VerifiedReward as PollReward
import com.revenuecat.purchases.checkpoints.CheckpointEvent
import com.revenuecat.purchases.checkpoints.CheckpointHitResult
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.CheckpointType
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.common.Constants
import com.revenuecat.purchases.common.CustomerInfoFactory
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.JsonProvider
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.ReceiptInfo
import com.revenuecat.purchases.common.ReplaceProductInfo
import com.revenuecat.purchases.common.SharedConstants
import com.revenuecat.purchases.common.audiences.Audience
import com.revenuecat.purchases.common.checkpoints.CheckpointResponse
import com.revenuecat.purchases.common.checkpoints.CheckpointRule
import com.revenuecat.purchases.common.checkpoints.CheckpointRulesResolution
import com.revenuecat.purchases.common.createCustomerInfo
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.events.BackendStoredEvent
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.common.events.EventsRequest
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.events.toBackendStoredEvent
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigFetchContext
import com.revenuecat.purchases.common.sha1
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.customercenter.CustomerCenterConfigData
import com.revenuecat.purchases.google.toInAppStoreProduct
import com.revenuecat.purchases.google.toStoreProduct
import com.revenuecat.purchases.interfaces.GetCustomerCenterConfigCallback
import com.revenuecat.purchases.interfaces.GetRewardVerificationResultCallback
import com.revenuecat.purchases.interfaces.GetStoreProductsCallback
import com.revenuecat.purchases.interfaces.LogInCallback
import com.revenuecat.purchases.interfaces.ManageSubscriptionsCallback
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.RedeemWebPurchaseListener
import com.revenuecat.purchases.interfaces.SyncPurchasesCallback
import com.revenuecat.purchases.models.GooglePurchasingData
import com.revenuecat.purchases.models.GoogleReplacementMode
import com.revenuecat.purchases.models.GoogleSubscriptionOption
import com.revenuecat.purchases.models.PurchasingData
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.paywalls.DownloadedFontFamily
import com.revenuecat.purchases.paywalls.events.CustomPaywallEvent
import com.revenuecat.purchases.paywalls.events.CustomPaywallImpressionParams
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import com.revenuecat.purchases.utils.CurrentActivityTracker
import com.revenuecat.purchases.utils.EventsFileHelper
import com.revenuecat.purchases.utils.Responses
import com.revenuecat.purchases.utils.Result
import com.revenuecat.purchases.utils.STUB_OFFERING_IDENTIFIER
import com.revenuecat.purchases.utils.createMockOneTimeProductDetails
import com.revenuecat.purchases.utils.createMockProductDetailsFreeTrial
import com.revenuecat.purchases.utils.stubOfferings
import com.revenuecat.purchases.utils.stubPricingPhase
import com.revenuecat.purchases.utils.stubStoreProduct
import com.revenuecat.purchases.utils.stubStoreProductWithGoogleSubscriptionPurchaseData
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyAll
import io.mockk.verifyOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.URL
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
@Suppress("DEPRECATION")
internal class PurchasesTest : BasePurchasesTest() {
    private val inAppProductId = "inapp"
    private val inAppPurchaseToken = "token_inapp"
    private val subProductId = "sub"
    private val subPurchaseToken = "token_sub"
    private val initiationSource = PostReceiptInitiationSource.PURCHASE
    private val restoreInitiationSource = PostReceiptInitiationSource.RESTORE
    private var receivedProducts: List<StoreProduct>? = null

    @Test
    fun getsSubscriptionSkus() {
        val skus = listOf("onemonth_freetrial")

        val skuDetails = mockStoreProduct(skus, listOf(), ProductType.SUBS)

        purchases.getSubscriptionSkus(
            skus,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            },
        )

        assertThat(receivedProducts).isEqualTo(skuDetails)
    }

    @Test
    fun canOverrideAnonMode() {
        purchases.allowSharingPlayStoreAccount = true

        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"

        mockQueryingProductDetails(productId, ProductType.SUBS, null)
        val transactions = getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(transactions)

        verify {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = transactions[0],
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = true,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any(),
            )
        }
    }

    @Test
    fun `when setting up, and passing a appUserID, user is identified`() {
        assertThat(purchases.allowSharingPlayStoreAccount).isEqualTo(false)
        assertThat(purchases.appUserID).isEqualTo(appUserId)
    }

    // region storefrontCountryCode

    @Test
    fun `getting storefront country code calls billing store with correct parameters`() {
        assertThat(purchases.storefrontCountryCode).isNull()

        every { mockBillingAbstract.getStorefront(captureLambda(), any()) }.answers {
            lambda<(String) -> Unit>().captured.invoke("test-storefront")
        }

        var storefrontCountryCode: String? = null
        purchases.getStorefrontCountryCodeWith { storefrontCountryCode = it }

        assertThat(storefrontCountryCode).isEqualTo("test-storefront")
        assertThat(purchases.storefrontCountryCode).isEqualTo("test-storefront")
        verify(exactly = 1) { mockBillingAbstract.getStorefront(any(), any()) }
    }

    @Test
    fun `if already there, getting storefront country code does not calls billing store`() {
        assertThat(purchases.storefrontCountryCode).isNull()

        every { mockBillingAbstract.getStorefront(captureLambda(), any()) }.answers {
            lambda<(String) -> Unit>().captured.invoke("test-storefront")
        }

        purchases.getStorefrontCountryCodeWith {  }

        assertThat(purchases.storefrontCountryCode).isEqualTo("test-storefront")
        verify(exactly = 1) { mockBillingAbstract.getStorefront(any(), any()) }

        every { mockBillingAbstract.getStorefront(captureLambda(), any()) }.answers {
            lambda<(String) -> Unit>().captured.invoke("test-storefront-should-not-be-called")
        }

        purchases.getStorefrontCountryCodeWith {  }

        assertThat(purchases.storefrontCountryCode).isEqualTo("test-storefront")
        verify(exactly = 1) { mockBillingAbstract.getStorefront(any(), any()) }
    }

    @Test
    fun `if getting storefront fails, it propagates failure`() {
        every { mockBillingAbstract.getStorefront(any(), captureLambda()) }.answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(PurchasesError(PurchasesErrorCode.StoreProblemError))
        }

        var error: PurchasesError? = null
        purchases.getStorefrontCountryCodeWith(
            onError = { error = it },
            onSuccess = { fail("Should error") }
        )

        assertThat(error?.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `storefront locale is correctly constructed from storefront country`() {
        // Arrange
        val regionCode = "NL"
        val expectedIso3Country = "NLD"
        val expectedLocale = Locale.Builder().setRegion(regionCode).build()
        every { mockBillingAbstract.getStorefront(onSuccess = captureLambda(), onError = any()) }.answers {
            lambda<(String) -> Unit>().captured.invoke(regionCode)
        }

        // Act
        var actualLocaleFromCallback: Locale? = null
        purchases.getStorefrontLocaleWith { actualLocaleFromCallback = it }
        val actualLocaleFromProperty = purchases.storefrontLocale

        // Assert
        assertThat(actualLocaleFromCallback).isEqualTo(expectedLocale)
        assertThat(actualLocaleFromProperty).isEqualTo(expectedLocale)
        // The below assertion is added so we're notified if our assumptions are no longer true. If it starts failing,
        // we should look into providing another way of getting the 3-letter storefront country code.
        assertThat(actualLocaleFromProperty?.isO3Country).isEqualTo(expectedIso3Country)
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `storefront locale is null when the billing library returns an error`() {
        // Arrange
        val expectedLocale: Locale? = null
        val expectedError = PurchasesError(
            code = PurchasesErrorCode.StoreProblemError,
            underlyingErrorMessage = "Error getting storefront"
        )
        every { mockBillingAbstract.getStorefront(onSuccess = any(), onError = captureLambda()) }.answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(expectedError)
        }

        // Act
        var actualLocaleFromCallback: Locale? = null
        var actualErrorFromCallback: PurchasesError? = null
        purchases.getStorefrontLocaleWith(
            onSuccess = { actualLocaleFromCallback = it },
            onError = { actualErrorFromCallback = it }
        )
        val actualLocaleFromProperty = purchases.storefrontLocale

        // Assert
        assertThat(actualLocaleFromCallback).isEqualTo(expectedLocale)
        assertThat(actualLocaleFromProperty).isEqualTo(expectedLocale)
        assertThat(actualErrorFromCallback).isEqualTo(expectedError)
    }

    // endregion storefrontCountryCode

    // region purchasing

    @Test
    fun `upgrade defaults ReplacementMode to WITHOUT_PRORATION if not passed`() {
        val productId = "gold"
        val oldSubId = "oldSubID"
        val storeProduct = stubStoreProduct(productId)
        mockQueryingProductDetails(productId, ProductType.SUBS, null)

        val oldTransaction = getMockedStoreTransaction(oldSubId, "token", ProductType.SUBS)
        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                productId = oldSubId,
                onCompletion = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(StoreTransaction) -> Unit>().captured.invoke(oldTransaction)
        }

        purchases.purchaseWith(
            PurchaseParams.Builder(
                mockActivity,
                storeProduct,
            ).oldProductId(oldSubId)
                .build(),
            onError = { _, _ ->
            },
            onSuccess = { _, _ ->
            },
        )

        val expectedReplaceProductInfo = ReplaceProductInfo(
            oldTransaction,
            StoreReplacementMode.WITHOUT_PRORATION,
        )
        verify {
            mockBillingAbstract.makePurchaseAsync(
                any(),
                any(),
                storeProduct.defaultOption!!.purchasingData,
                expectedReplaceProductInfo,
                any(),
            )
        }
    }

    @Test
    fun `purchase does not set isPersonalizedPrice`() {
        val productId = "gold"
        val oldSubId = "oldSubID"
        val storeProduct = stubStoreProduct(productId)
        mockQueryingProductDetails(productId, ProductType.SUBS, null)

        val oldTransaction = getMockedStoreTransaction(oldSubId, "token", ProductType.SUBS)
        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                productId = oldSubId,
                onCompletion = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(StoreTransaction) -> Unit>().captured.invoke(oldTransaction)
        }

        purchases.purchaseWith(
            PurchaseParams.Builder(
                mockActivity,
                storeProduct,
            ).oldProductId(oldSubId)
                .build(),
            onError = { _, _ ->
            },
            onSuccess = { _, _ ->
            },
        )

        verify {
            mockBillingAbstract.makePurchaseAsync(
                any(),
                any(),
                storeProduct.defaultOption!!.purchasingData,
                any(),
                null,
            )
        }
    }

    @Test
    fun `isPersonalizedPrice defaults to null for deprecated purchase`() {
        val (_, offerings) = stubOfferings("onemonth_freetrial")
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!

        purchases.purchasePackage(
            mockActivity,
            packageToPurchase,
            object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {}
                override fun onError(error: PurchasesError, userCancelled: Boolean) {}
            },
        )

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                packageToPurchase.product.purchasingData,
                null,
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                null,
            )
        }
    }

    // region purchasing with upgrade/downgrade

    @Test
    fun `purchasing an upgrade with actual productId starts purchase with expected parameters`() {
        val (_, offerings) = stubOfferings("onemonth_freetrial")
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!
        val purchaseParams = PurchaseParams.Builder(mockActivity, packageToPurchase)
            .oldProductId("oldProductId")
            .googleReplacementMode(GoogleReplacementMode.CHARGE_PRORATED_PRICE)
            .build()

        mockPurchaseFound()

        purchases.purchase(
            purchaseParams,
            object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {}
                override fun onError(error: PurchasesError, userCancelled: Boolean) {}
            },
        )

        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                packageToPurchase.product.purchasingData,
                match { replaceProductInfo ->
                    replaceProductInfo.oldPurchase.productIds.size == 1 &&
                        replaceProductInfo.oldPurchase.productIds.first() == "oldProductId" &&
                        replaceProductInfo.replacementMode == StoreReplacementMode.CHARGE_PRORATED_PRICE
                },
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                null,
            )
        }
    }

    @Test
    fun `purchasing an upgrade with productId and basePlanId finds purchase with productId`() {
        val (_, offerings) = stubOfferings("onemonth_freetrial")
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!
        val purchaseParams = PurchaseParams.Builder(mockActivity, packageToPurchase)
            .oldProductId("oldProductId:oldBasePlanId")
            .googleReplacementMode(GoogleReplacementMode.CHARGE_PRORATED_PRICE)
            .build()

        mockPurchaseFound()

        purchases.purchase(
            purchaseParams,
            object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {}
                override fun onError(error: PurchasesError, userCancelled: Boolean) {}
            },
        )

        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                packageToPurchase.product.purchasingData,
                match { replaceProductInfo ->
                    replaceProductInfo.oldPurchase.productIds.size == 1 &&
                        replaceProductInfo.oldPurchase.productIds.first() == "oldProductId" &&
                        replaceProductInfo.replacementMode == StoreReplacementMode.CHARGE_PRORATED_PRICE
                },
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                null,
            )
        }
    }

    // endregion

    // region customer info

    @Test
    fun `caches are not cleared if getting customer info fails`() {
        mockCustomerInfoHelper(PurchasesError(PurchasesErrorCode.StoreProblemError, "Broken"))

        val lock = CountDownLatch(1)
        purchases.getCustomerInfoWith(onSuccess = {
            fail("supposed to be a failure")
        }, onError = {
            lock.countDown()
        })
        lock.await(200, TimeUnit.MILLISECONDS)
        assertThat(lock.count).isZero()
        // This is not currently used, but we want to make sure we don't call it by mistake
        verify(exactly = 0) { mockCache.clearCachesForAppUserID(any()) }
    }

    @Test
    fun `error when fetching customer info`() {
        mockCustomerInfoHelper(PurchasesError(PurchasesErrorCode.StoreProblemError, "Broken"))
        val lock = CountDownLatch(1)
        purchases.getCustomerInfoWith(onSuccess = {
            fail("supposed to be error")
        }, onError = {
            lock.countDown()
        })
        lock.await(200, TimeUnit.MILLISECONDS)
        assertThat(lock.count).isZero()
    }

    @Test
    fun `invalidate customer info clears cache`() {
        Purchases.sharedInstance.invalidateCustomerInfoCache()
        verify(exactly = 1) {
            mockCache.clearCustomerInfoCache(appUserId)
        }
    }

    // endregion

    // region identity

    @Test
    fun `login with the same appUserID as the current, fetches customerInfo and calls onSuccess if successful`() {
        val appUserID = "myUser"
        every { mockCache.isCustomerInfoCacheStale(appUserID, any()) } returns true
        every { mockCache.setCustomerInfoCacheTimestampToNow(appUserID) } just Runs
        every { mockIdentityManager.currentAppUserID } returns appUserID

        val mockCompletion = mockk<LogInCallback>(relaxed = true)

        purchases.logIn(appUserID, mockCompletion)

        verify(exactly = 1) {
            mockCompletion.onReceived(any(), any())
            mockCustomerInfoHelper.retrieveCustomerInfo(appUserID, any(), any(), any(), false, any())
        }
    }

    @Test
    fun `login with the same appUserID as the current, calls onSuccess with created false if successful`() {
        val appUserID = "myUser"
        every { mockCache.isCustomerInfoCacheStale(appUserID, any()) } returns true
        every { mockCache.setCustomerInfoCacheTimestampToNow(appUserID) } just Runs
        every { mockIdentityManager.currentAppUserID } returns appUserID

        val mockCompletion = mockk<LogInCallback>(relaxed = true)

        purchases.logIn(appUserID, mockCompletion)

        verify(exactly = 1) {
            mockCompletion.onReceived(any(), false)
        }
    }

    @Test
    fun `login with the same appUserID as the current, fetches customerInfo and calls onError if failed`() {
        val appUserID = "myUser"
        every { mockCache.getCachedCustomerInfo(appUserID) } returns null
        every { mockCache.isCustomerInfoCacheStale(appUserID, any()) } returns true
        every { mockCache.setCustomerInfoCacheTimestampToNow(appUserID) } just Runs
        every { mockCache.clearCustomerInfoCacheTimestamp(appUserID) } just Runs
        every { mockIdentityManager.currentAppUserID } returns appUserID

        val purchasesError = PurchasesError(PurchasesErrorCode.InvalidCredentialsError)
        mockCustomerInfoHelper(errorGettingCustomerInfo = purchasesError)

        val mockCompletion = mockk<LogInCallback>(relaxed = true)

        purchases.logIn(appUserID, mockCompletion)

        verify(exactly = 1) {
            mockCompletion.onError(purchasesError)
        }
    }

    @Test
    fun `login called with different appUserID makes correct identityManager call`() {
        val mockCreated = Random.nextBoolean()
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"
        every {
            mockIdentityManager.logIn(any<String>(), onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, mockCreated)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)

        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockIdentityManager.logIn(newAppUserID, any(), any())
        }
    }

    @Test
    fun `login called with different appUserID passes errors to caller if call fails`() {
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"
        val purchasesError = PurchasesError(PurchasesErrorCode.InvalidCredentialsError)

        every {
            mockIdentityManager.logIn(any<String>(), any(), onError = captureLambda())
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(purchasesError)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockCompletion.onError(purchasesError)
        }
    }

    @Test
    fun `login called with different appUserID calls listener with correct values`() {
        val mockCreated = Random.nextBoolean()
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"

        every {
            mockIdentityManager.logIn(any<String>(), onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, mockCreated)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)

        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockCompletion.onReceived(mockInfo, mockCreated)
        }
    }

    @Test
    fun `login called with different appUserID notifies backup manager`() {
        val mockCreated = Random.nextBoolean()
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"

        every {
            mockIdentityManager.logIn(any<String>(), onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, mockCreated)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)

        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockBackupManager.dataChanged()
        }
    }

    @Test
    fun `login successful with new appUserID calls customer info updater to update delegate if changed`() {
        purchases.updatedCustomerInfoListener = updatedCustomerInfoListener

        val mockCreated = Random.nextBoolean()
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"

        every {
            mockIdentityManager.logIn(any<String>(), onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, mockCreated)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)

        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockCustomerInfoUpdateHandler.notifyListeners(mockInfo, newAppUserID)
        }
    }

    @Test
    fun `login successful with new appUserID refreshes offerings`() {
        val mockCreated = Random.nextBoolean()
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"

        every {
            mockIdentityManager.logIn(any<String>(), onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, mockCreated)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)

        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockOfferingsManager.fetchAndCacheOfferings(newAppUserID, any(), any(), any())
        }
    }

    @Test
    fun `login successful with new appUserID refreshes remote config`() {
        val mockCreated = Random.nextBoolean()
        every { mockIdentityManager.currentAppUserID } returns "oldAppUserID"

        every {
            mockIdentityManager.logIn(any<String>(), onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, mockCreated)
        }

        val mockCompletion = mockk<LogInCallback>(relaxed = true)
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)

        purchases.logIn(newAppUserID, mockCompletion)

        verify(exactly = 1) {
            mockRemoteConfigManager.refreshRemoteConfig(false, newAppUserID, RemoteConfigFetchContext.IdentityChange)
        }
    }

    @Test
    fun `logout called with identified user makes right calls`() {
        val appUserID = "fakeUserID"
        every {
            mockCache.cleanupOldAttributionData()
        } just Runs
        mockIdentityManagerLogout()
        mockOfferingsManagerFetchOfferings()
        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        purchases.logOut(mockCompletion)

        verify(exactly = 1) {
            mockCustomerInfoHelper.retrieveCustomerInfo(
                appUserID,
                CacheFetchPolicy.FETCH_CURRENT,
                appInBackground = false,
                allowSharingPlayStoreAccount = false,
                false,
                any(),
            )
        }
        verify(exactly = 1) {
            mockOfferingsManager.fetchAndCacheOfferings(appUserID, false, any(), any())
        }
        verify(exactly = 1) {
            mockBackupManager.dataChanged()
        }
    }

    @Test
    fun `logout refreshes remote config`() {
        val appUserID = "fakeUserID"
        every {
            mockCache.cleanupOldAttributionData()
        } just Runs
        mockIdentityManagerLogout()
        mockOfferingsManagerFetchOfferings()

        purchases.logOut()

        verify(exactly = 1) {
            mockRemoteConfigManager.refreshRemoteConfig(false, appUserID, RemoteConfigFetchContext.IdentityChange)
        }
    }

    @Test
    fun `when logging out, identity manager is called`() {
        every {
            mockCache.cleanupOldAttributionData()
        } just Runs
        mockIdentityManagerLogout()
        mockOfferingsManagerFetchOfferings()

        purchases.logOut()
        verify(exactly = 1) {
            mockIdentityManager.logOut(any())
        }
    }

    @Test
    fun `when logging out, we fetch customer info`() {
        every {
            mockCache.cleanupOldAttributionData()
        } just Runs
        mockIdentityManagerLogout()
        mockOfferingsManagerFetchOfferings()

        purchases.logOut()
        verify(exactly = 1) {
            mockCustomerInfoHelper.retrieveCustomerInfo(
                appUserId,
                CacheFetchPolicy.FETCH_CURRENT,
                false,
                allowSharingPlayStoreAccount = false,
                false,
                callback = null,
            )
        }
    }

    @Test
    fun `if there's an error on logOut, the error is passed`() {
        every {
            mockCache.cleanupOldAttributionData()
        } just Runs
        val mockError = mockk<PurchasesError>(relaxed = true)
        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        mockIdentityManagerLogout(mockError)

        purchases.logOut(mockCompletion)
        verify(exactly = 1) {
            mockCompletion.onError(mockError)
        }
    }

    @Test
    fun `logOut calls completion with new customerInfo when successful`() {
        every {
            mockCache.cleanupOldAttributionData()
        } just Runs

        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        mockIdentityManagerLogout()
        mockOfferingsManagerFetchOfferings()

        purchases.logOut(mockCompletion)
        verify(exactly = 1) {
            mockCompletion.onReceived(mockInfo)
        }
    }

    @Test
    fun `ad tracker keeps its recording setting across login and logout`() {
        val tracker = purchases.adTracker
        tracker.isEnabled = false
        val newAppUserID = "newAppUserID"
        mockOfferingsManagerFetchOfferings(newAppUserID)
        every {
            mockIdentityManager.logIn(newAppUserID, onSuccess = captureLambda(), any())
        } answers {
            lambda<(CustomerInfo, Boolean) -> Unit>().captured.invoke(mockInfo, false)
        }

        purchases.logIn(newAppUserID, mockk<LogInCallback>(relaxed = true))
        assertThat(purchases.adTracker).isSameAs(tracker)
        assertThat(purchases.adTracker.isEnabled).isFalse()

        every { mockCache.cleanupOldAttributionData() } just Runs
        mockIdentityManagerLogout()
        mockOfferingsManagerFetchOfferings()
        purchases.logOut()
        assertThat(purchases.adTracker).isSameAs(tracker)
        assertThat(purchases.adTracker.isEnabled).isFalse()
    }

    // endregion

    // region syncAttributesAndOfferingsIfNeeded

    @Test
    fun `syncing attributes and offerings posts attributes without delay when foregrounded`() {
        purchases.purchasesOrchestrator.state =
            purchases.purchasesOrchestrator.state.copy(appInBackground = false)
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(any(), any(), any(), any())
        } just Runs

        purchases.syncAttributesAndOfferingsIfNeededWith({ fail("Expected to succeed") }, {})

        verify(exactly = 1) {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                currentAppUserID = any(),
                delay = Delay.NONE,
                syncedAttribute = any(),
                completion = any(),
            )
        }
    }

    @Test
    fun `syncing attributes and offerings posts attributes with delay when backgrounded`() {
        purchases.purchasesOrchestrator.state =
            purchases.purchasesOrchestrator.state.copy(appInBackground = true)
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(any(), any(), any(), any())
        } just Runs

        purchases.syncAttributesAndOfferingsIfNeededWith({ fail("Expected to succeed") }, {})

        verify(exactly = 1) {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                currentAppUserID = any(),
                delay = Delay.DEFAULT,
                syncedAttribute = any(),
                completion = any(),
            )
        }
    }

    @Test
    fun `syncing attributes and offerings calls success callback when process completes successfully`() {
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                any(),
                any(),
                any(),
                captureLambda(),
            )
        } answers {
            lambda<() -> Unit>().captured.invoke()
        }

        every {
            mockOfferingsManager.getOfferings(any(), any(), any(), captureLambda(), any())
        } answers {
            lambda<(Offerings?) -> Unit>().captured.invoke(mockOfferings)
        }

        var successCallCount = 0
        var receivedOfferings: Offerings? = null
        purchases.syncAttributesAndOfferingsIfNeededWith(
            { fail("Expected to succeed") },
            {
                successCallCount++
                receivedOfferings = it
            }
        )

        assertThat(successCallCount).isEqualTo(1)
        assertThat(receivedOfferings).isEqualTo(mockOfferings)
    }

    @Test
    fun `syncing attributes and offerings calls error callback when called twice within 60 seconds`() {
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                any(),
                any(),
                any(),
                captureLambda(),
            )
        } answers {
            lambda<() -> Unit>().captured.invoke()
        }

        every {
            mockOfferingsManager.getOfferings(any(), any(), any(), captureLambda(), any())
        } answers {
            lambda<(Offerings?) -> Unit>().captured.invoke(mockOfferings)
        }

        var successCallCount = 0
        repeat(6) {
            purchases.syncAttributesAndOfferingsIfNeededWith(
                onError = { print("") },
                onSuccess = { successCallCount++ }
            )
        }

        verify(exactly = 5) {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                currentAppUserID = any(),
                delay = any(),
                syncedAttribute = any(),
                completion = any(),
            )
        }

        verify(exactly = 5) {
            mockOfferingsManager.getOfferings(
                appUserID = any(),
                appInBackground = any(),
                onError = any(),
                onSuccess = any(),
                fetchCurrent = true
            )
        }

        verify(exactly = 1) {
            mockOfferingsManager.getOfferings(
                appUserID = any(),
                appInBackground = any(),
                onError = any(),
                onSuccess = any(),
                fetchCurrent = false
            )
        }

        assertThat(successCallCount).isEqualTo(6)
    }

    // endregion

    // region syncPurchases

    @Test
    fun `syncing transactions calls success callback when process completes successfully`() {
        every {
            mockSyncPurchasesHelper.syncPurchases(any(), any(), captureLambda(), any())
        } answers {
            lambda<(CustomerInfo) -> Unit>().captured.invoke(mockInfo)
        }

        var successCallCount = 0
        var receivedCustomerInfo: CustomerInfo? = null
        purchases.syncPurchasesWith(
            { fail("Expected to succeed") },
            {
                successCallCount++
                receivedCustomerInfo = it
            }
        )

        assertThat(successCallCount).isEqualTo(1)
        assertThat(receivedCustomerInfo).isEqualTo(mockInfo)
    }

    @Test
    fun `syncing transactions calls error callback when process completes with error`() {
        every {
            mockSyncPurchasesHelper.syncPurchases(any(), any(), any(), captureLambda())
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(PurchasesError(PurchasesErrorCode.UnknownError))
        }

        var errorCallCount = 0
        purchases.syncPurchasesWith(
            {
                assertThat(it.code).isEqualTo(PurchasesErrorCode.UnknownError)
                errorCallCount++
            },
            { fail("Expected to error") }
        )

        assertThat(errorCallCount).isEqualTo(1)
    }

    @Test
    fun `syncing an Amazon transaction posts normalized purchase data to backend`() {
        purchases.finishTransactions = false

        val skuParent = "sub"
        val skuTerm = "sub.monthly"
        val purchaseToken = "crazy_purchase_token"
        val amazonUserID = "amazon_user_id"
        val price = 10.40
        val currencyCode = "USD"

        every {
            mockBillingAbstract.normalizePurchaseData(
                productID = skuParent,
                purchaseToken = purchaseToken,
                storeUserID = amazonUserID,
                captureLambda(),
                any()
            )
        } answers {
            lambda<(String) -> Unit>().captured.also {
                it.invoke(skuTerm)
            }
        }

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns setOf()

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = price,
            isoCurrencyCode = currencyCode
        )

        val productInfo = ReceiptInfo(
            productIDs = listOf(skuTerm),
            price = price,
            currency = currencyCode,
            storeUserID = amazonUserID,
            marketplace = null,
        )
        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `Amazon transaction is not synced again if it was already synced`() {
        purchases.finishTransactions = false

        val skuParent = "sub"
        val skuTerm = "sub.monthly"
        val purchaseToken = "crazy_purchase_token"
        val amazonUserID = "amazon_user_id"
        val price = 10.40
        val currencyCode = "USD"

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns emptySet()

        every {
            mockBillingAbstract.normalizePurchaseData(
                productID = skuParent,
                purchaseToken = purchaseToken,
                storeUserID = amazonUserID,
                captureLambda(),
                any()
            )
        } answers {
            lambda<(String) -> Unit>().captured.also {
                it.invoke(skuTerm)
            }
        }

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = price,
            isoCurrencyCode = currencyCode
        )

        val productInfo = ReceiptInfo(
            productIDs = listOf(skuTerm),
            price = price,
            currency = currencyCode,
            storeUserID = amazonUserID,
            marketplace = null,
        )
        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any()
            )
        }

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns setOf(purchaseToken.sha1())

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = price,
            isoCurrencyCode = currencyCode
        )

        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `syncing an Amazon transaction without price nor currency code posts purchase data to backend`() {
        purchases.finishTransactions = false

        val skuParent = "sub"
        val skuTerm = "sub.monthly"
        val purchaseToken = "crazy_purchase_token"
        val amazonUserID = "amazon_user_id"

        every {
            mockBillingAbstract.normalizePurchaseData(
                productID = skuParent,
                purchaseToken = purchaseToken,
                storeUserID = amazonUserID,
                captureLambda(),
                any()
            )
        } answers {
            lambda<(String) -> Unit>().captured.also {
                it.invoke(skuTerm)
            }
        }

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns setOf()

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = null,
            isoCurrencyCode = null
        )

        val productInfo = ReceiptInfo(
            productIDs = listOf(skuTerm),
            storeUserID = amazonUserID,
            marketplace = null,
        )
        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `syncing an Amazon transaction with zero price posts correct purchase data to backend`() {
        purchases.finishTransactions = false

        val skuParent = "sub"
        val skuTerm = "sub.monthly"
        val purchaseToken = "crazy_purchase_token"
        val amazonUserID = "amazon_user_id"

        every {
            mockBillingAbstract.normalizePurchaseData(
                productID = skuParent,
                purchaseToken = purchaseToken,
                storeUserID = amazonUserID,
                captureLambda(),
                any()
            )
        } answers {
            lambda<(String) -> Unit>().captured.also {
                it.invoke(skuTerm)
            }
        }

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns setOf()

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = 0.0,
            isoCurrencyCode = null
        )

        val productInfo = ReceiptInfo(
            productIDs = listOf(skuTerm),
            currency = null,
            price = null,
            storeUserID = amazonUserID,
            marketplace = null,
        )
        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `syncing transactions calls helper with correct parameters`() {
        val allowSharingAccount = true
        val appInBackground = true
        purchases.allowSharingPlayStoreAccount = allowSharingAccount
        purchases.purchasesOrchestrator.state = purchases.purchasesOrchestrator.state.copy(
            appInBackground = appInBackground,
        )

        every { mockSyncPurchasesHelper.syncPurchases(any(), any(), any(), any()) } just Runs

        purchases.syncPurchases()

        verify(exactly = 1) {
            mockSyncPurchasesHelper.syncPurchases(
                allowSharingAccount,
                appInBackground,
                any(),
                any(),
            )
        }
    }

    @Test
    fun `syncing an Amazon transaction respects allow sharing account settings`() {
        purchases.finishTransactions = false

        val skuParent = "sub"
        val skuTerm = "sub.monthly"
        val purchaseToken = "crazy_purchase_token"
        val amazonUserID = "amazon_user_id"
        val price = 10.40
        val currencyCode = "USD"
        purchases.allowSharingPlayStoreAccount = true

        every {
            mockBillingAbstract.normalizePurchaseData(
                productID = skuParent,
                purchaseToken = purchaseToken,
                storeUserID = amazonUserID,
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(String) -> Unit>().captured.also {
                it.invoke(skuTerm)
            }
        }

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns setOf()

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = price,
            isoCurrencyCode = currencyCode,
        )

        val productInfo = ReceiptInfo(
            productIDs = listOf(skuTerm),
            price = price,
            currency = currencyCode,
            storeUserID = amazonUserID,
            marketplace = null,
        )
        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = true,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any(),
            )
        }
    }

    @Test
    fun `syncing an Amazon transaction never consumes it`() {
        purchases.finishTransactions = false

        val skuParent = "sub"
        val skuTerm = "sub.monthly"
        val purchaseToken = "crazy_purchase_token"
        val amazonUserID = "amazon_user_id"
        val price = 10.40
        val currencyCode = "USD"
        purchases.allowSharingPlayStoreAccount = true

        var capturedLambda: ((String) -> Unit)? = null
        every {
            mockBillingAbstract.normalizePurchaseData(
                productID = skuParent,
                purchaseToken = purchaseToken,
                storeUserID = amazonUserID,
                captureLambda(),
                any(),
            )
        } answers {
            capturedLambda = lambda<(String) -> Unit>().captured.also {
                it.invoke(skuTerm)
            }
        }

        every {
            mockCache.getPreviouslySentHashedTokens()
        } returns setOf()

        purchases.syncAmazonPurchase(
            productID = skuParent,
            receiptID = purchaseToken,
            amazonUserID = amazonUserID,
            price = price,
            isoCurrencyCode = currencyCode,
        )

        val productInfo = ReceiptInfo(
            productIDs = listOf(skuTerm),
            price = price,
            currency = currencyCode,
            storeUserID = amazonUserID,
            marketplace = null,
        )
        verify(exactly = 1) {
            mockPostReceiptHelper.postTokenWithoutConsuming(
                purchaseToken = purchaseToken,
                receiptInfo = productInfo,
                isRestore = true,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any(),
            )
        }

        assertThat(capturedLambda).isNotNull
    }

    // endregion

    // region restore purchases

    @Test
    fun restoringPurchasesGetsHistory() {
        var capturedLambda: ((List<StoreTransaction>) -> Unit)? = null
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = captureLambda(),
                onReceivePurchaseHistoryError = any()
            )
        } answers {
            capturedLambda = lambda<(List<StoreTransaction>) -> Unit>().captured.also {
                it.invoke(listOf(mockk(relaxed = true)))
            }
        }

        purchases.restorePurchasesWith { }

        assertThat(capturedLambda).isNotNull
        verify {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = any(),
                onReceivePurchaseHistoryError = any()
            )
        }
    }

    @Test
    fun historicalPurchasesPassedToBackend() {
        var capturedLambda: ((List<StoreTransaction>) -> Unit)? = null
        val inAppTransactions = getMockedPurchaseList(inAppProductId, inAppPurchaseToken, ProductType.INAPP)
        val subTransactions = getMockedPurchaseList(subProductId, subPurchaseToken, ProductType.SUBS)

        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = captureLambda(),
                onReceivePurchaseHistoryError = any()
            )
        } answers {
            capturedLambda = lambda<(List<StoreTransaction>) -> Unit>().captured
            capturedLambda?.invoke(inAppTransactions + subTransactions)
        }

        var restoreCalled = false
        purchases.restorePurchasesWith(onSuccess = {
            restoreCalled = true
        }, onError = {
            fail("Should not be an error")
        })
        assertThat(capturedLambda).isNotNull
        assertThat(restoreCalled).isTrue()

        verifyAll {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = inAppTransactions[0],
                storeProduct = null,
                subscriptionOptionForProductIDs = null,
                isRestore = true,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any(),
            )
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = subTransactions[0],
                storeProduct = null,
                subscriptionOptionForProductIDs = null,
                isRestore = true,
                appUserID = appUserId,
                initiationSource = restoreInitiationSource,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun failedToRestorePurchases() {
        val purchasesError = PurchasesError(PurchasesErrorCode.StoreProblemError, "Broken")
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = any(),
                onReceivePurchaseHistoryError = captureLambda()
            )
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(purchasesError)
        }

        var onErrorCalled = false
        purchases.restorePurchasesWith(onSuccess = {
            fail("should be an error")
        }, onError = { error ->
            onErrorCalled = true
            assertThat(error).isEqualTo(purchasesError)
        })

        assertThat(onErrorCalled).isTrue()
    }

    @Test
    fun restoringCallsRestoreCallback() {
        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"
        val productIdSub = "onemonth_freetrial_sub"
        val purchaseTokenSub = "crazy_purchase_token_sub"

        var capturedLambda: ((List<StoreTransaction>) -> Unit)? = null
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = captureLambda(),
                onReceivePurchaseHistoryError = any()
            )
        } answers {
            capturedLambda = lambda<(List<StoreTransaction>) -> Unit>().captured.also {
                it.invoke(
                    getMockedPurchaseList(productId, purchaseToken, ProductType.INAPP) +
                        getMockedPurchaseList(productIdSub, purchaseTokenSub, ProductType.SUBS)
                )
            }
        }

        val mockInfo = CustomerInfoFactory.buildCustomerInfo(
            JSONObject(Responses.validFullPurchaserResponse),
            null,
            VerificationResult.NOT_REQUESTED
        )
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = any(),
                storeProduct = any(),
                subscriptionOptionForProductIDs = null,
                isRestore = any(),
                appUserID = any(),
                initiationSource = any(),
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(firstArg(), mockInfo)
        }

        var callbackCalled = false
        purchases.restorePurchasesWith(onSuccess = { info ->
            assertThat(mockInfo).isEqualTo(info)
            callbackCalled = true
        }, onError = {
            fail("should be success")
        })

        assertThat(capturedLambda).isNotNull
        verify(exactly = 1) {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = any(),
                onReceivePurchaseHistoryError = any()
            )
        }

        assertThat(callbackCalled).isTrue()
    }

    @Test
    fun whenNoTokensRestoringPurchasesStillCallListener() {
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = captureLambda(),
                onReceivePurchaseHistoryError = any(),
            )
        } answers {
            lambda<(List<Purchase>) -> Unit>().captured.invoke(emptyList())
        }

        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        purchases.restorePurchases(mockCompletion)

        verify {
            mockCompletion.onReceived(any())
        }
    }

    // endregion

    // region track events

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `resolving checkpoint tracks checkpoint hit with the resolution`() = runTest {
        val timestamp = Date(1699270688995)
        val event = slot<CheckpointEvent>()
        every { mockDateProvider.now } returns timestamp
        every { mockEventsManager.track(capture(event)) } just Runs
        coEvery {
            mockCheckpointsConfigProvider.resolveCheckpoint("onboarding_complete")
        } returns CheckpointRulesResolution.NotConfigured

        val resolution = purchases.internalResolveCheckpoint("onboarding_complete", emptyMap(), traceId = "invocation-trace")

        assertThat(resolution).isEqualTo(
            CheckpointResolution.NoAction(
                CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT,
                traceId = "invocation-trace",
            ),
        )
        assertThat(event.captured.traceId).isEqualTo("invocation-trace")
        assertThat(event.captured.identifier).isEqualTo("onboarding_complete")
        assertThat(event.captured.timestamp).isEqualTo(timestamp)
        assertThat(event.captured.result).isEqualTo(CheckpointHitResult.UNKNOWN_CHECKPOINT)
        assertThat(event.captured.checkpointType).isEqualTo(CheckpointType.CUSTOM)
        assertThat(event.captured.workflowId).isNull()
        assertThat(event.captured.offeringId).isNull()
        assertThat(event.captured.checkpointRuleId).isNull()
        verify(exactly = 1) { mockEventsManager.track(event.captured) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `native checkout cancellation tracks one unconfigured standard hit without a foreground token`() =
        assertUnconfiguredStandardHit(StandardCheckpointIdentifier.CHECKOUT_CANCELLED)

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `flow dismissal tracks one unconfigured standard hit without a foreground token`() =
        assertUnconfiguredStandardHit(StandardCheckpointIdentifier.FLOW_CLOSED)

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `paywall dismissal tracks one unconfigured standard hit under the reserved identifier`() {
        val identifier = StandardCheckpointIdentifier.PAYWALL_CLOSED
        assertThat(identifier.value).isEqualTo("\$paywall_closed")
        assertUnconfiguredStandardHit(identifier)
    }

    @OptIn(InternalRevenueCatAPI::class)
    private fun assertUnconfiguredStandardHit(identifier: StandardCheckpointIdentifier) = runTest {
        val hit = slot<CheckpointEvent>()
        every { mockEventsManager.track(capture(hit)) } just Runs
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(identifier.value) } returns
            CheckpointRulesResolution.NotConfigured

        val resolution = purchases.purchasesOrchestrator.resolveStandardCheckpointAtTime(identifier, "checkout", appUserId, 42L)

        assertThat(hit.captured.timestamp).isEqualTo(Date(42))

        assertThat(resolution).isInstanceOf(CheckpointResolution.NoAction::class.java)
        assertThat(hit.captured.identifier).isEqualTo(identifier.value)
        assertThat(hit.captured.checkpointType).isEqualTo(CheckpointType.STANDARD)
        assertThat(hit.captured.result).isEqualTo(CheckpointHitResult.UNKNOWN_CHECKPOINT)
        assertThat(hit.captured.appUserID).isEqualTo(appUserId)
        verify(exactly = 1) { mockEventsManager.track(any<CheckpointEvent>()) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `first observed foreground qualifies and tracks an unconfigured standard session hit`() = runTest {
        val orchestrator = purchases.purchasesOrchestrator
        orchestrator.state = orchestrator.state.copy(appInBackground = true)
        val activity = mockk<Activity>(relaxed = true)
        val event = slot<CheckpointEvent>()
        every { mockEventsManager.track(capture(event)) } just Runs
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint("\$app_session_started") } returns
            CheckpointRulesResolution.NotConfigured
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        CurrentActivityTracker.onActivityStarted(activity)
        try {
            orchestrator.onAppForegrounded()
            val foreground = purchases.internalCheckpointForegrounds.first()
            val expectedAppUserID = purchases.appUserID

            assertThat(purchases.internalIsCheckpointSessionStart(foreground)).isTrue()
            purchases.internalResolveStandardCheckpoint(
                StandardCheckpointIdentifier.APP_SESSION_STARTED, foreground, "session-trace", expectedAppUserID,
            )

            assertThat(event.captured.identifier).isEqualTo("\$app_session_started")
            assertThat(event.captured.appUserID).isEqualTo(expectedAppUserID)
            assertThat(event.captured.checkpointType).isEqualTo(CheckpointType.STANDARD)
            assertThat(event.captured.result).isEqualTo(CheckpointHitResult.UNKNOWN_CHECKPOINT)
            verify(exactly = 1) { mockEventsManager.track(any<CheckpointEvent>()) }
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
    @Test
    fun `paired foreground hits share lifecycle time when session resolution finishes first`() = runTest {
        val events = mutableListOf<CheckpointEvent>()
        every { mockEventsManager.track(capture(events)) } just Runs
        val releaseForeground = CompletableDeferred<Unit>()
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED.value) } coAnswers {
            releaseForeground.await()
            CheckpointRulesResolution.NotConfigured
        }
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED.value) } returns
            CheckpointRulesResolution.NotConfigured
        val orchestrator = purchases.purchasesOrchestrator
        orchestrator.state = orchestrator.state.copy(appInBackground = true)
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        every { mockDateProvider.now } returns Date(100)
        orchestrator.onAppForegrounded()
        every { mockDateProvider.now } returns Date(200)
        val activity = mockk<Activity>(relaxed = true)
        CurrentActivityTracker.onActivityStarted(activity)
        try {
            val token = purchases.internalCheckpointForegrounds.first()
            val primary = async {
                purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, token, "foreground", appUserId)
            }
            runCurrent()
            purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, token, "session", appUserId)
            assertThat(events.map { it.traceId }).containsExactly("session")
            every { mockDateProvider.now } returns Date(300)
            releaseForeground.complete(Unit)
            primary.await()
            assertThat(events.map { it.traceId }).containsExactly("session", "foreground")
            assertThat(events.map { it.timestamp }).containsExactly(Date(100), Date(100))
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `standard checkpoint hit and resolver steps keep their account when the event queue drains after login`() =
        runTest {
            val queuedTasks = ArrayDeque<Runnable>()
            val storedEvents = mutableListOf<BackendStoredEvent>()
            val eventsManager = EventsManager(
                legacyEventsFileHelper = null,
                fileHelper = mockk<EventsFileHelper<BackendStoredEvent>> {
                    every { fileSizeInKB() } returns 0.0
                    every { appendEvent(capture(storedEvents)) } just Runs
                },
                identityManager = mockIdentityManager,
                eventsDispatcher = mockk<Dispatcher> {
                    every { enqueue(any(), any()) } answers { queuedTasks.addLast(firstArg()) }
                },
                postEvents = { _, _, _, _ -> error("The test only stores events") },
            )
            every { mockEventsManager.track(any()) } answers { eventsManager.track(firstArg()) }
            every { mockEventsManager.track(any(), any()) } answers { eventsManager.track(firstArg(), secondArg()) }
            configureAdCheckpoint("\$app_session_started")
            configureAdCheckpoint("app_session_started")
            val orchestrator = purchases.purchasesOrchestrator
            orchestrator.state = orchestrator.state.copy(appInBackground = true)
            every { mockOfferingsManager.onAppForeground(any()) } just Runs
            val activity = mockk<Activity>(relaxed = true)
            CurrentActivityTracker.onActivityStarted(activity)
            try {
                orchestrator.onAppForegrounded()
                val foreground = purchases.internalCheckpointForegrounds.first()
                assertThat(
                    purchases.internalResolveStandardCheckpoint(
                        StandardCheckpointIdentifier.APP_SESSION_STARTED,
                        foreground,
                        "standard",
                        appUserId,
                    ),
                ).isInstanceOf(CheckpointResolution.MatchedAd::class.java)
                assertThat(
                    purchases.internalResolveCheckpoint("app_session_started", emptyMap(), "custom"),
                ).isInstanceOf(CheckpointResolution.MatchedAd::class.java)

                assertThat(queuedTasks).hasSize(6)
                assertThat(storedEvents).isEmpty()
                every { mockIdentityManager.currentAppUserID } returns "another-user"
                while (queuedTasks.isNotEmpty()) queuedTasks.removeFirst().run()

                val hits = storedEvents.filterIsInstance<BackendStoredEvent.Checkpoint>().map { it.event }
                assertThat(hits.map { Triple(it.traceID, it.checkpointType, it.appUserID) }).containsExactly(
                    Triple("standard", CheckpointType.STANDARD, appUserId),
                    Triple("custom", CheckpointType.CUSTOM, "another-user"),
                )
                val steps = storedEvents.filterIsInstance<BackendStoredEvent.Workflows>().map { it.event }
                assertThat(steps.map { Triple(it.properties.traceId, it.eventName, it.appUserID) }).containsExactly(
                    Triple("standard", "workflow_step_started", appUserId),
                    Triple("standard", "workflow_step_completed", appUserId),
                    Triple("custom", "workflow_step_started", "another-user"),
                    Triple("custom", "workflow_step_completed", "another-user"),
                )
            } finally {
                CurrentActivityTracker.onActivityStopped(activity)
            }
        }

    private fun configureAdCheckpoint(identifier: String) {
        val step = WorkflowStep(
            id = "ad-step",
            type = "ad",
            paramValues = mapOf(
                "ad_identifier" to JsonPrimitive("ad-unit"),
                "mediator" to JsonPrimitive("admob"),
                "ad_format" to JsonPrimitive("rewarded"),
            ),
        )
        val workflow = PublishedWorkflow(
            id = "workflow",
            displayName = "Ad workflow",
            initialStepId = step.id,
            steps = mapOf(step.id to step),
            screens = emptyMap(),
        )
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(identifier) } returns
            CheckpointRulesResolution.Found(
                checkpoint = CheckpointResponse(listOf(CheckpointRule("rule", "audience", workflow.id))),
                configGeneration = 0,
            )
        every { mockCheckpointsConfigProvider.isCurrent(any()) } returns true
        coEvery { mockAudiencesConfigProvider.getAudiences() } returns mapOf("audience" to Audience("audience", "true"))
        coEvery { mockUiConfigProvider.getUiConfig() } returns mockk()
        coEvery { mockWorkflowManager.getWorkflowBody(workflow.id) } returns workflow
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `standard checkpoint drops resolution and hit when the account changes during lookup`() = runTest {
        val orchestrator = purchases.purchasesOrchestrator
        orchestrator.state = orchestrator.state.copy(appInBackground = true)
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        val activity = mockk<Activity>(relaxed = true)
        CurrentActivityTracker.onActivityStarted(activity)
        try {
            orchestrator.onAppForegrounded()
            val foreground = purchases.internalCheckpointForegrounds.first()
            val resolvedUserID = purchases.appUserID
            coEvery { mockCheckpointsConfigProvider.resolveCheckpoint("\$app_session_started") } coAnswers {
                every { mockIdentityManager.currentAppUserID } returns "another-user"
                CheckpointRulesResolution.NotConfigured
            }

            val resolution = purchases.internalResolveStandardCheckpoint(
                StandardCheckpointIdentifier.APP_SESSION_STARTED, foreground, "session-trace", resolvedUserID,
            )

            assertThat(resolution).isNull()
            verify(exactly = 0) { mockEventsManager.track(any<CheckpointEvent>()) }
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
    @Test
    fun `foreground qualifies at thirty minutes measured before activity readiness`() = runTest {
        val activity = mockk<Activity>(relaxed = true)
        val orchestrator = purchases.purchasesOrchestrator
        val lastBackgroundTime = 10_000_000L
        every { mockCache.getLastCheckpointBackgroundTime() } returns lastBackgroundTime
        every { mockDateProvider.now } returns Date(lastBackgroundTime + 1_799_000L)
        every { mockOfferingsManager.onAppForeground(any()) } just Runs

        // This is the first lifecycle notification of the configured instance, with a saved background from
        // a previous process. The Activity is available only after thirty minutes have elapsed.
        orchestrator.state = orchestrator.state.copy(appInBackground = true)
        orchestrator.onAppForegrounded()
        val quickRelaunch = async { purchases.internalCheckpointForegrounds.first() }
        runCurrent()
        assertThat(quickRelaunch.isCompleted).isFalse()
        every { mockDateProvider.now } returns Date(lastBackgroundTime + 1_800_000L)
        CurrentActivityTracker.onActivityStarted(activity)
        try {
            assertThat(purchases.internalIsCheckpointSessionStart(quickRelaunch.await())).isFalse()

            val nextBackgroundTime = lastBackgroundTime + 1_800_000L
            orchestrator.onAppBackgrounded()
            verify(exactly = 1) { mockCache.cacheLastCheckpointBackgroundTime(nextBackgroundTime) }
            every { mockCache.getLastCheckpointBackgroundTime() } returns nextBackgroundTime
            every { mockDateProvider.now } returns Date(nextBackgroundTime + 1_800_000L)
            orchestrator.onAppForegrounded()

            val nextForeground = purchases.internalCheckpointForegrounds.first()
            assertThat(purchases.internalIsCheckpointSessionStart(nextForeground)).isTrue()
            assertThat(purchases.internalIsCheckpointSessionStart(quickRelaunch.await())).isFalse()
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
    @Test
    fun `duplicate foreground notifications emit one token until the app backgrounds`() = runTest {
        val activity = mockk<Activity>(relaxed = true)
        val orchestrator = purchases.purchasesOrchestrator
        val foregroundTokens = mutableListOf<Long>()
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        orchestrator.onAppBackgrounded()

        backgroundScope.launch {
            purchases.internalCheckpointForegrounds.collect { foregroundTokens.add(it) }
        }
        runCurrent()

        CurrentActivityTracker.onActivityStarted(activity)
        try {
            orchestrator.onAppForegrounded()
            runCurrent()
            assertThat(foregroundTokens).containsExactly(1L)

            orchestrator.onAppForegrounded()
            runCurrent()
            assertThat(foregroundTokens).containsExactly(1L)

            CurrentActivityTracker.onActivityStopped(activity)
            orchestrator.onAppBackgrounded()
            runCurrent()
            assertThat(foregroundTokens).containsExactly(1L)

            CurrentActivityTracker.onActivityStarted(activity)
            orchestrator.onAppForegrounded()
            runCurrent()
            assertThat(foregroundTokens).containsExactly(1L, 2L)
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
    @Test
    fun `standard checkpoint presentation waits for a replacement activity in the same foreground`() = runTest {
        val activity = mockk<Activity>(relaxed = true)
        val replacement = mockk<Activity>(relaxed = true)
        val orchestrator = purchases.purchasesOrchestrator
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        orchestrator.onAppBackgrounded()
        CurrentActivityTracker.onActivityStarted(activity)
        try {
            orchestrator.onAppForegrounded()
            val foreground = purchases.internalCheckpointForegrounds.first()
            CurrentActivityTracker.onActivityStopped(activity)

            val presentation = async { purchases.internalAwaitStandardCheckpointActivity(foreground) }
            runCurrent()
            assertThat(presentation.isCompleted).isFalse()

            CurrentActivityTracker.onActivityStarted(replacement)
            assertThat(presentation.await()).isTrue()
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
            CurrentActivityTracker.onActivityStopped(replacement)
        }
    }

    @OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
    @Test
    fun `standard checkpoint presentation stops waiting when the app backgrounds`() = runTest {
        val activity = mockk<Activity>(relaxed = true)
        val orchestrator = purchases.purchasesOrchestrator
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        orchestrator.onAppBackgrounded()
        CurrentActivityTracker.onActivityStarted(activity)
        try {
            orchestrator.onAppForegrounded()
            val foreground = purchases.internalCheckpointForegrounds.first()
            CurrentActivityTracker.onActivityStopped(activity)

            val presentation = async { purchases.internalAwaitStandardCheckpointActivity(foreground) }
            runCurrent()
            assertThat(presentation.isCompleted).isFalse()

            orchestrator.onAppBackgrounded()
            runCurrent()
            assertThat(presentation.isCompleted).isTrue()
            assertThat(presentation.await()).isFalse()

            CurrentActivityTracker.onActivityStarted(activity)
            orchestrator.onAppForegrounded()
            assertThat(purchases.internalAwaitStandardCheckpointActivity(foreground)).isFalse()
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
    @Test
    fun `standard checkpoint waits for an activity and settled identity and tracks an unconfigured hit`() = runTest {
        val activity = mockk<Activity>(relaxed = true)
        val orchestrator = purchases.purchasesOrchestrator
        val event = slot<CheckpointEvent>()
        every { mockEventsManager.track(capture(event)) } just Runs
        coEvery {
            mockCheckpointsConfigProvider.resolveCheckpoint("\$app_foregrounded")
        } returns CheckpointRulesResolution.NotConfigured

        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        orchestrator.state = orchestrator.state.copy(appInBackground = true)
        orchestrator.onAppForegrounded()
        val identityCheck = slot<(Boolean) -> Unit>()
        every { mockIdentityManager.checkIAMLoginNeeded(capture(identityCheck)) } just Runs
        val foreground = async { purchases.internalCheckpointForegrounds.first() }
        runCurrent()
        assertThat(foreground.isCompleted).isFalse()

        identityCheck.captured(false)
        runCurrent()
        assertThat(foreground.isCompleted).isFalse()

        CurrentActivityTracker.onActivityStarted(activity)
        try {
            val foregroundToken = foreground.await()
            val expectedAppUserID = purchases.appUserID
            val resolution = purchases.internalResolveStandardCheckpoint(
                StandardCheckpointIdentifier.APP_FOREGROUNDED, foregroundToken, "invocation-trace", expectedAppUserID,
            )
            assertThat(resolution).isEqualTo(
                CheckpointResolution.NoAction(
                    CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT,
                    traceId = "invocation-trace",
                ),
            )
            assertThat(event.captured.traceId).isEqualTo("invocation-trace")
            assertThat(event.captured.identifier).isEqualTo("\$app_foregrounded")
            assertThat(event.captured.checkpointType).isEqualTo(CheckpointType.STANDARD)
            assertThat(event.captured.result).isEqualTo(CheckpointHitResult.UNKNOWN_CHECKPOINT)
            verify(exactly = 1) { mockEventsManager.track(any<CheckpointEvent>()) }
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `resolving an unconfigured checkpoint with an explicit type tracks a standard hit`() = runTest {
        val identifier = "\$app_foregrounded"
        val event = slot<CheckpointEvent>()
        every { mockEventsManager.track(capture(event)) } just Runs
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(identifier) } returns
            CheckpointRulesResolution.NotConfigured

        val resolution = purchases.internalResolveCheckpoint(identifier, emptyMap(), "invocation-trace", CheckpointType.STANDARD)

        assertThat(resolution).isEqualTo(
            CheckpointResolution.NoAction(
                CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT,
                traceId = "invocation-trace",
            ),
        )
        assertThat(event.captured.identifier).isEqualTo(identifier)
        assertThat(event.captured.checkpointType).isEqualTo(CheckpointType.STANDARD)
        assertThat(event.captured.result).isEqualTo(CheckpointHitResult.UNKNOWN_CHECKPOINT)
        val backendEvent = event.captured.toBackendStoredEvent(appUserId, "session").event
        val request = JsonProvider.defaultJson.encodeToString(EventsRequest(listOf(backendEvent)))
        assertThat(request)
            .contains("\"type\":\"checkpoint_hit\"")
            .contains("\"checkpoint_type\":\"standard\"")
        verify(exactly = 1) { mockEventsManager.track(any<CheckpointEvent>()) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `manual and automatic foreground checkpoints resolve different rules from the same config`() = runTest {
        val events = mutableListOf<CheckpointEvent>()
        every { mockEventsManager.track(any<FeatureEvent>()) } just Runs
        every { mockEventsManager.track(any<FeatureEvent>(), appUserId) } just Runs
        every { mockEventsManager.track(capture(events)) } just Runs
        every { mockCheckpointsConfigProvider.isCurrent(any()) } returns true
        coEvery { mockUiConfigProvider.getUiConfig() } returns mockk()
        coEvery { mockAudiencesConfigProvider.getAudiences() } returns mapOf("all" to Audience("all", "true"))

        val ruleByIdentifier = mapOf(
            "app_foregrounded" to CheckpointRule("custom-rule", "all", "custom-flow"),
            "\$app_foregrounded" to CheckpointRule("standard-rule", "all", "standard-flow"),
        )
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(any()) } answers {
            CheckpointRulesResolution.Found(CheckpointResponse(listOf(ruleByIdentifier.getValue(firstArg()))), 0)
        }
        for (rule in ruleByIdentifier.values) {
            val step = WorkflowStep(
                id = "ad",
                type = "ad",
                paramValues = mapOf(
                    "ad_identifier" to JsonPrimitive("ca-app-pub-1/2"),
                    "mediator" to JsonPrimitive("admob"),
                    "ad_format" to JsonPrimitive("rewarded"),
                ),
            )
            coEvery { mockWorkflowManager.getWorkflowBody(rule.workflowId) } returns
                PublishedWorkflow(
                    id = rule.workflowId,
                    displayName = rule.workflowId,
                    initialStepId = step.id,
                    steps = mapOf(step.id to step),
                    screens = emptyMap(),
                )
        }

        val orchestrator = purchases.purchasesOrchestrator
        orchestrator.state = orchestrator.state.copy(appInBackground = true)
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        val activity = mockk<Activity>(relaxed = true)
        CurrentActivityTracker.onActivityStarted(activity)
        val (manual, automatic) = try {
            orchestrator.onAppForegrounded()
            val foreground = purchases.internalCheckpointForegrounds.first()
            val expectedAppUserID = purchases.appUserID
            val manualResolution = purchases.internalResolveCheckpoint("app_foregrounded", emptyMap(), "custom-trace")
            val automaticResolution = purchases.internalResolveStandardCheckpoint(
                StandardCheckpointIdentifier.APP_FOREGROUNDED, foreground, "standard-trace", expectedAppUserID,
            )
            manualResolution to automaticResolution
        } finally {
            CurrentActivityTracker.onActivityStopped(activity)
        }

        assertThat((manual as CheckpointResolution.MatchedAd).checkpointRuleId).isEqualTo("custom-rule")
        assertThat((automatic as CheckpointResolution.MatchedAd).checkpointRuleId).isEqualTo("standard-rule")
        assertThat(events.map { it.identifier to it.checkpointType }).containsExactly(
            "app_foregrounded" to CheckpointType.CUSTOM,
            "\$app_foregrounded" to CheckpointType.STANDARD,
        )
        val request = EventsRequest(events.map { it.toBackendStoredEvent(appUserId, "session").event })
        val encoded = JsonProvider.defaultJson.encodeToString(request)
        assertThat(encoded)
            .contains("\"identifier\":\"app_foregrounded\",\"checkpoint_type\":\"custom\"")
            .contains("\"identifier\":\"\$app_foregrounded\",\"checkpoint_type\":\"standard\"")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `invalid checkpoint identifier and type pairs never look up rules or track a hit`() = runTest {
        val invalidPairs = listOf(
            "\$app_foregrounded" to CheckpointType.CUSTOM,
            "\$unknown" to CheckpointType.CUSTOM,
            "\$unknown" to CheckpointType.STANDARD,
            "app_foregrounded" to CheckpointType.STANDARD,
            "invalid.name" to CheckpointType.CUSTOM,
        )
        for ((identifier, type) in invalidPairs) {
            val error = runCatching {
                purchases.internalResolveCheckpoint(identifier, emptyMap(), "invalid-trace", type)
            }.exceptionOrNull()
            assertThat(error).isInstanceOf(PurchasesException::class.java)
            assertThat((error as PurchasesException).code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        }
        coVerify(exactly = 0) { mockCheckpointsConfigProvider.resolveCheckpoint(any()) }
        verify(exactly = 0) { mockEventsManager.track(any<CheckpointEvent>()) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `resolving checkpoint looks up and tracks the normalized identifier`() = runTest {
        val event = slot<CheckpointEvent>()
        every { mockEventsManager.track(capture(event)) } just Runs
        coEvery {
            mockCheckpointsConfigProvider.resolveCheckpoint("1onboarding_complete")
        } returns CheckpointRulesResolution.NotConfigured

        purchases.internalResolveCheckpoint(" 1Onboarding_Complete ", emptyMap(), traceId = "invocation-trace")

        coVerify(exactly = 1) { mockCheckpointsConfigProvider.resolveCheckpoint("1onboarding_complete") }
        assertThat(event.captured.identifier).isEqualTo("1onboarding_complete")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `resolving checkpoint tracks the hit after resolving`() = runTest {
        every { mockEventsManager.track(any<CheckpointEvent>()) } just Runs
        coEvery {
            mockCheckpointsConfigProvider.resolveCheckpoint("onboarding_complete")
        } coAnswers {
            verify(exactly = 0) { mockEventsManager.track(any<CheckpointEvent>()) }
            CheckpointRulesResolution.NotConfigured
        }

        purchases.internalResolveCheckpoint("onboarding_complete", emptyMap(), traceId = "invocation-trace")

        verify(exactly = 1) { mockEventsManager.track(any<CheckpointEvent>()) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `resolving checkpoint tracks nothing when resolution throws`() = runTest {
        every { mockEventsManager.track(any<CheckpointEvent>()) } just Runs

        // "f0rc3_3rr0r" is the resolver's simulated-error hook, the only path that throws.
        assertThatThrownBy {
            runBlocking { purchases.internalResolveCheckpoint("f0rc3_3rr0r", emptyMap(), traceId = "invocation-trace") }
        }.isInstanceOf(PurchasesException::class.java)

        verify(exactly = 0) { mockEventsManager.track(any<CheckpointEvent>()) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `internal product entitlement mapping is the cached one`() {
        val mapping = ProductEntitlementMapping(
            mapOf("monthly" to ProductEntitlementMapping.Mapping("monthly", null, listOf("pro"))),
        )
        every { mockCache.getProductEntitlementMapping() } returns mapping

        assertThat(purchases.internalProductEntitlementMapping()).isSameAs(mapping)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `internal product entitlement mapping is null when none is cached`() {
        every { mockCache.getProductEntitlementMapping() } returns null

        assertThat(purchases.internalProductEntitlementMapping()).isNull()
    }

    @Test
    fun `track purchase initiated event caches it`() {
        val event = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.PURCHASE_INITIATED
        }
        every { mockEventsManager.track(event) } just Runs
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isFalse
        purchases.track(event)
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isTrue
    }

    @Test
    fun `track purchase error event clears cache`() {
        every { mockEventsManager.track(any<FeatureEvent>()) } just Runs
        val purchaseInitiatedEvent = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.PURCHASE_INITIATED
        }
        val purchaseErrorEvent = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.PURCHASE_ERROR
        }
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isFalse
        purchases.track(purchaseInitiatedEvent)
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isTrue
        purchases.track(purchaseErrorEvent)
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isFalse
    }

    @Test
    fun `track cancel event clears cache`() {
        every { mockEventsManager.track(any<FeatureEvent>()) } just Runs
        val purchaseInitiatedEvent = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.PURCHASE_INITIATED
        }
        val cancelEvent = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.CANCEL
        }
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isFalse
        purchases.track(purchaseInitiatedEvent)
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isTrue
        purchases.track(cancelEvent)
        assertThat(paywallPresentedCache.hasCachedPurchaseInitiatedData()).isFalse
    }

    @Test
    fun `track event tracks event`() {
        val event = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.IMPRESSION
        }
        every { mockEventsManager.track(event) } just Runs

        purchases.track(event)
        verify(exactly = 1) { mockEventsManager.track(event) }
    }

    @Test
    fun `track notifies listener if set`() {
        val trackedEvents = mutableListOf<FeatureEvent>()
        purchases.trackedEventListener = TrackedEventListener {
            trackedEvents.add(it)
        }
        val event = mockk<PaywallEvent>().apply {
            every { type } returns PaywallEventType.PURCHASE_INITIATED
        }
        every { mockEventsManager.track(event) } just Runs
        purchases.track(event)

        assertThat(trackedEvents).containsExactly(event)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `setting debugEventListener on Purchases propagates to EventManager`() {
        purchases.debugEventListener = DebugEventListener { }
        verify(exactly = 1) {
            mockEventsManager.debugEventListener = any()
        }
    }

    // endregion track events

    // region trackCustomPaywallImpression presented offering context resolution

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `trackCustomPaywallImpression derives context from cached current offering`() {
        val context = PresentedOfferingContext(
            offeringIdentifier = "current_offering",
            placementIdentifier = "home_banner",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 3, ruleId = "rule_abc123"),
        )
        val offering = makeOfferingWithContext(identifier = "current_offering", context = context)
        every { mockOfferingsManager.cachedOfferings } returns Offerings(
            current = offering,
            all = mapOf(offering.identifier to offering),
        )
        val capturedEvent = slot<CustomPaywallEvent>()
        every { mockEventsManager.track(capture(capturedEvent)) } just Runs

        purchases.trackCustomPaywallImpression(CustomPaywallImpressionParams(paywallId = "pw"))

        val data = (capturedEvent.captured as CustomPaywallEvent.Impression).data
        assertThat(data.offeringId).isEqualTo("current_offering")
        assertThat(data.placementIdentifier).isEqualTo("home_banner")
        assertThat(data.targetingRevision).isEqualTo(3)
        assertThat(data.targetingRuleId).isEqualTo("rule_abc123")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Suppress("DEPRECATION")
    @Test
    fun `trackCustomPaywallImpression derives context from cached offering matching passed id`() {
        val currentContext = PresentedOfferingContext(
            offeringIdentifier = "current_offering",
            placementIdentifier = "current_placement",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 1, ruleId = "current_rule"),
        )
        val otherContext = PresentedOfferingContext(
            offeringIdentifier = "other_offering",
            placementIdentifier = "other_placement",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 5, ruleId = "other_rule"),
        )
        val currentOffering = makeOfferingWithContext("current_offering", currentContext)
        val otherOffering = makeOfferingWithContext("other_offering", otherContext)
        every { mockOfferingsManager.cachedOfferings } returns Offerings(
            current = currentOffering,
            all = mapOf(
                currentOffering.identifier to currentOffering,
                otherOffering.identifier to otherOffering,
            ),
        )
        val capturedEvent = slot<CustomPaywallEvent>()
        every { mockEventsManager.track(capture(capturedEvent)) } just Runs

        purchases.trackCustomPaywallImpression(
            CustomPaywallImpressionParams(paywallId = "pw", offeringId = "other_offering"),
        )

        val data = (capturedEvent.captured as CustomPaywallEvent.Impression).data
        assertThat(data.offeringId).isEqualTo("other_offering")
        assertThat(data.placementIdentifier).isEqualTo("other_placement")
        assertThat(data.targetingRevision).isEqualTo(5)
        assertThat(data.targetingRuleId).isEqualTo("other_rule")
    }

    @Suppress("DEPRECATION")
    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `trackCustomPaywallImpression leaves context null when passed id not in cache`() {
        val currentContext = PresentedOfferingContext(
            offeringIdentifier = "current_offering",
            placementIdentifier = "current_placement",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 1, ruleId = "current_rule"),
        )
        val currentOffering = makeOfferingWithContext("current_offering", currentContext)
        every { mockOfferingsManager.cachedOfferings } returns Offerings(
            current = currentOffering,
            all = mapOf(currentOffering.identifier to currentOffering),
        )
        val capturedEvent = slot<CustomPaywallEvent>()
        every { mockEventsManager.track(capture(capturedEvent)) } just Runs

        purchases.trackCustomPaywallImpression(
            CustomPaywallImpressionParams(paywallId = "pw", offeringId = "unknown_offering"),
        )

        val data = (capturedEvent.captured as CustomPaywallEvent.Impression).data
        assertThat(data.offeringId).isEqualTo("unknown_offering")
        assertThat(data.placementIdentifier).isNull()
        assertThat(data.targetingRevision).isNull()
        assertThat(data.targetingRuleId).isNull()
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `trackCustomPaywallImpression uses passed offering context`() {
        val cachedContext = PresentedOfferingContext(
            offeringIdentifier = "current_offering",
            placementIdentifier = "cached_placement",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 1, ruleId = "cached_rule"),
        )
        val cachedOffering = makeOfferingWithContext("current_offering", cachedContext)
        every { mockOfferingsManager.cachedOfferings } returns Offerings(
            current = cachedOffering,
            all = mapOf(cachedOffering.identifier to cachedOffering),
        )

        val passedContext = PresentedOfferingContext(
            offeringIdentifier = "passed_offering",
            placementIdentifier = "passed_placement",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 7, ruleId = "passed_rule"),
        )
        val passedOffering = makeOfferingWithContext("passed_offering", passedContext)
        val capturedEvent = slot<CustomPaywallEvent>()
        every { mockEventsManager.track(capture(capturedEvent)) } just Runs

        purchases.trackCustomPaywallImpression(
            CustomPaywallImpressionParams(paywallId = "pw", offering = passedOffering),
        )

        val data = (capturedEvent.captured as CustomPaywallEvent.Impression).data
        assertThat(data.offeringId).isEqualTo("passed_offering")
        assertThat(data.placementIdentifier).isEqualTo("passed_placement")
        assertThat(data.targetingRevision).isEqualTo(7)
        assertThat(data.targetingRuleId).isEqualTo("passed_rule")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `trackCustomPaywallImpression leaves context null when cached offering has no context`() {
        val offering = makeOfferingWithContext(
            identifier = "current_offering",
            context = PresentedOfferingContext("current_offering"),
        )
        every { mockOfferingsManager.cachedOfferings } returns Offerings(
            current = offering,
            all = mapOf(offering.identifier to offering),
        )
        val capturedEvent = slot<CustomPaywallEvent>()
        every { mockEventsManager.track(capture(capturedEvent)) } just Runs

        purchases.trackCustomPaywallImpression(CustomPaywallImpressionParams(paywallId = "pw"))

        val data = (capturedEvent.captured as CustomPaywallEvent.Impression).data
        assertThat(data.offeringId).isEqualTo("current_offering")
        assertThat(data.placementIdentifier).isNull()
        assertThat(data.targetingRevision).isNull()
        assertThat(data.targetingRuleId).isNull()
    }

    private fun makeOfferingWithContext(
        identifier: String,
        context: PresentedOfferingContext,
    ): Offering {
        val storeProduct = stubStoreProduct("monthly_$identifier")
        val packageObject = Package(
            identifier = "\$rc_monthly",
            packageType = PackageType.MONTHLY,
            product = storeProduct,
            presentedOfferingContext = context,
        )
        return Offering(
            identifier = identifier,
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(packageObject),
        )
    }

    @Test
    fun `trackCustomPaywallImpression preserves workflow context from the passed offering`() {
        every { mockOfferingsManager.cachedOfferings } returns null
        val context = PresentedOfferingContext("flow_offering")
            .copyWithWorkflowContext("wrapper", "embedded-step", "blob-ref")
            .copyWithCheckpointIdentifier("checkpoint")
            .copyWithTraceId("trace-id")
        val offering = makeOfferingWithContext("flow_offering", context)
        val capturedEvent = slot<CustomPaywallEvent>()
        every { mockEventsManager.track(capture(capturedEvent)) } just Runs

        purchases.trackCustomPaywallImpression(CustomPaywallImpressionParams("pw", offering))

        val data = (capturedEvent.captured as CustomPaywallEvent.Impression).data
        assertThat(data.offeringId).isEqualTo("flow_offering")
        assertThat(data.workflowId).isEqualTo("wrapper")
        assertThat(data.stepId).isEqualTo("embedded-step")
        assertThat(data.blobRef).isEqualTo("blob-ref")
    }

    // endregion trackCustomPaywallImpression presented offering context resolution

    @Test
    fun `Setting platform info sets it in the AppConfig when configuring the SDK`() {
        val expected = PlatformInfo("flavor", "version")
        Purchases.platformInfo = expected
        Purchases.configure(PurchasesConfiguration.Builder(mockContext, "api").build())
        assertThat(Purchases.sharedInstance.purchasesOrchestrator.appConfig.platformInfo).isEqualTo(expected)
    }

    @Test
    fun `Setting proxy URL info sets it in the HttpClient when configuring the SDK`() {
        val expected = URL("https://a-proxy.com")
        Purchases.proxyURL = expected
        Purchases.configure(PurchasesConfiguration.Builder(mockContext, "api").build())
        assertThat(Purchases.sharedInstance.purchasesOrchestrator.appConfig.baseURL).isEqualTo(expected)
    }

    @Test
    fun `Setting observer mode on sets finish transactions to false`() {
        val builder = PurchasesConfiguration.Builder(mockContext, "api").observerMode(true)
        Purchases.configure(builder.build())
        assertThat(Purchases.sharedInstance.purchasesOrchestrator.appConfig.finishTransactions).isFalse()
    }

    @Test
    fun `Setting observer mode off sets finish transactions to true`() {
        val builder = PurchasesConfiguration.Builder(mockContext, "api").observerMode(false)
        Purchases.configure(builder.build())
        assertThat(Purchases.sharedInstance.purchasesOrchestrator.appConfig.finishTransactions).isTrue()
    }

    @Test
    fun `Setting store in the configuration sets it on the Purchases instance`() {
        val builder = PurchasesConfiguration.Builder(mockContext, "api").store(Store.PLAY_STORE)
        Purchases.configure(builder.build())
        assertThat(Purchases.sharedInstance.store).isEqualTo(Store.PLAY_STORE)
    }

    // region getAmazonLWAConsentStatus

    @Test
    fun `getAmazonLWAConsentStatus returns success`() {
        every {
            mockBillingAbstract.getAmazonLWAConsentStatus(
                onSuccess = captureLambda(),
                onError = any()
            )
        } answers {
            lambda<(AmazonLWAConsentStatus) -> Unit>().captured.also {
                it.invoke(AmazonLWAConsentStatus.CONSENTED)
            }
        }

        var exception: PurchasesError? = null
        var onErrorCalled = false
        purchases.getAmazonLWAConsentStatusWith(
            onSuccess = {
                assertThat(it).isEqualTo(AmazonLWAConsentStatus.CONSENTED)
            },
            onError = {
                fail("should be success")
            }
        )
        assertThat(onErrorCalled).isFalse()
        assertThat(exception).isNull()
    }

    @Test
    fun `getAmazonLWAConsentStatus returns error`() {
        val error = PurchasesError(PurchasesErrorCode.StoreProblemError, "Store Problem Error")
        every {
            mockBillingAbstract.getAmazonLWAConsentStatus(
                onSuccess = any(),
                onError = captureLambda()
            )
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.also {
                it.invoke(error)
            }
        }

        var exception: PurchasesError? = null
        var onErrorCalled = false
        purchases.getAmazonLWAConsentStatusWith(
            onSuccess = {
                fail("should be an error")
            },
            onError = {
                onErrorCalled = true
                exception = it
            }
        )
        assertThat(onErrorCalled).isTrue()
        assertThat(exception).isEqualTo(error)
    }

    @Test
    fun `getCustomerCenterData returns data from backend on success`() {
        val expectedData = CustomerCenterConfigData(
            screens = emptyMap(),
            appearance = CustomerCenterConfigData.Appearance(),
            localization = CustomerCenterConfigData.Localization(
                locale = "en",
                localizedStrings = emptyMap(),
            ),
            support = CustomerCenterConfigData.Support(
                email = "",
                supportTickets = CustomerCenterConfigData.Support.SupportTickets(),
            ),
        )

        every {
            mockBackend.getCustomerCenterConfig(
                appUserID = appUserId,
                onSuccessHandler = captureLambda(),
                onErrorHandler = any(),
            )
        } answers {
            lambda<(CustomerCenterConfigData) -> Unit>().captured.invoke(expectedData)
        }

        var receivedData: CustomerCenterConfigData? = null
        purchases.getCustomerCenterConfigData(object : GetCustomerCenterConfigCallback {
            override fun onError(error: PurchasesError) {
                fail("should be success")
            }

            override fun onSuccess(customerCenterConfig: CustomerCenterConfigData) {
                receivedData = customerCenterConfig
            }
        })

        assertThat(receivedData).isEqualTo(expectedData)
    }

    @Test
    fun `getCustomerCenterData returns error from backend on error`() {
        val expectedError = PurchasesError(PurchasesErrorCode.UnknownBackendError, "Unknown backend error")

        every {
            mockBackend.getCustomerCenterConfig(
                appUserID = appUserId,
                onSuccessHandler = any(),
                onErrorHandler = captureLambda(),
            )
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.also {
                it.invoke(expectedError)
            }
        }

        var receivedError: PurchasesError? = null
        purchases.getCustomerCenterConfigData(object : GetCustomerCenterConfigCallback {
            override fun onError(error: PurchasesError) {
                receivedError = error
            }

            override fun onSuccess(customerCenterConfig: CustomerCenterConfigData) {
                fail("should be error")
            }
        })

        assertThat(receivedError).isEqualTo(expectedError)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `getRewardVerificationResult returns result from backend on success`() {
        val expectedResult = RewardVerificationPollStatus.Verified(VerifiedReward.VirtualCurrency(code = "coins", amount = 10), customerInfo = null)
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = null,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(RewardVerificationPollStatus) -> Unit>().captured.invoke(expectedResult)
        }

        var receivedResult: RewardVerificationPollStatus? = null
        purchases.getRewardVerificationResult(
            clientTransactionId = "ct_1",
            appUserID = appUserId,
            adUnitId = null,
            callback = object : GetRewardVerificationResultCallback {
                override fun onReceived(result: RewardVerificationPollStatus) {
                    receivedResult = result
                }

                override fun onError(error: RewardVerificationError) {
                    fail("should be success")
                }
            },
        )

        assertThat(receivedResult).isEqualTo(expectedResult)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `getRewardVerificationResult requests the given app user id`() {
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = "other-user",
                clientTransactionId = "ct_1",
                adUnitId = null,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(RewardVerificationPollStatus) -> Unit>().captured.invoke(RewardVerificationPollStatus.PENDING)
        }

        var receivedResult: RewardVerificationPollStatus? = null
        purchases.getRewardVerificationResult(
            clientTransactionId = "ct_1",
            appUserID = "other-user",
            adUnitId = null,
            callback = object : GetRewardVerificationResultCallback {
                override fun onReceived(result: RewardVerificationPollStatus) {
                    receivedResult = result
                }

                override fun onError(error: RewardVerificationError) {
                    fail("should be success")
                }
            },
        )

        assertThat(receivedResult).isEqualTo(RewardVerificationPollStatus.PENDING)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `generateRewardVerificationToken builds custom data with impression id and unique transaction id`() {
        val token = purchases.generateRewardVerificationToken(impressionId = "imp-1")

        val payload = JSONObject(token.customData)
        assertThat(payload.getString("api_key")).isEqualTo(purchases.purchasesOrchestrator.currentConfiguration.apiKey)
        assertThat(payload.getString("client_transaction_id")).isEqualTo(token.clientTransactionId)
        assertThat(payload.getString("impression_id")).isEqualTo("imp-1")
        assertThat(token.clientTransactionId).isNotBlank()
        assertThat(token.appUserID).isEqualTo(appUserId)

        // Each call mints a distinct client transaction id so concurrent verifications don't collide.
        assertThat(purchases.generateRewardVerificationToken(impressionId = "imp-1").clientTransactionId)
            .isNotEqualTo(token.clientTransactionId)
    }

    @Test
    fun `pollRewardVerification invalidates virtual currencies cache on verified virtual currency reward`() {
        every { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() } returns Unit

        val result = runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ -> Outcome.Verified(PollReward.VirtualCurrency(code = "gems", amount = 5), moreRewards = emptyList(), customerInfo = null) },
            )
        }

        assertThat(result.verifiedReward).isEqualTo(PollReward.VirtualCurrency(code = "gems", amount = 5))
        verify(exactly = 1) { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() }
    }

    @Test
    fun `pollRewardVerification does not invalidate virtual currencies cache on non virtual currency reward`() {
        runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ -> Outcome.Verified(PollReward.NoReward, moreRewards = emptyList(), customerInfo = null) },
            )
            purchases.pollRewardVerification(
                clientTransactionId = "ct_2",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ -> Outcome.Failed.ExhaustedWhilePending },
            )
        }

        verify(exactly = 0) { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `awaitPollRewardVerification polls the backend and returns the verified reward`() = runTest {
        mockVerifiedVirtualCurrencyRewardBackend()
        every { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() } returns Unit

        val result = purchases.awaitPollRewardVerification("ct_1")

        assertThat(result.verifiedReward).isEqualTo(PollReward.VirtualCurrency(code = "coins", amount = 10))
        verify(exactly = 1) { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `awaitPollRewardVerification forwards the tracking metadata ad unit id to the backend`() = runTest {
        every { mockAdEventsManager.track(any()) } returns Unit
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = "ad-unit-999",
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(RewardVerificationPollStatus) -> Unit>().captured.invoke(
                RewardVerificationPollStatus.Verified(VerifiedReward.NoReward, customerInfo = null),
            )
        }

        val result = purchases.awaitPollRewardVerification("ct_1", testTrackingMetadata)

        assertThat(result.verifiedReward).isEqualTo(PollReward.NoReward)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `reward verification poll launcher delivers the result to the callback`() {
        val launcher = RewardVerificationPollLauncher(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        val expected = PollResult.verified(PollReward.VirtualCurrency(code = "coins", amount = 10))

        var delivered: PollResult? = null
        launcher.launch(poll = { expected }, onCompleted = { delivered = it })
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(delivered?.verifiedReward).isEqualTo(PollReward.VirtualCurrency(code = "coins", amount = 10))
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `closing the reward verification poll launcher cancels an in-flight poll`() {
        val launcher = RewardVerificationPollLauncher(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        val gate = CompletableDeferred<PollResult>()

        var delivered: PollResult? = null
        launcher.launch(poll = { gate.await() }, onCompleted = { delivered = it })

        launcher.close()
        gate.complete(PollResult.verified(PollReward.VirtualCurrency(code = "coins", amount = 10)))
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(delivered).isNull()
    }

    @Test
    fun `pollRewardVerification invalidates virtual currencies cache for a reward in moreRewards`() {
        every { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() } returns Unit

        runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ ->
                    Outcome.Verified(
                        reward = PollReward.NoReward,
                        moreRewards = listOf(PollReward.VirtualCurrency(code = "gems", amount = 5)),
                        customerInfo = null,
                    )
                },
            )
        }

        verify(exactly = 1) { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() }
    }

    @Test
    fun `pollRewardVerification does not fetch customer info on entitlement reward without inline customer info`() {
        val result = runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ ->
                    Outcome.Verified(
                        reward = PollReward.Entitlement(identifier = "pro", expiresAt = Date(1_800_000_000_000L)),
                        moreRewards = emptyList(),
                        customerInfo = null,
                    )
                },
            )
        }

        assertThat(result.failed).isFalse
        verify(exactly = 0) {
            mockCustomerInfoHelper.retrieveCustomerInfo(any(), any(), any(), any(), any(), any())
        }
        verify(exactly = 0) { mockCustomerInfoUpdateHandler.cacheAndNotifyListeners(any(), any()) }
    }

    @Test
    fun `pollRewardVerification caches customer info from the poll on entitlement reward`() {
        val customerInfo = createCustomerInfo(Responses.validFullPurchaserResponse)
        every { mockOfflineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId) } just Runs

        val result = runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ ->
                    Outcome.Verified(
                        reward = PollReward.Entitlement(identifier = "pro", expiresAt = Date(1_800_000_000_000L)),
                        moreRewards = emptyList(),
                        customerInfo = customerInfo,
                    )
                },
            )
        }

        assertThat(result.failed).isFalse
        verifyOrder {
            mockOfflineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId)
            mockCustomerInfoUpdateHandler.cacheAndNotifyListeners(customerInfo, appUserId)
        }
        verify(exactly = 0) {
            mockCustomerInfoHelper.retrieveCustomerInfo(any(), any(), any(), any(), any(), any())
        }
    }

    @Test
    fun `pollRewardVerification caches customer info under the user it was polled for`() {
        val customerInfo = createCustomerInfo(Responses.validFullPurchaserResponse)
        every { mockOfflineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId) } just Runs
        var receivedAppUserID: String? = null

        runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, polledAppUserID ->
                    receivedAppUserID = polledAppUserID
                    every { mockIdentityManager.currentAppUserID } returns "other-user"
                    Outcome.Verified(
                        reward = PollReward.Entitlement(identifier = "pro", expiresAt = Date(1_800_000_000_000L)),
                        moreRewards = emptyList(),
                        customerInfo = customerInfo,
                    )
                },
            )
        }

        assertThat(receivedAppUserID).isEqualTo(appUserId)
        verify { mockOfflineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId) }
        verify(exactly = 1) { mockCustomerInfoUpdateHandler.cacheAndNotifyListeners(customerInfo, appUserId) }
        verify(exactly = 0) { mockCustomerInfoUpdateHandler.cacheAndNotifyListeners(any(), "other-user") }
    }

    private val testTrackingMetadata = RewardedAdTrackingMetadata(
        networkName = "Google AdMob",
        mediatorName = AdMediatorName.AD_MOB,
        adFormat = AdFormat.REWARDED,
        placement = "rewarded_video",
        adUnitId = "ad-unit-999",
        impressionId = "impression-789",
    )

    @OptIn(InternalRevenueCatAPI::class)
    private fun pollWithTracking(poll: suspend (String, String) -> Outcome): List<AdEvent> {
        val trackedEvents = mutableListOf<AdEvent>()
        every { mockAdEventsManager.track(any()) } answers { trackedEvents.add(firstArg<AdEvent>()) }
        every { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() } returns Unit
        runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = testTrackingMetadata,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = poll,
            )
        }
        return trackedEvents
    }

    @Test
    fun `pollRewardVerification with tracking metadata fires earned then verified when nothing is granted`() {
        val tracked = pollWithTracking { _, _ -> Outcome.Verified(PollReward.NoReward, moreRewards = emptyList(), customerInfo = null) }

        assertThat(tracked).hasSize(2)
        assertThat(tracked[0]).isInstanceOf(AdEvent.RewardEarnedUnverified::class.java)
        assertThat(tracked[1]).isInstanceOf(AdEvent.RewardVerified::class.java)
    }

    @Test
    fun `pollRewardVerification with tracking metadata fires one granted event for a single reward`() {
        val tracked = pollWithTracking { _, _ ->
            Outcome.Verified(PollReward.VirtualCurrency(code = "gems", amount = 5), moreRewards = emptyList(), customerInfo = null)
        }

        assertThat(tracked).hasSize(3)
        assertThat(tracked[0]).isInstanceOf(AdEvent.RewardEarnedUnverified::class.java)
        assertThat(tracked[1]).isInstanceOf(AdEvent.RewardVerified::class.java)
        val granted = tracked[2] as AdEvent.RewardGranted
        assertThat(granted.reward).isEqualTo(VerifiedReward.VirtualCurrency(code = "gems", amount = 5))
    }

    @Test
    fun `pollRewardVerification with tracking metadata fires one granted event per reward on multi-grant`() {
        val tracked = pollWithTracking { _, _ ->
            Outcome.Verified(
                reward = PollReward.VirtualCurrency(code = "gems", amount = 5),
                moreRewards = listOf(PollReward.Entitlement(identifier = "pro", expiresAt = Date(1_800_000_000_000L))),
                customerInfo = null,
            )
        }

        assertThat(tracked).hasSize(4)
        val grantedRewards = tracked.filterIsInstance<AdEvent.RewardGranted>().map { it.reward }
        assertThat(grantedRewards).containsExactly(
            VerifiedReward.VirtualCurrency(code = "gems", amount = 5),
            VerifiedReward.Entitlement(identifier = "pro", expiresAt = Date(1_800_000_000_000L)),
        )
    }

    @Test
    fun `pollRewardVerification with tracking metadata fires failed to verify with the mapped reason`() {
        val tracked = pollWithTracking { _, _ -> Outcome.Failed.BackendRejected("rejected", "no_reward_rule") }

        assertThat(tracked).hasSize(2)
        assertThat(tracked[0]).isInstanceOf(AdEvent.RewardEarnedUnverified::class.java)
        val failed = tracked[1] as AdEvent.RewardFailedToVerify
        assertThat(failed.failureReason.value).isEqualTo("no_reward_rule")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `pollRewardVerification tracks failed to verify with Cancelled reason when poll is cancelled`() {
        val tracked = mutableListOf<AdEvent>()
        every { mockAdEventsManager.track(any()) } answers { tracked.add(firstArg<AdEvent>()) }

        assertThatThrownBy {
            runBlocking {
                purchases.pollRewardVerification(
                    clientTransactionId = "ct_1",
                    trackingMetadata = testTrackingMetadata,
                    captureMethod = AdCaptureMethod.MANUAL,
                    poll = { _, _ -> throw CancellationException() },
                )
            }
        }.isInstanceOf(CancellationException::class.java)

        assertThat(tracked).hasSize(2)
        assertThat(tracked[0]).isInstanceOf(AdEvent.RewardEarnedUnverified::class.java)
        val failed = tracked[1] as AdEvent.RewardFailedToVerify
        assertThat(failed.failureReason).isEqualTo(AdRewardFailureReason.Cancelled)
    }

    @Test
    fun `pollRewardVerification tracks nothing when trackingMetadata is absent`() {
        every { mockAdEventsManager.track(any()) } just Runs
        every { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() } returns Unit

        runBlocking {
            purchases.pollRewardVerification(
                clientTransactionId = "ct_1",
                trackingMetadata = null,
                captureMethod = AdCaptureMethod.MANUAL,
                poll = { _, _ -> Outcome.Verified(PollReward.VirtualCurrency(code = "gems", amount = 5), moreRewards = emptyList(), customerInfo = null) },
            )
        }

        verify(exactly = 0) { mockAdEventsManager.track(any<AdEvent.RewardEarnedUnverified>()) }
        verify(exactly = 0) { mockAdEventsManager.track(any<AdEvent.RewardVerified>()) }
        verify(exactly = 0) { mockAdEventsManager.track(any<AdEvent.RewardGranted>()) }
    }

    @Test
    fun `reward verification grants the reward while ad event recording is disabled`() = runBlocking {
        purchases.adTracker.isEnabled = false
        every { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() } just Runs

        val result = purchases.pollRewardVerification(
            clientTransactionId = "ct_1",
            trackingMetadata = testTrackingMetadata,
            captureMethod = AdCaptureMethod.MANUAL,
            poll = { _, _ ->
                Outcome.Verified(
                    reward = PollReward.VirtualCurrency(code = "gems", amount = 5),
                    moreRewards = emptyList(),
                    customerInfo = null,
                )
            },
        )

        assertThat(result.verifiedReward).isEqualTo(PollReward.VirtualCurrency(code = "gems", amount = 5))
        verify(exactly = 1) { mockVirtualCurrencyManager.invalidateVirtualCurrenciesCache() }
        verify(exactly = 0) { mockAdEventsManager.track(any()) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    private fun mockVerifiedVirtualCurrencyRewardBackend() {
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = null,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(RewardVerificationPollStatus) -> Unit>().captured.invoke(
                RewardVerificationPollStatus.Verified(VerifiedReward.VirtualCurrency(code = "coins", amount = 10), customerInfo = null),
            )
        }
    }
    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `getRewardVerificationResult returns error from backend on error`() {
        val expectedError = PurchasesError(PurchasesErrorCode.UnknownBackendError, "Unknown backend error")
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = null,
                onSuccess = any(),
                onError = captureLambda(),
            )
        } answers {
            lambda<(RewardVerificationError) -> Unit>().captured.invoke(
                RewardVerificationError(expectedError, false),
            )
        }

        var receivedError: PurchasesError? = null
        purchases.getRewardVerificationResult(
            clientTransactionId = "ct_1",
            appUserID = appUserId,
            adUnitId = null,
            callback = object : GetRewardVerificationResultCallback {
                override fun onReceived(result: RewardVerificationPollStatus) {
                    fail("should be error")
                }

                override fun onError(error: RewardVerificationError) {
                    receivedError = error.error
                }
            },
        )

        assertThat(receivedError).isEqualTo(expectedError)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `awaitGetRewardVerificationResult returns backend result`() = runTest {
        val expectedResult = RewardVerificationPollStatus.PENDING
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = null,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(RewardVerificationPollStatus) -> Unit>().captured.invoke(expectedResult)
        }

        val result = purchases.awaitGetRewardVerificationResult(clientTransactionId = "ct_1")

        assertThat(result).isEqualTo(expectedResult)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `awaitGetRewardVerificationResult forwards ad unit id to backend`() = runTest {
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = "ad_unit_1",
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(RewardVerificationPollStatus) -> Unit>().captured.invoke(RewardVerificationPollStatus.PENDING)
        }

        val result = purchases.awaitGetRewardVerificationResult(clientTransactionId = "ct_1", adUnitId = "ad_unit_1")

        assertThat(result).isEqualTo(RewardVerificationPollStatus.PENDING)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `awaitGetRewardVerificationResult throws backend error`() = runTest {
        val expectedError = PurchasesError(PurchasesErrorCode.UnknownBackendError, "Unknown backend error")
        every {
            mockBackend.getRewardVerificationResult(
                appUserID = appUserId,
                clientTransactionId = "ct_1",
                adUnitId = null,
                onSuccess = any(),
                onError = captureLambda(),
            )
        } answers {
            lambda<(RewardVerificationError) -> Unit>().captured.invoke(
                RewardVerificationError(expectedError, false),
            )
        }

        val thrown = runCatching {
            purchases.awaitGetRewardVerificationResult(clientTransactionId = "ct_1")
        }.exceptionOrNull()

        assertThat(thrown).isInstanceOf(PurchasesException::class.java)
        assertThat((thrown as PurchasesException).error).isEqualTo(expectedError)
    }

    // region parseAsWebPurchaseRedemption

    @Test
    fun `parseAsWebPurchaseRedemption returns value if a valid web purchase redemption link`() {
        val redemptionLink = Purchases.parseAsWebPurchaseRedemption("rc-1111://redeem_web_purchase?redemption_token=1234")
        assertThat(redemptionLink).isNotNull
    }

    @Test
    fun `parseAsWebPurchaseRedemption does not return value if not a web purchase redemption link`() {
        val redemptionLink = Purchases.parseAsWebPurchaseRedemption("rc-1111://another_link?redemption_token=1234")
        assertThat(redemptionLink).isNull()
    }

    @Test
    fun `parseAsWebPurchaseRedemption does not return value if not a link`() {
        val redemptionLink = Purchases.parseAsWebPurchaseRedemption("invalid_link")
        assertThat(redemptionLink).isNull()
    }

    // endregion parseAsWebPurchaseRedemption

    // region redeemWebPurchase

    @Test
    fun `redeemWebPurchase is successful if helper returns success`() {
        val redemptionLink = WebPurchaseRedemption("redemption_token")
        val slot = slot<RedeemWebPurchaseListener>()
        every { mockWebPurchasesRedemptionHelper.handleRedeemWebPurchase(redemptionLink, capture(slot)) } answers {
            slot.captured.handleResult(RedeemWebPurchaseListener.Result.Success(mockInfo))
        }
        var result: RedeemWebPurchaseListener.Result? = null
        purchases.redeemWebPurchase(redemptionLink) {
            result = it
        }
        assertThat(result).isEqualTo(RedeemWebPurchaseListener.Result.Success(mockInfo))
    }

    @Test
    fun `redeemWebPurchase errors if helper returns error`() {
        val redemptionLink = WebPurchaseRedemption("redemption_token")
        val slot = slot<RedeemWebPurchaseListener>()
        val expectedError = PurchasesError(PurchasesErrorCode.UnknownBackendError)
        every { mockWebPurchasesRedemptionHelper.handleRedeemWebPurchase(redemptionLink, capture(slot)) } answers {
            slot.captured.handleResult(RedeemWebPurchaseListener.Result.Error(expectedError))
        }
        var result: RedeemWebPurchaseListener.Result? = null
        purchases.redeemWebPurchase(redemptionLink) {
            result = it
        }
        assertThat(result).isEqualTo(RedeemWebPurchaseListener.Result.Error(expectedError))
    }

    // endregion redeemWebPurchase

    // region showManageSubscriptions

    // These tests assert on the Intent handed to Context.startActivity. Whether a real device
    // actually resolves that Intent to the Play Store app cannot be covered here, since it depends
    // on which packages are installed. That part is verified manually on an emulator running a
    // Play Store system image: tapping "Show manage subscriptions" in paywall-tester's App Info
    // screen opens the Google Play Subscriptions page and onSuccess is reported.

    @Test
    fun `showManageSubscriptions opens management URL from CustomerInfo`() {
        every { mockInfo.managementURL } returns Uri.parse("https://billing.stripe.com/portal/session/1234")

        val context = mockk<Context>(relaxed = true)
        val intentSlot = slot<Intent>()
        every { context.startActivity(capture(intentSlot)) } just Runs

        purchases.showManageSubscriptions(context)

        assertThat(intentSlot.captured.data.toString()).isEqualTo("https://billing.stripe.com/portal/session/1234")
        assertThat(intentSlot.captured.action).isEqualTo(Intent.ACTION_VIEW)
    }

    @Test
    fun `showManageSubscriptions opens the management page in a new task`() {
        every { mockInfo.managementURL } returns Uri.parse("https://app.revenuecat.com/manage")

        val context = mockk<Context>(relaxed = true)
        val intentSlot = slot<Intent>()
        every { context.startActivity(capture(intentSlot)) } just Runs

        purchases.showManageSubscriptions(context)

        assertThat(intentSlot.captured.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
            .isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun `showManageSubscriptions uses store default URL when CustomerInfo has no management URL`() {
        every { mockInfo.managementURL } returns null

        val context = mockk<Context>(relaxed = true)
        val intentSlot = slot<Intent>()
        every { context.startActivity(capture(intentSlot)) } just Runs

        purchases.showManageSubscriptions(context)

        assertThat(intentSlot.captured.data.toString()).isEqualTo(Constants.GOOGLE_PLAY_MANAGEMENT_URL)
    }

    @Test
    fun `showManageSubscriptions uses Amazon store default URL when configured store is Amazon`() {
        buildPurchases(anonymous = false, store = Store.AMAZON)
        every { mockInfo.managementURL } returns null

        val context = mockk<Context>(relaxed = true)
        val intentSlot = slot<Intent>()
        every { context.startActivity(capture(intentSlot)) } just Runs

        purchases.showManageSubscriptions(context)

        assertThat(intentSlot.captured.data.toString()).isEqualTo(Constants.AMAZON_STORE_MANAGEMENT_URL)
    }

    @Test
    fun `showManageSubscriptions calls success callback after opening URL`() {
        every { mockInfo.managementURL } returns Uri.parse("https://app.revenuecat.com/manage")

        val context = mockk<Context>(relaxed = true)
        every { context.startActivity(any()) } just Runs

        var successCalled = false
        var errorReceived: PurchasesError? = null
        purchases.showManageSubscriptions(
            context,
            object : ManageSubscriptionsCallback {
                override fun onSuccess() { successCalled = true }
                override fun onError(error: PurchasesError) { errorReceived = error }
            },
        )

        assertThat(successCalled).isTrue()
        assertThat(errorReceived).isNull()
    }

    @Test
    fun `showManageSubscriptions calls error callback when CustomerInfo fetch fails`() {
        val fetchError = PurchasesError(PurchasesErrorCode.NetworkError, "Network error")
        mockCustomerInfoHelper(errorGettingCustomerInfo = fetchError)

        val context = mockk<Context>(relaxed = true)

        var successCalled = false
        var errorReceived: PurchasesError? = null
        purchases.showManageSubscriptions(
            context,
            object : ManageSubscriptionsCallback {
                override fun onSuccess() { successCalled = true }
                override fun onError(error: PurchasesError) { errorReceived = error }
            },
        )

        assertThat(successCalled).isFalse()
        assertThat(errorReceived?.code).isEqualTo(PurchasesErrorCode.NetworkError)
    }

    @Test
    fun `showManageSubscriptions calls error callback when store has no management URL`() {
        buildPurchases(anonymous = false, store = Store.TEST_STORE)
        every { mockInfo.managementURL } returns null

        val context = mockk<Context>(relaxed = true)

        var successCalled = false
        var errorReceived: PurchasesError? = null
        purchases.showManageSubscriptions(
            context,
            object : ManageSubscriptionsCallback {
                override fun onSuccess() { successCalled = true }
                override fun onError(error: PurchasesError) { errorReceived = error }
            },
        )

        assertThat(successCalled).isFalse()
        assertThat(errorReceived?.code).isEqualTo(PurchasesErrorCode.UnsupportedError)
        verify(exactly = 0) { context.startActivity(any()) }
    }

    @Test
    fun `showManageSubscriptions calls error callback when no activity can handle the intent`() {
        every { mockInfo.managementURL } returns Uri.parse("https://app.revenuecat.com/manage")

        val context = mockk<Context>(relaxed = true)
        every { context.startActivity(any()) } throws ActivityNotFoundException("no handler")

        var successCalled = false
        var errorReceived: PurchasesError? = null
        purchases.showManageSubscriptions(
            context,
            object : ManageSubscriptionsCallback {
                override fun onSuccess() { successCalled = true }
                override fun onError(error: PurchasesError) { errorReceived = error }
            },
        )

        assertThat(successCalled).isFalse()
        assertThat(errorReceived?.code).isEqualTo(PurchasesErrorCode.UnknownError)
    }

    @Test
    fun `showManageSubscriptions logs the underlying detail when no activity can handle the intent`() {
        every { mockInfo.managementURL } returns Uri.parse("https://app.revenuecat.com/manage")

        val context = mockk<Context>(relaxed = true)
        every { context.startActivity(any()) } throws ActivityNotFoundException("no handler")

        val loggedErrors = recordErrorLogs { purchases.showManageSubscriptions(context) }

        assertThat(loggedErrors).anyMatch { it.contains("Cannot open subscription management URL: no handler") }
    }

    @Test
    fun `showManageSubscriptions logs the underlying detail when store has no management URL`() {
        buildPurchases(anonymous = false, store = Store.TEST_STORE)
        every { mockInfo.managementURL } returns null

        val context = mockk<Context>(relaxed = true)

        val loggedErrors = recordErrorLogs { purchases.showManageSubscriptions(context) }

        assertThat(loggedErrors).anyMatch { it.contains("No management URL found for current subscription") }
    }

    private fun recordErrorLogs(block: () -> Unit): List<String> {
        val loggedErrors = mutableListOf<String>()
        val previousLogHandler = currentLogHandler
        currentLogHandler = object : LogHandler {
            override fun v(tag: String, msg: String) = Unit
            override fun d(tag: String, msg: String) = Unit
            override fun i(tag: String, msg: String) = Unit
            override fun w(tag: String, msg: String) = Unit
            override fun e(tag: String, msg: String, throwable: Throwable?) {
                loggedErrors.add(msg)
            }
        }
        try {
            block()
        } finally {
            currentLogHandler = previousLogHandler
        }
        return loggedErrors
    }

    // endregion showManageSubscriptions

    // region Paywall fonts

    @Test
    fun `getCachedFontFileOrStartDownload returns correct file if found`() {
        val expectedFontFamily = DownloadedFontFamily(
            family = "test-family",
            fonts = emptyList(),
        )
        val fontInfo = UiConfig.AppConfig.FontsConfig.FontInfo.Name(value = "test-value")
        every { mockFontLoader.getCachedFontFamilyOrStartDownload(fontInfo) } returns expectedFontFamily

        val result = purchases.getCachedFontFamilyOrStartDownload(fontInfo)

        assertThat(result).isEqualTo(expectedFontFamily)
    }

    // endregion Paywall fonts

    // region Simulated store

    @Test
    fun `syncing transactions on simulated store does not sync purchases`() {
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
        )

        var receivedCustomerInfo: CustomerInfo? = null
        purchases.syncPurchases(object: SyncPurchasesCallback {
            override fun onSuccess(customerInfo: CustomerInfo) {
                receivedCustomerInfo = customerInfo
            }

            override fun onError(error: PurchasesError) {
                fail("Expected succeess. Got $error")
            }
        })

        verify(exactly = 0) { mockSyncPurchasesHelper.syncPurchases(any(), any(), any(), any()) }
        assertThat(receivedCustomerInfo).isNotNull
    }

    @Test
    fun `restore transactions on simulated store does not restore purchases`() {
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
        )

        var receivedCustomerInfo: CustomerInfo? = null
        purchases.restorePurchases(object: ReceiveCustomerInfoCallback {
            override fun onReceived(customerInfo: CustomerInfo) {
                receivedCustomerInfo = customerInfo
            }

            override fun onError(error: PurchasesError) {
                fail("Expected succeess. Got $error")
            }
        })

        verify(exactly = 0) { mockBillingAbstract.queryAllPurchases(any(), any(), any()) }
        assertThat(receivedCustomerInfo).isNotNull
    }

    // endregion Simulated store

    // region Add-On Purchases
    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `purchase with empty add-ons list starts purchase with expected parameters`() {
        val baseProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        val purchaseParams = PurchaseParams.Builder(mockActivity, baseProduct)
            .addOnStoreProducts(addOnStoreProducts = emptyList())
            .build()
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
            store = Store.PLAY_STORE
        )

        var capturedError: PurchasesError? = null
        purchases.purchase(
            purchaseParams = purchaseParams,
            callback = object: PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) { }
                override fun onError(error: PurchasesError, userCancelled: Boolean) { capturedError = error }
            },
        )

        val purchasingDataSlot = slot<PurchasingData>()
        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                capture(purchasingDataSlot),
                null,
                null,
                null,
            )
        }

        val capturedPurchasingData = purchasingDataSlot.captured
        assertThat(capturedPurchasingData).isInstanceOf(GooglePurchasingData.Subscription::class.java)
        val subscription = capturedPurchasingData as GooglePurchasingData.Subscription
        assertThat(subscription.productId).isEqualTo(baseProduct.purchasingData.productId)
        assertThat(subscription.productType).isEqualTo(baseProduct.purchasingData.productType)
        assertThat(subscription.addOnProducts).isEmpty()
        assertThat(capturedError).isNull()
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `product change with empty add-ons list starts purchase with expected parameters`() {
        val oldProductId = "oldProductId"
        mockPurchaseFound()
        val expectedOldPurchase = getMockedStoreTransaction(
            productId = oldProductId,
            purchaseToken = "another_purchase_token",
            productType = ProductType.SUBS,
        )

        val baseProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        val purchaseParams = PurchaseParams.Builder(mockActivity, baseProduct)
            .addOnStoreProducts(addOnStoreProducts = emptyList())
            .oldProductId(oldProductId)
            .build()
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
            store = Store.PLAY_STORE
        )

        var capturedError: PurchasesError? = null
        purchases.purchase(
            purchaseParams = purchaseParams,
            callback = object: PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) { }
                override fun onError(error: PurchasesError, userCancelled: Boolean) { capturedError = error }
            },
        )

        val purchasingDataSlot = slot<PurchasingData>()
        val replaceProductInfoSlot = slot<ReplaceProductInfo>()
        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                capture(purchasingDataSlot),
                capture(replaceProductInfoSlot),
                null,
                null,
            )
        }

        val capturedPurchasingData = purchasingDataSlot.captured
        assertThat(capturedPurchasingData).isInstanceOf(GooglePurchasingData.Subscription::class.java)

        val subscription = capturedPurchasingData as GooglePurchasingData.Subscription
        assertThat(subscription.productId).isEqualTo(baseProduct.purchasingData.productId)
        assertThat(subscription.productType).isEqualTo(baseProduct.purchasingData.productType)
        assertThat(subscription.addOnProducts).isEmpty()
        assertThat(capturedError).isNull()

        val capturedReplaceProductInfo = replaceProductInfoSlot.captured
        assertThat(capturedReplaceProductInfo.oldPurchase.productIds).isEqualTo(expectedOldPurchase.productIds)
        assertThat(capturedReplaceProductInfo.oldPurchase.purchaseToken).isEqualTo(expectedOldPurchase.purchaseToken)
        assertThat(capturedReplaceProductInfo.replacementMode).isEqualTo(StoreReplacementMode.WITHOUT_PRORATION)
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `product change with add-ons starts purchase with expected parameters`() {
        val oldProductId = "oldProductId"
        mockPurchaseFound()
        val expectedOldPurchase = getMockedStoreTransaction(
            productId = oldProductId,
            purchaseToken = "another_purchase_token",
            productType = ProductType.SUBS,
        )
        val addOnStoreProducts = listOf(
            stubStoreProductWithGoogleSubscriptionPurchaseData(
                productId = "abc123",
                optionId = "option1",
                token = "abc"
            )
        )
        val baseProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        val purchaseParams = PurchaseParams.Builder(mockActivity, baseProduct)
            .addOnStoreProducts(addOnStoreProducts = addOnStoreProducts)
            .oldProductId(oldProductId)
            .build()
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
            store = Store.PLAY_STORE
        )

        var capturedError: PurchasesError? = null
        purchases.purchase(
            purchaseParams = purchaseParams,
            callback = object: PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) { }
                override fun onError(error: PurchasesError, userCancelled: Boolean) { capturedError = error }
            },
        )

        val purchasingDataSlot = slot<PurchasingData>()
        val replaceProductInfoSlot = slot<ReplaceProductInfo>()
        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                capture(purchasingDataSlot),
                capture(replaceProductInfoSlot),
                null,
                null,
            )
        }

        val capturedPurchasingData = purchasingDataSlot.captured
        assertThat(capturedPurchasingData).isInstanceOf(GooglePurchasingData.Subscription::class.java)

        val subscription = capturedPurchasingData as GooglePurchasingData.Subscription
        assertThat(subscription.productId).isEqualTo(baseProduct.purchasingData.productId)
        assertThat(subscription.productType).isEqualTo(baseProduct.purchasingData.productType)
        assertThat(subscription.addOnProducts?.size).isEqualTo(1)
        assertThat(subscription.addOnProducts?.first()?.productId).isEqualTo("abc123")
        assertThat(capturedError).isNull()

        val capturedReplaceProductInfo = replaceProductInfoSlot.captured
        assertThat(capturedReplaceProductInfo.oldPurchase.productIds).isEqualTo(expectedOldPurchase.productIds)
        assertThat(capturedReplaceProductInfo.oldPurchase.purchaseToken).isEqualTo(expectedOldPurchase.purchaseToken)
        assertThat(capturedReplaceProductInfo.replacementMode).isEqualTo(StoreReplacementMode.WITHOUT_PRORATION)
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `purchase with add-ons starts purchase with expected parameters`() {
        val baseProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()

        val addOns = listOf(
            stubStoreProductWithGoogleSubscriptionPurchaseData(
                productId = "abc123",
                optionId = "option1",
                token = "abc"
            ),
            stubStoreProductWithGoogleSubscriptionPurchaseData(
                productId = "xyz789",
                optionId = "option2",
                token = "xyz"
            ),
        )
        val purchaseParams = PurchaseParams.Builder(mockActivity, baseProduct)
            .addOnStoreProducts(addOnStoreProducts = addOns)
            .build()
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
            store = Store.PLAY_STORE
        )

        var capturedError: PurchasesError? = null
        purchases.purchase(
            purchaseParams = purchaseParams,
            callback = object: PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) { }
                override fun onError(error: PurchasesError, userCancelled: Boolean) { capturedError = error }
            },
        )

        val purchasingDataSlot = slot<PurchasingData>()
        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                capture(purchasingDataSlot),
                null,
                null,
                null,
            )
        }

        val capturedPurchasingData = purchasingDataSlot.captured
        assertThat(capturedPurchasingData).isInstanceOf(GooglePurchasingData.Subscription::class.java)
        val subscription = capturedPurchasingData as GooglePurchasingData.Subscription
        assertThat(subscription.productId).isEqualTo(baseProduct.purchasingData.productId)
        assertThat(subscription.productType).isEqualTo(baseProduct.purchasingData.productType)
        val capturedAddOns = subscription.addOnProducts
        assertThat(capturedAddOns?.size).isEqualTo(2)
        assertThat(capturedAddOns?.first()?.productId).isEqualTo("abc123")
        assertThat(capturedAddOns?.first()?.productType).isEqualTo(ProductType.SUBS)
        assertThat(capturedAddOns?.last()?.productId).isEqualTo("xyz789")
        assertThat(capturedAddOns?.last()?.productType).isEqualTo(ProductType.SUBS)
        assertThat(capturedError).isNull()
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `purchase with add-on SubscriptionOption starts purchase with expected parameters`() {
        val baseProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        val subOption1 = GoogleSubscriptionOption(
            productId = "productID1",
            basePlanId = "basePlan1",
            offerId = null,
            pricingPhases = listOf(stubPricingPhase()),
            tags = emptyList(),
            productDetails = mockk(),
            offerToken = "token"
        )

        val subOption2 = GoogleSubscriptionOption(
            productId = "productID2",
            basePlanId = "basePlan2",
            offerId = null,
            pricingPhases = listOf(stubPricingPhase()),
            tags = emptyList(),
            productDetails = mockk(),
            offerToken = "token"
        )

        val purchaseParams = PurchaseParams.Builder(mockActivity, baseProduct)
            .addOnSubscriptionOptions(addOnSubscriptionOptions = listOf(subOption1, subOption2))
            .build()
        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
            store = Store.PLAY_STORE
        )

        var capturedError: PurchasesError? = null
        purchases.purchase(
            purchaseParams = purchaseParams,
            callback = object: PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) { }
                override fun onError(error: PurchasesError, userCancelled: Boolean) { capturedError = error }
            },
        )

        val purchasingDataSlot = slot<PurchasingData>()
        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                capture(purchasingDataSlot),
                null,
                null,
                null,
            )
        }

        val capturedPurchasingData = purchasingDataSlot.captured
        assertThat(capturedPurchasingData).isInstanceOf(GooglePurchasingData.Subscription::class.java)
        val subscription = capturedPurchasingData as GooglePurchasingData.Subscription
        assertThat(subscription.productId).isEqualTo(baseProduct.purchasingData.productId)
        assertThat(subscription.productType).isEqualTo(baseProduct.purchasingData.productType)
        val capturedAddOns = subscription.addOnProducts
        assertThat(capturedAddOns?.size).isEqualTo(2)

        fun validateAddOnMatchesSubscriptionOption(
            addOn: GooglePurchasingData,
            expectedSubscriptionOption: GoogleSubscriptionOption
        ) {
            assertThat(addOn.productId).isEqualTo(expectedSubscriptionOption.productId)
            assertThat((addOn as? GooglePurchasingData.Subscription)!!.optionId).isEqualTo(expectedSubscriptionOption.basePlanId)
            assertThat(addOn.productType).isEqualTo(ProductType.SUBS)
        }
        validateAddOnMatchesSubscriptionOption(addOn = capturedAddOns!!.first(), expectedSubscriptionOption = subOption1)
        validateAddOnMatchesSubscriptionOption(addOn = capturedAddOns.last(), expectedSubscriptionOption = subOption2)

        assertThat(capturedError).isNull()
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `initial purchase with add-ons that fails purchaseParams validation throws an error`() {

        val errorCode = PurchasesErrorCode.PurchaseInvalidError
        val underlyingErrorMessage = "This is an error."
        every { mockPurchaseParamsValidator.validate(any()) } returns Result.Error(
            PurchasesError(code = errorCode, underlyingErrorMessage = underlyingErrorMessage)
        )
        val purchaseParams = PurchaseParams.Builder(
            activity = mockActivity,
            storeProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        )
            .addOnStoreProducts(
                addOnStoreProducts = listOf(stubStoreProductWithGoogleSubscriptionPurchaseData(productId = "abc"))
            )
            .build()

        buildPurchases(
            anonymous = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
            enableSimulatedStore = true,
        )

        val latch = CountDownLatch(1)
        var capturedError: PurchasesError? = null
        var capturedUserCancelled: Boolean? = null

        purchases.purchase(
            purchaseParams = purchaseParams,
            callback = object: PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    fail("purchase() should fail due to a purchaseParams validation error")
                    latch.countDown()
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    capturedError = error
                    capturedUserCancelled = userCancelled
                    latch.countDown()
                }
            },
        )

        assertThat(latch.await(3, TimeUnit.SECONDS)).withFailMessage(
            "Callback was not called within timeout"
        ).isTrue()

        assertThat(capturedError).withFailMessage(
            "Expected error to be captured"
        ).isNotNull()

        assertThat(capturedError?.code).isEqualTo(errorCode)
        assertThat(capturedError?.message).isEqualTo(PurchasesErrorCode.PurchaseInvalidError.description)
        assertThat(capturedError?.underlyingErrorMessage).isEqualTo(underlyingErrorMessage)

        assertThat(capturedUserCancelled).withFailMessage(
            "Expected userCancelled to be false"
        ).isNotNull().isFalse()
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `initial purchase with add-ons throws when Store is not PLAY_STORE`() {
        val purchaseParams = PurchaseParams.Builder(
            activity = mockActivity,
            storeProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        )
            .addOnStoreProducts(
                addOnStoreProducts = listOf(stubStoreProductWithGoogleSubscriptionPurchaseData(productId = "abc"))
            )
            .build()

        for (store in Store.values()) {
            if (store == Store.PLAY_STORE) { continue }
            buildPurchases(
                anonymous = false,
                apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
                enableSimulatedStore = true,
                store = store
            )

            val latch = CountDownLatch(1)
            var capturedError: PurchasesError? = null
            var capturedUserCancelled: Boolean? = null

            purchases.purchase(
                purchaseParams = purchaseParams,
                callback = object: PurchaseCallback {
                    override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                        fail("purchase() should fail with a purchase with add-ons when the store is not the Play Store")
                        latch.countDown()
                    }

                    override fun onError(error: PurchasesError, userCancelled: Boolean) {
                        capturedError = error
                        capturedUserCancelled = userCancelled
                        latch.countDown()
                    }
                },
            )

            assertThat(latch.await(3, TimeUnit.SECONDS)).withFailMessage(
                "Callback was not called within timeout for store: $store"
            ).isTrue()

            assertThat(capturedError).withFailMessage(
                "Expected error to be captured for store: $store"
            ).isNotNull()

            assertThat(capturedError?.code).isEqualTo(PurchasesErrorCode.PurchaseInvalidError)
            assertThat(capturedError?.message).isEqualTo(PurchasesErrorCode.PurchaseInvalidError.description)
            assertThat(capturedError?.underlyingErrorMessage).isEqualTo("Making a purchase with add-ons is only supported on" +
                " the Play Store.")

            assertThat(capturedUserCancelled).withFailMessage(
                "Expected userCancelled to be false for store: $store"
            ).isNotNull().isFalse()
        }
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `product change with add-ons throws when Store is not PLAY_STORE`() {
        val purchaseParams = PurchaseParams.Builder(
            activity = mockActivity,
            storeProduct = stubStoreProductWithGoogleSubscriptionPurchaseData()
        )
            .addOnStoreProducts(
                addOnStoreProducts = listOf(stubStoreProductWithGoogleSubscriptionPurchaseData(productId = "abc"))
            )
            .oldProductId("123")
            .build()

        for (store in Store.values()) {
            if (store == Store.PLAY_STORE) { continue }
            buildPurchases(
                anonymous = false,
                apiKeyValidationResult = APIKeyValidator.ValidationResult.SIMULATED_STORE,
                enableSimulatedStore = true,
                store = store
            )

            val latch = CountDownLatch(1)
            var capturedError: PurchasesError? = null
            var capturedUserCancelled: Boolean? = null

            purchases.purchase(
                purchaseParams = purchaseParams,
                callback = object: PurchaseCallback {
                    override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                        fail("purchase() should fail with a purchase with add-ons when the store is not the Play Store")
                        latch.countDown()
                    }

                    override fun onError(error: PurchasesError, userCancelled: Boolean) {
                        capturedError = error
                        capturedUserCancelled = userCancelled
                        latch.countDown()
                    }
                },
            )

            assertThat(latch.await(3, TimeUnit.SECONDS)).withFailMessage(
                "Callback was not called within timeout for store: $store"
            ).isTrue()

            assertThat(capturedError).withFailMessage(
                "Expected error to be captured for store: $store"
            ).isNotNull()

            assertThat(capturedError?.code).isEqualTo(PurchasesErrorCode.PurchaseInvalidError)
            assertThat(capturedError?.message).isEqualTo(PurchasesErrorCode.PurchaseInvalidError.description)
            assertThat(capturedError?.underlyingErrorMessage).isEqualTo("Making a purchase with add-ons is only supported on" +
                " the Play Store.")

            assertThat(capturedUserCancelled).withFailMessage(
                "Expected userCancelled to be false for store: $store"
            ).isNotNull().isFalse()
        }
    }
    // endregion Add-On Purchases

    // region Private Methods

    private fun getMockedPurchaseList(
        productId: String,
        purchaseToken: String,
        productType: ProductType
    ): List<StoreTransaction> {
        val purchaseRecordWrapper =
            getMockedStoreTransaction(productId, purchaseToken, productType)
        return listOf(purchaseRecordWrapper)
    }

    private fun mockQueryingProductDetails(
        productId: String,
        type: ProductType,
        presentedOfferingContext: PresentedOfferingContext?,
        subscriptionOptionId: String? = this.subscriptionOptionId,
    ): ReceiptInfo {
        return if (type == ProductType.SUBS) {
            val productDetails = createMockProductDetailsFreeTrial(productId, 2.00)

            val storeProduct = productDetails.toStoreProduct(
                productDetails.subscriptionOfferDetails!!,
            )!!

            mockQueryingProductDetails(storeProduct, presentedOfferingContext, subscriptionOptionId)
        } else {
            val productDetails = createMockOneTimeProductDetails(productId, 2.00)
            val storeProduct = productDetails.toInAppStoreProduct()!!

            mockQueryingProductDetails(storeProduct, presentedOfferingContext, null)
        }
    }

    private fun mockQueryingProductDetails(
        storeProduct: StoreProduct,
        presentedOfferingContext: PresentedOfferingContext?,
        subscriptionOptionId: String? = this.subscriptionOptionId,
    ): ReceiptInfo {
        val productId = storeProduct.purchasingData.productId

        val platformProductIds = listOf(mutableMapOf(
            "product_id" to productId,
        ))
        if (storeProduct.type == ProductType.SUBS && subscriptionOptionId != null) {
            platformProductIds[0]["base_plan_id"] = subscriptionOptionId
        }

        val receiptInfo = ReceiptInfo(
            productIDs = listOf(productId),
            presentedOfferingContext = presentedOfferingContext,
            price = storeProduct.price.amountMicros.div(SharedConstants.MICRO_MULTIPLIER),
            formattedPrice = storeProduct.price.formatted,
            currency = storeProduct.price.currencyCode,
            period = storeProduct.period,
            pricingPhases = storeProduct.subscriptionOptions?.firstOrNull { it.id == subscriptionOptionId }?.pricingPhases,
            platformProductIds = platformProductIds,
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                productType = storeProduct.type,
                productIds = setOf(productId),
                onReceive = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(storeProduct))
        }

        return receiptInfo
    }

    private fun mockPurchaseFound(error: PurchasesError? = null): StoreTransaction {
        val oldProductId = "oldProductId"
        val oldPurchase = getMockedStoreTransaction(
            productId = oldProductId,
            purchaseToken = "another_purchase_token",
            productType = ProductType.SUBS,
        )

        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                productId = oldProductId,
                onCompletion = if (error == null) captureLambda() else any(),
                onError = if (error != null) captureLambda() else any(),
            )
        } answers {
            if (error != null) {
                lambda<(PurchasesError) -> Unit>().captured.invoke(error)
            } else {
                lambda<(StoreTransaction) -> Unit>().captured.invoke(oldPurchase)
            }
        }
        return oldPurchase
    }

    private fun mockIdentityManagerLogout(error: PurchasesError? = null) {
        every {
            mockIdentityManager.logOut(captureLambda())
        } answers {
            lambda<(PurchasesError?) -> Unit>().captured.invoke(error)
        }
    }

    // endregion
}
