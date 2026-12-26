//  Purchases
//
//  Copyright © 2019 RevenueCat, Inc. All rights reserved.
//

package com.revenuecat.purchases

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.Purchase
import com.revenuecat.purchases.common.BackendErrorCode
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.ReplaceProductInfo
import com.revenuecat.purchases.common.SubscriberAttributeError
import com.revenuecat.purchases.common.createCustomerInfo
import com.revenuecat.purchases.common.subscriberattributes.DeviceIdentifiersFetcher
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigCommitListener
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigFetchContext
import com.revenuecat.purchases.common.sdksettings.DiagnosticsSettings
import com.revenuecat.purchases.common.sdksettings.SdkSettings
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.google.billingResponseToPurchasesError
import com.revenuecat.purchases.google.toInAppStoreProduct
import com.revenuecat.purchases.google.toStoreProduct
import com.revenuecat.purchases.google.toStoreTransaction
import com.revenuecat.purchases.interfaces.GetStoreProductsCallback
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.SyncAttributesAndOfferingsCallback
import com.revenuecat.purchases.models.GoogleStoreProduct
import com.revenuecat.purchases.models.GoogleSubscriptionOption
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.PricingPhase
import com.revenuecat.purchases.models.RecurrenceMode
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.models.SubscriptionOptions
import com.revenuecat.purchases.strings.PurchaseStrings
import com.revenuecat.purchases.subscriberattributes.SubscriberAttribute
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesManager
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesPoster
import com.revenuecat.purchases.subscriberattributes.caching.SubscriberAttributesCache
import com.revenuecat.purchases.utils.Responses
import com.revenuecat.purchases.utils.STUB_OFFERING_IDENTIFIER
import com.revenuecat.purchases.utils.createMockOneTimeProductDetails
import com.revenuecat.purchases.utils.createMockProductDetailsFreeTrial
import com.revenuecat.purchases.utils.mockProductDetails
import com.revenuecat.purchases.utils.mockSubscriptionOfferDetails
import com.revenuecat.purchases.utils.stubFreeTrialPricingPhase
import com.revenuecat.purchases.utils.stubGooglePurchase
import com.revenuecat.purchases.utils.stubINAPPStoreProduct
import com.revenuecat.purchases.utils.stubOTPOffering
import com.revenuecat.purchases.utils.stubOfferings
import com.revenuecat.purchases.utils.stubPricingPhase
import com.revenuecat.purchases.utils.stubStoreProduct
import com.revenuecat.purchases.utils.stubSubscriptionOption
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import io.mockk.verifyAll
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Collections.emptyList
import java.util.Date
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.runBlocking

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
@Suppress("DEPRECATION")
internal class PurchasesCommonTest: BasePurchasesTest() {
    private var receivedProducts: List<StoreProduct>? = null

    private val inAppProductId = "inapp"
    private val inAppPurchaseToken = "token_inapp"
    private val subProductId = "sub"
    private val subPurchaseToken = "token_sub"

    private val initiationSource = PostReceiptInitiationSource.PURCHASE

    @After
    fun removeMocks() {
        unmockkStatic(BillingClient::class)
    }
    @Test
    fun canBeCreated() {
        assertThat(purchases).isNotNull
    }

    @Test
    fun canBeSetupWithoutAppUserID() {
        anonymousSetup(true)
        assertThat(purchases).isNotNull

        assertThat(purchases.appUserID).isEqualTo(randomAppUserId)
    }

    @Test
    fun `when setting up, and passing a appUserID, user is identified`() {
        assertThat(purchases.appUserID).isEqualTo(appUserId)
    }

    @Test
    fun `isConfigured is true if there's an instance set`() {
        assertThat(Purchases.isConfigured).isTrue
    }

    @Test
    fun `isConfigured is false if there's no instance set`() {
        Purchases.backingFieldSharedInstance = null
        assertThat(Purchases.isConfigured).isFalse()
    }

    @Test
    fun `when setting listener, we set customer info updater listener`() {
        purchases.updatedCustomerInfoListener = updatedCustomerInfoListener

        verify(exactly = 1) {
            mockCustomerInfoUpdateHandler.updatedCustomerInfoListener = updatedCustomerInfoListener
        }
    }

    @Test
    fun `when setting shared instance and there's already an instance, instance is closed`() {
        mockCloseActions()
        Purchases.sharedInstance = purchases
        verifyClose()
    }

    @Test
    fun `when setting listener for anonymous user, we set customer info helper listener`() {
        anonymousSetup(true)
        purchases.updatedCustomerInfoListener = updatedCustomerInfoListener

        verify(exactly = 1) {
            mockCustomerInfoUpdateHandler.updatedCustomerInfoListener = null
        }
        verify(exactly = 1) {
            mockCustomerInfoUpdateHandler.updatedCustomerInfoListener = updatedCustomerInfoListener
        }
    }

    // endregion

    // region get products

    @Test
    fun getsAllProducts() {
        val subProductIds = listOf("onemonth_freetrial")
        val inappProductIds = listOf("normal_purchase")
        val productIds = subProductIds + inappProductIds

        val subStoreProducts = mockStoreProduct(productIds, subProductIds, ProductType.SUBS)
        val inappStoreProducts = mockStoreProduct(inappProductIds, inappProductIds, ProductType.INAPP)
        val storeProducts = subStoreProducts + inappStoreProducts

        purchases.getProducts(productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            })

        assertThat(receivedProducts).isEqualTo(storeProducts)
        assertThat(receivedProducts?.size).isEqualTo(productIds.size)
    }

    @Test
    fun `getProducts queries only remaining IDs and logs unfetched products for the final product type query`() {
        val subscriptionProductId = "subscription"
        val unfetchedProductId = "unfetched"
        val productIds = listOf(subscriptionProductId, unfetchedProductId)
        mockStoreProduct(productIds, listOf(subscriptionProductId), ProductType.SUBS)
        mockStoreProduct(listOf(unfetchedProductId), emptyList(), ProductType.INAPP)

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) = Unit
                override fun onError(error: PurchasesError) = fail("shouldn't be error")
            },
        )

        verifyOrder {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                productIds.toSet(),
                false,
                any(),
                any(),
            )
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(unfetchedProductId),
                true,
                any(),
                any(),
            )
        }
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGetProductsResult(
                requestedProductIds = productIds.toSet(),
                notFoundProductIds = setOf(unfetchedProductId),
                errorMessage = null,
                errorCode = null,
                responseTime = any(),
            )
        }
    }

    @Test
    fun `getProducts does not query the next product type when all IDs were found`() {
        val productIds = listOf("subscription")
        mockStoreProduct(productIds, productIds, ProductType.SUBS)

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) = Unit
                override fun onError(error: PurchasesError) = fail("shouldn't be error")
            },
        )

        verify(exactly = 1) {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                productIds.toSet(),
                false,
                any(),
                any(),
            )
        }
        verify(exactly = 0) {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                any(),
                any(),
                any(),
                any(),
            )
        }
    }

    @Test
    fun `getProducts logs unfetched products for a single product type query`() {
        val productIds = listOf("product")
        mockStoreProduct(productIds, emptyList(), ProductType.SUBS)

        purchases.getProducts(
            productIds,
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) = Unit
                override fun onError(error: PurchasesError) = fail("shouldn't be error")
            },
        )

        verify(exactly = 1) {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                productIds.toSet(),
                true,
                any(),
                any(),
            )
        }
    }

    @Test
    fun getsSubscriptionProducts() {
        val subProductIds = listOf("onemonth_freetrial")
        val inappProductIds = listOf("normal_purchase")
        val productIds = subProductIds + inappProductIds

        val subStoreProducts = mockStoreProduct(productIds, subProductIds, ProductType.SUBS)

        purchases.getProducts(
            productIds,
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts).isEqualTo(subStoreProducts)
        assertThat(receivedProducts?.size).isEqualTo(subStoreProducts.size)
    }

    @Test
    fun getsNonSubscriptionProducts() {
        val subProductIds = listOf("onemonth_freetrial")
        val inappProductIds = listOf("normal_purchase")
        val productIds = subProductIds + inappProductIds

        val inappStoreProducts = mockStoreProduct(productIds, inappProductIds, ProductType.INAPP)

        purchases.getProducts(
            productIds,
            ProductType.INAPP,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts).isEqualTo(inappStoreProducts)
        assertThat(receivedProducts?.size).isEqualTo(inappStoreProducts.size)
    }

    @Test
    fun `getProducts normalizes product IDs with base plan`() {
        val productIdWithBasePlan = "connect:connect-monthly"
        val normalizedProductId = "connect"
        val productIds = listOf(productIdWithBasePlan)

        val productDetails = mockProductDetails()
        val price = Price("$1.00", 1_000_000L, "USD")

        val monthlyBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.MONTH, "P1M"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "monthly-token"
        )

        val monthlyProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Monthly",
            title = "Connect Monthly",
            description = "Monthly subscription",
            period = Period(1, Period.Unit.MONTH, "P1M"),
            subscriptionOptions = SubscriptionOptions(listOf(monthlyBasePlan)),
            defaultOption = monthlyBasePlan,
            productDetails = productDetails
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(monthlyProduct))
        }

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(emptyList())
        }

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts).isEqualTo(listOf(monthlyProduct))
        assertThat(receivedProducts?.size).isEqualTo(1)
        assertThat(receivedProducts?.first()?.id).isEqualTo("connect:connect-monthly")
    }

    @Test
    fun `getProducts normalizes product IDs with base plan for specific product type`() {
        val productIdWithBasePlan = "connect:connect-monthly"
        val normalizedProductId = "connect"
        val productIds = listOf(productIdWithBasePlan)

        val productDetails = mockProductDetails()
        val price = Price("$1.00", 1_000_000L, "USD")

        val monthlyBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.MONTH, "P1M"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "monthly-token"
        )

        val monthlyProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Monthly",
            title = "Connect Monthly",
            description = "Monthly subscription",
            period = Period(1, Period.Unit.MONTH, "P1M"),
            subscriptionOptions = SubscriptionOptions(listOf(monthlyBasePlan)),
            defaultOption = monthlyBasePlan,
            productDetails = productDetails
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(monthlyProduct))
        }

        purchases.getProducts(
            productIds,
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts).isEqualTo(listOf(monthlyProduct))
        assertThat(receivedProducts?.size).isEqualTo(1)
        assertThat(receivedProducts?.first()?.id).isEqualTo("connect:connect-monthly")
    }

    @Test
    fun `getProducts handles mixed product IDs with and without base plans`() {
        val productIdWithBasePlan = "connect:connect-monthly"
        val productIdWithoutBasePlan = "normal_purchase"
        val productIds = listOf(productIdWithBasePlan, productIdWithoutBasePlan)
        val normalizedProductId = "connect"

        val productDetails = mockProductDetails()
        val price = Price("$1.00", 1_000_000L, "USD")

        val monthlyBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.MONTH, "P1M"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "monthly-token"
        )

        val monthlyProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Monthly",
            title = "Connect Monthly",
            description = "Monthly subscription",
            period = Period(1, Period.Unit.MONTH, "P1M"),
            subscriptionOptions = SubscriptionOptions(listOf(monthlyBasePlan)),
            defaultOption = monthlyBasePlan,
            productDetails = productDetails
        )

        val inappProduct = createMockOneTimeProductDetails(productIdWithoutBasePlan).toInAppStoreProduct()!!

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                setOf(normalizedProductId, productIdWithoutBasePlan),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(monthlyProduct))
        }

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(productIdWithoutBasePlan),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(inappProduct))
        }

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts).isEqualTo(listOf(monthlyProduct, inappProduct))
        assertThat(receivedProducts?.size).isEqualTo(2)
    }

    @Test
    fun `getProducts returns multiple base plans when requested`() {
        val productIdWithBasePlan1 = "connect:connect-monthly"
        val productIdWithBasePlan2 = "connect:connect-annual"
        val productIds = listOf(productIdWithBasePlan1, productIdWithBasePlan2)
        val normalizedProductId = "connect"

        val productDetails = mockProductDetails()
        val price = Price("$1.00", 1_000_000L, "USD")

        val monthlyBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.MONTH, "P1M"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "monthly-token"
        )

        val annualBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-annual",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.YEAR, "P1Y"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "annual-token"
        )

        val monthlyProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Monthly",
            title = "Connect Monthly",
            description = "Monthly subscription",
            period = Period(1, Period.Unit.MONTH, "P1M"),
            subscriptionOptions = SubscriptionOptions(listOf(monthlyBasePlan)),
            defaultOption = monthlyBasePlan,
            productDetails = productDetails
        )

        val annualProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-annual",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Annual",
            title = "Connect Annual",
            description = "Annual subscription",
            period = Period(1, Period.Unit.YEAR, "P1Y"),
            subscriptionOptions = SubscriptionOptions(listOf(annualBasePlan)),
            defaultOption = annualBasePlan,
            productDetails = productDetails
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(monthlyProduct, annualProduct))
        }

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(emptyList())
        }

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts?.size).isEqualTo(2)
        val basePlanIds = receivedProducts?.map { (it as? GoogleStoreProduct)?.basePlanId }?.toSet()
        assertThat(basePlanIds).containsExactlyInAnyOrder("connect-monthly", "connect-annual")
    }

    @Test
    fun `getProducts returns all base plans when product ID queried both with and without base plan`() {
        val productIdWithoutBasePlan = "connect"
        val productIdWithBasePlan = "connect:connect-monthly"
        val productIds = listOf(productIdWithoutBasePlan, productIdWithBasePlan)
        val normalizedProductId = "connect"

        val productDetails = mockProductDetails()
        val price = Price("$1.00", 1_000_000L, "USD")

        val monthlyBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.MONTH, "P1M"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "monthly-token"
        )

        val annualBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-annual",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.YEAR, "P1Y"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "annual-token"
        )

        val monthlyProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Monthly",
            title = "Connect Monthly",
            description = "Monthly subscription",
            period = Period(1, Period.Unit.MONTH, "P1M"),
            subscriptionOptions = SubscriptionOptions(listOf(monthlyBasePlan)),
            defaultOption = monthlyBasePlan,
            productDetails = productDetails
        )

        val annualProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-annual",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Annual",
            title = "Connect Annual",
            description = "Annual subscription",
            period = Period(1, Period.Unit.YEAR, "P1Y"),
            subscriptionOptions = SubscriptionOptions(listOf(annualBasePlan)),
            defaultOption = annualBasePlan,
            productDetails = productDetails
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(monthlyProduct, annualProduct))
        }

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(emptyList())
        }

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts?.size).isEqualTo(2)
        val basePlanIds = receivedProducts?.map { (it as? GoogleStoreProduct)?.basePlanId }?.toSet()
        assertThat(basePlanIds).containsExactlyInAnyOrder("connect-monthly", "connect-annual")
    }

    @Test
    fun `getProducts filters to only return requested base plan`() {
        val productIdWithBasePlan = "connect:connect-monthly"
        val normalizedProductId = "connect"
        val productIds = listOf(productIdWithBasePlan)

        val productDetails = mockProductDetails()
        val price = Price("$1.00", 1_000_000L, "USD")

        val monthlyBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.MONTH, "P1M"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "monthly-token"
        )

        val annualBasePlan = GoogleSubscriptionOption(
            productId = normalizedProductId,
            basePlanId = "connect-annual",
            offerId = null,
            pricingPhases = listOf(PricingPhase(
                billingPeriod = Period(1, Period.Unit.YEAR, "P1Y"),
                recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                billingCycleCount = 0,
                price = price
            )),
            tags = emptyList(),
            productDetails,
            "annual-token"
        )

        val monthlyProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-monthly",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Monthly",
            title = "Connect Monthly",
            description = "Monthly subscription",
            period = Period(1, Period.Unit.MONTH, "P1M"),
            subscriptionOptions = SubscriptionOptions(listOf(monthlyBasePlan)),
            defaultOption = monthlyBasePlan,
            productDetails = productDetails
        )

        val annualProduct = GoogleStoreProduct(
            productId = normalizedProductId,
            basePlanId = "connect-annual",
            type = ProductType.SUBS,
            price = price,
            name = "Connect Annual",
            title = "Connect Annual",
            description = "Annual subscription",
            period = Period(1, Period.Unit.YEAR, "P1Y"),
            subscriptionOptions = SubscriptionOptions(listOf(annualBasePlan)),
            defaultOption = annualBasePlan,
            productDetails = productDetails
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(monthlyProduct, annualProduct))
        }

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(normalizedProductId),
                any(),
                captureLambda(),
                any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(emptyList())
        }

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    receivedProducts = storeProducts
                }

                override fun onError(error: PurchasesError) {
                    fail("shouldn't be error")
                }
            }
        )

        assertThat(receivedProducts?.size).isEqualTo(1)
        assertThat((receivedProducts?.first() as? GoogleStoreProduct)?.basePlanId).isEqualTo("connect-monthly")
        assertThat(receivedProducts?.first()?.id).isEqualTo("connect:connect-monthly")
    }

    // endregion

    // region purchasing

    @Test
    fun `when making product change, completion block is called`() {
        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"

        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)

        val oldPurchase = mockPurchaseFound()

        var callCount = 0

        val productChangeParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(),
            oldPurchase.productIds.first()
        )
        purchases.purchaseWith(
            productChangeParams,
            onError = { _, _ ->
                fail("should be successful")
            }
        ) { _, _ ->
            callCount++
        }

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)
        )
        assertThat(callCount).isEqualTo(1)
    }

    @Test
    fun `when making a deferred product change, completion is called with the transaction for the old product`() {
        val newProductId = listOf("newproduct")
        val storeProduct = mockStoreProduct(newProductId, newProductId, ProductType.SUBS)
        val oldPurchase = mockPurchaseFound()
        mockQueryingProductDetails(oldPurchase.productIds.first(), ProductType.SUBS)
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                oldPurchase, any(), any(), isRestore = false, appUserId, initiationSource, sdkOriginated = true, captureLambda(), any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(oldPurchase, mockk(relaxed = true))
        }
        val productChangeParams = getPurchaseParams(
            storeProduct.first().subscriptionOptions!!.first(),
            oldPurchase.productIds.first(),
            storeReplacementMode = StoreReplacementMode.DEFERRED,
        )
        var callCount = 0
        purchases.purchaseWith(
            productChangeParams,
            onError = { _, _ ->
                fail("should be successful")
            },
            onSuccess = { purchase, _ ->
                callCount++
                assertThat(purchase).isEqualTo(oldPurchase)
            }
        )
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(oldPurchase))
        assertThat(callCount).isEqualTo(1)
        verify(exactly = 1) {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = oldPurchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = true,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `when making a deferred product change with basePlanId in oldProductId, completion is still called`() {
        val newProductId = listOf("newproduct")
        val storeProduct = mockStoreProduct(newProductId, newProductId, ProductType.SUBS)

        // The transaction has just the productId, without basePlanId
        val oldProductId = "oldProductId"
        val oldPurchase = getMockedStoreTransaction(
            productId = oldProductId,
            purchaseToken = "another_purchase_token",
            productType = ProductType.SUBS
        )

        // User passes oldProductId with basePlanId suffix
        val oldProductIdWithBasePlan = "$oldProductId:basePlan"

        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                // The SDK should strip the basePlanId when looking up the purchase
                productId = oldProductId,
                onCompletion = captureLambda(),
                onError = any()
            )
        } answers {
            lambda<(StoreTransaction) -> Unit>().captured.invoke(oldPurchase)
        }

        mockQueryingProductDetails(oldPurchase.productIds.first(), ProductType.SUBS)
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                oldPurchase, any(), any(), isRestore = false, appUserId, initiationSource, sdkOriginated = true, captureLambda(), any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(oldPurchase, mockk(relaxed = true))
        }
        val productChangeParams = getPurchaseParams(
            storeProduct.first().subscriptionOptions!!.first(),
            oldProductIdWithBasePlan,
            storeReplacementMode = StoreReplacementMode.DEFERRED,
        )
        var callCount = 0
        purchases.purchaseWith(
            productChangeParams,
            onError = { _, _ ->
                fail("should be successful")
            },
            onSuccess = { purchase, _ ->
                callCount++
                assertThat(purchase).isEqualTo(oldPurchase)
            }
        )
        // The transaction returned by Google has just the productId without basePlanId
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(oldPurchase))
        // The callback should still be called because we strip the basePlanId when storing the callback
        assertThat(callCount).isEqualTo(1)
    }

    @Test
    fun `upgrade defaults to replacement mode WITHOUT_PRORATION`() {
        val productId = "gold"
        val oldSubId = "oldSubID"
        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)

        val oldTransaction = getMockedStoreTransaction(oldSubId, "token", ProductType.SUBS)
        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserId,
                ProductType.SUBS,
                oldSubId,
                onCompletion = captureLambda(),
                onError = any()
            )
        } answers {
            lambda<(StoreTransaction) -> Unit>().captured.invoke(oldTransaction)
        }

        val upgradePurchaseParams =
            getPurchaseParams(storeProduct.defaultOption!!, oldSubId)
        purchases.purchaseWith(
            upgradePurchaseParams,
            onError = { _, _ ->
            }) { _, _ ->

        }

        val expectedReplaceProductInfo = ReplaceProductInfo(
            oldTransaction,
            StoreReplacementMode.WITHOUT_PRORATION
        )
        verify {
            mockBillingAbstract.makePurchaseAsync(
                any(),
                any(),
                storeProduct.defaultOption!!.purchasingData,
                expectedReplaceProductInfo,
                any(),
                any()
            )
        }
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `upgrade uses replacementMode when store is Galaxy`() {
        buildPurchases(anonymous = false, store = Store.GALAXY)

        val productId = "galaxy_gold"
        val oldSubId = "oldGalaxySubId"
        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)
        val oldTransaction = getMockedStoreTransaction(oldSubId, "token", ProductType.SUBS)
        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserId,
                ProductType.SUBS,
                oldSubId,
                onCompletion = captureLambda(),
                onError = any()
            )
        } answers {
            lambda<(StoreTransaction) -> Unit>().captured.invoke(oldTransaction)
        }

        val replacementMode = StoreReplacementMode.WITH_TIME_PRORATION
        val upgradePurchaseParams = PurchaseParams.Builder(
            mockActivity,
            storeProduct
        )
            .oldProductId(oldSubId)
            .replacementMode(replacementMode)
            .build()

        purchases.purchaseWith(
            upgradePurchaseParams,
            onError = { _, _ ->
            },
        ) { _, _ -> }

        val expectedReplaceProductInfo = ReplaceProductInfo(
            oldTransaction,
            replacementMode,
        )
        verify {
            mockBillingAbstract.makePurchaseAsync(
                any(),
                any(),
                storeProduct.purchasingData,
                expectedReplaceProductInfo,
                any(),
                any()
            )
        }
    }

    @Test
    fun `when making a deferred product change on Galaxy, completion is called with the new transaction`() {
        buildPurchases(anonymous = false, store = Store.GALAXY)

        val newProductId = "newproduct"
        val storeProduct = stubStoreProduct(newProductId)
        val oldProductId = "oldProductId"
        val oldPurchase = getMockedStoreTransaction(
            productId = oldProductId,
            purchaseToken = "old_purchase_token",
            productType = ProductType.SUBS,
        )
        val newPurchase = getMockedStoreTransaction(
            productId = newProductId,
            purchaseToken = "new_purchase_token",
            productType = ProductType.SUBS,
        )

        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                productId = oldProductId,
                onCompletion = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(StoreTransaction) -> Unit>().captured.invoke(oldPurchase)
        }

        mockQueryingProductDetails(newProductId, ProductType.SUBS)
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                newPurchase,
                any(),
                any(),
                isRestore = false,
                appUserId,
                initiationSource,
                sdkOriginated = true,
                captureLambda(),
                any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(newPurchase, mockk(relaxed = true))
        }

        val productChangeParams = getPurchaseParams(
            storeProduct,
            oldProductId,
            storeReplacementMode = StoreReplacementMode.DEFERRED,
        )

        var receivedPurchase: StoreTransaction? = null
        purchases.purchaseWith(
            productChangeParams,
            onError = { _, _ -> fail("should be successful") },
            onSuccess = { purchase, _ ->
                receivedPurchase = purchase
            },
        )

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(newPurchase))

        assertThat(receivedPurchase).isEqualTo(newPurchase)
    }

    @Test
    fun canMakePurchase() {
        val storeProduct = stubStoreProduct("abc")
        val purchaseOptionParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseOptionParams
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!!.first().purchasingData,
                null,
                null,
                any()
            )
        }
    }

    @Test
    fun canMakePurchaseWithoutProvidingOption() {
        val storeProduct = stubStoreProduct("productId")
        val purchaseProductParams = getPurchaseParams(storeProduct)
        purchases.purchaseWith(
            purchaseProductParams
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.purchasingData,
                null,
                null,
                any()
            )
        }
    }

    @Test
    fun canMakePurchaseOfAPackage() {
        val (_, offerings) = stubOfferings("onemonth_freetrial")
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!
        val purchasePackageParams = getPurchaseParams(packageToPurchase)
        purchases.purchaseWith(
            purchasePackageParams
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                packageToPurchase.product.defaultOption!!.purchasingData,
                null,
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                any()
            )
        }
    }

    @Test
    fun `purchase of sub Package passes presentedOfferingIdentifier through to purchase`() {
        val (storeProduct, offerings) = stubOfferings("onemonth_freetrial")
        val expectedOfferingIdentifier = STUB_OFFERING_IDENTIFIER

        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!
        val purchaseParams = PurchaseParams.Builder(
            mockActivity,
            packageToPurchase
        )
        purchases.purchaseWith(purchaseParams.build()) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!!.first().purchasingData,
                null,
                PresentedOfferingContext(expectedOfferingIdentifier),
                any()
            )
        }
    }

    @Test
    fun `purchase of sub StoreProduct passes presentedOfferingIdentifier through to purchase`() {
        val (_, offerings) = stubOfferings("onemonth_freetrial")
        val expectedOfferingIdentifier = STUB_OFFERING_IDENTIFIER

        val storeProduct = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!.product.copyWithOfferingId(
            expectedOfferingIdentifier
        )
        val purchaseParams = PurchaseParams.Builder(
            mockActivity,
            storeProduct
        )
        purchases.purchaseWith(
            purchaseParams.build()
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!!.first().purchasingData,
                null,
                PresentedOfferingContext(expectedOfferingIdentifier),
                any()
            )
        }
    }

    @Test
    fun `purchase of SubscriptionOption passes presentedOfferingIdentifier through to purchase`() {
        val (storeProduct, offerings) = stubOfferings("onemonth_freetrial")
        val expectedOfferingIdentifier = STUB_OFFERING_IDENTIFIER

        val option =
            offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!.product.copyWithOfferingId(expectedOfferingIdentifier).defaultOption!!
        val purchaseParams = PurchaseParams.Builder(
            mockActivity,
            option
        )
        purchases.purchaseWith(
            purchaseParams.build()
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!!.first().purchasingData,
                null,
                PresentedOfferingContext(expectedOfferingIdentifier),
                any()
            )
        }
    }

    fun `purchase of OTP Package passes presentedOfferingIdentifier through to purchase`() {
        val expectedOfferingIdentifier = STUB_OFFERING_IDENTIFIER
        val stubOtpProduct = stubINAPPStoreProduct(
            "tokens",
            PresentedOfferingContext(expectedOfferingIdentifier)
        )

        val (_, stubOTPOffering) = stubOTPOffering(stubOtpProduct)

        val packageToPurchase = stubOTPOffering[expectedOfferingIdentifier]!!.availablePackages[0]
        val purchaseParams = PurchaseParams.Builder(
            mockActivity,
            packageToPurchase
        )
        purchases.purchaseWith(purchaseParams.build()) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                packageToPurchase.product.purchasingData,
                null,
                PresentedOfferingContext(expectedOfferingIdentifier),
                any()
            )
        }
    }

    @Test
    fun `purchase of OTP StoreProduct passes presentedOfferingIdentifier through to purchase`() {
        val expectedOfferingIdentifier = STUB_OFFERING_IDENTIFIER
        val stubOtpProduct = stubINAPPStoreProduct(
            "tokens",
            PresentedOfferingContext(expectedOfferingIdentifier),
        )

        stubOTPOffering(stubOtpProduct)

        val purchaseParams = PurchaseParams.Builder(
            mockActivity,
            stubOtpProduct
        )
        purchases.purchaseWith(purchaseParams.build()) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                stubOtpProduct.purchasingData,
                null,
                PresentedOfferingContext(expectedOfferingIdentifier),
                any()
            )
        }
    }

    @Test
    fun canMakePurchaseUpgradeOfAPackage() {
        val (storeProduct, offerings) = stubOfferings("onemonth_freetrial")
        val oldPurchase = mockPurchaseFound()
        val purchasePackageUpgradeParams = getPurchaseParams(
            offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!,
            oldPurchase.productIds[0]
        )

        purchases.purchaseWith(
            purchasePackageUpgradeParams
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.defaultOption!!.purchasingData,
                ReplaceProductInfo(oldPurchase, StoreReplacementMode.WITHOUT_PRORATION),
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                any()
            )
        }
    }

    @Test
    fun `receiving new transactions in listener, posts them to the backend`() {
        mockQueryingProductDetails(inAppProductId, ProductType.INAPP)
        mockQueryingProductDetails(subProductId, ProductType.SUBS)

        val mockedInApps = getMockedPurchaseList(inAppProductId, inAppPurchaseToken, ProductType.INAPP)
        val mockedSubs = getMockedPurchaseList(subProductId, subPurchaseToken, ProductType.SUBS, PresentedOfferingContext("offering_a"))
        val allPurchases = mockedInApps + mockedSubs

        allPurchases.forEach { transaction ->
            every {
                mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                    purchase = transaction,
                    storeProduct = any(),
                    subscriptionOptionForProductIDs = null,
                    isRestore = false,
                    appUserID = appUserId,
                    initiationSource = initiationSource,
                    sdkOriginated = false,
                    onSuccess = captureLambda(),
                    onError = any(),
                )
            } answers {
                lambda<SuccessfulPurchaseCallback>().captured.invoke(transaction, mockk())
            }
        }

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(allPurchases)

        verifyAll {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = mockedInApps[0],
                storeProduct = match { it.purchasingData.productId == inAppProductId },
                subscriptionOptionForProductIDs = null,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any()
            )
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = mockedSubs[0],
                storeProduct = match { it.purchasingData.productId == subProductId },
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any()
            )
            mockEventsManager.flushEvents(Delay.NONE)
        }
    }

    @Test
    fun `SDK-originated purchase has sdkOriginated set to true`() {
        val productId = "test_product"
        val storeProduct = mockStoreProduct(listOf(productId), listOf(productId), ProductType.SUBS)
        val purchase = getMockedStoreTransaction(
            productId = productId,
            purchaseToken = "token",
            productType = ProductType.SUBS
        )

        mockQueryingProductDetails(productId, ProductType.SUBS)
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = purchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = true,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(purchase, mockInfo)
        }

        val purchaseParams = getPurchaseParams(storeProduct.first().subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseParams,
            onError = { _, _ -> fail("should be successful") },
            onSuccess = { _, _ -> }
        )

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(purchase))

        verify(exactly = 1) {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = purchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = true,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `SDK-originated multi-line purchase with different order of product Ids in resulting StoreTransaction has sdkOriginated set to true`() {
        val productId = "test_product"
        val productId2 = "another_product"
        val storeProduct = mockStoreProduct(listOf(productId2, productId), listOf(productId2, productId), ProductType.SUBS)
        val purchase = getMockedStoreTransaction(
            productIds = listOf(productId2, productId),
            purchaseToken = "token",
            productType = ProductType.SUBS
        )

        mockQueryingProductDetails(productId, ProductType.SUBS)
        mockQueryingProductDetails(productId2, ProductType.SUBS)
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = purchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = true,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(purchase, mockInfo)
        }

        // Purchasing second product (index 1), so the callbacks are keyed by that product ID.
        val purchaseParams = getPurchaseParams(storeProduct[1].subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseParams,
            onError = { _, _ -> fail("should be successful") },
            onSuccess = { _, _ -> }
        )

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(purchase))

        verify(exactly = 1) {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = purchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = true,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `non-SDK-originated purchase has sdkOriginated set to false`() {
        val productId = "test_product"
        mockQueryingProductDetails(productId, ProductType.INAPP)

        val purchase = getMockedStoreTransaction(
            productId = productId,
            purchaseToken = "token",
            productType = ProductType.INAPP
        )

        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = purchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = null,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<SuccessfulPurchaseCallback>().captured.invoke(purchase, mockk())
        }

        // Trigger purchase updated without calling purchaseWith first,
        // simulating a purchase that came from outside the SDK
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(purchase))

        verify(exactly = 1) {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = purchase,
                storeProduct = any(),
                subscriptionOptionForProductIDs = null,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `late purchase of another launched base plan fails the pending purchase`() {
        // Plan A's checkout was cancelled but approved later. Its purchase has no base plan, so it arrives stamped
        // with plan B's pending launch.
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
        )

        assertThat(outcome.completed).isFalse
        assertThat(outcome.error?.code).isEqualTo(PurchasesErrorCode.ProductAlreadyPurchasedError)
        assertThat(outcome.userCancelled).isFalse
    }

    @Test
    fun `late purchase of another launched base plan fails a pending product change`() {
        val (planA, planB) = mockQueryingSubscriptionWithTwoBasePlans()
        purchases.purchaseWith(getPurchaseParams(planA), onError = { _, _ -> }) { _, _ ->
            fail("plan A was cancelled")
        }
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(
            PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
        )
        val oldProductId = mockPurchaseFound().productIds.first()
        var receivedError: PurchasesError? = null
        purchases.purchaseWith(
            getPurchaseParams(planB, oldProductId, storeReplacementMode = StoreReplacementMode.WITH_TIME_PRORATION),
            onError = { error, _ -> receivedError = error },
        ) { _, _ -> fail("the product change must not complete with plan A's purchase") }

        deliverSubscriptionPurchase(
            orderId = "GPA.plan-a",
            stampedOptionId = planB.id,
            customerInfo = customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
            replacementMode = StoreReplacementMode.WITH_TIME_PRORATION,
        )

        assertThat(receivedError?.code).isEqualTo(PurchasesErrorCode.ProductAlreadyPurchasedError)
    }

    @Test
    fun `late purchase of a cancelled product change fails the pending product change`() {
        val (planA, planB) = mockQueryingSubscriptionWithTwoBasePlans()
        val oldProductId = mockPurchaseFound().productIds.first()
        purchases.purchaseWith(
            getPurchaseParams(planA, oldProductId, storeReplacementMode = StoreReplacementMode.WITH_TIME_PRORATION),
            onError = { _, _ -> },
        ) { _, _ ->
            fail("plan A was cancelled")
        }
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(
            PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
        )
        var receivedError: PurchasesError? = null
        purchases.purchaseWith(
            getPurchaseParams(planB, oldProductId, storeReplacementMode = StoreReplacementMode.WITH_TIME_PRORATION),
            onError = { error, _ -> receivedError = error },
        ) { _, _ -> fail("the product change must not complete with plan A's purchase") }

        deliverSubscriptionPurchase(
            orderId = "GPA.plan-a",
            stampedOptionId = planB.id,
            customerInfo = customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
            replacementMode = StoreReplacementMode.WITH_TIME_PRORATION,
        )

        assertThat(receivedError?.code).isEqualTo(PurchasesErrorCode.ProductAlreadyPurchasedError)
    }

    @Test
    fun `late receipt success does not complete a newer purchase`() {
        assertReceiptResponseDoesNotResolveNewPurchase(cancelBeforeReceiptPost = true, receiptSucceeds = true)
    }

    @Test
    fun `late receipt failure does not fail a newer purchase`() {
        assertReceiptResponseDoesNotResolveNewPurchase(cancelBeforeReceiptPost = true, receiptSucceeds = false)
    }

    @Test
    fun `receipt success for a cancelled purchase does not complete a newer purchase`() {
        assertReceiptResponseDoesNotResolveNewPurchase(cancelBeforeReceiptPost = false, receiptSucceeds = true)
    }

    @Test
    fun `receipt failure for a cancelled purchase does not fail a newer purchase`() {
        assertReceiptResponseDoesNotResolveNewPurchase(cancelBeforeReceiptPost = false, receiptSucceeds = false)
    }

    @Test
    fun `late receipt response does not resolve a newer purchase reusing the same callback`() {
        buildPurchases(anonymous = false, diagnosticsEnabled = false)
        assertReceiptResponseDoesNotResolveNewPurchase(
            cancelBeforeReceiptPost = false,
            receiptSucceeds = true,
            reuseCallback = true,
        )
    }

    @Test
    fun `pending receipt success completes the original purchase once`() {
        assertReceiptResponseResolvesOriginalPurchase(receiptSucceeds = true)
    }

    @Test
    fun `pending receipt failure fails the original purchase once`() {
        assertReceiptResponseResolvesOriginalPurchase(receiptSucceeds = false)
    }

    @Test
    fun `pending purchase completes when the backend reports the launched base plan for the order`() {
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-b", basePlanId = "plan-b"),
            orderId = "GPA.plan-b",
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when the backend reports another base plan only for another order`() {
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.older-order", basePlanId = "plan-a"),
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when the backend reports no base plan for the order`() {
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = null),
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when the backend reports an empty base plan for the order`() {
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = ""),
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when neither the purchase nor the backend has an order id`() {
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = null, basePlanId = "plan-a"),
            orderId = "",
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when the billed base plan was not launched in this session`() {
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
            launchAndCancelPlanAFirst = false,
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when Play hands back the owned purchase for a deferred plan change`() {
        // With the subscription already owned, a plain purchase lets Play apply the default replacement mode.
        // DEFERRED hands back the existing, acknowledged purchase, stamped with the new option.
        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.owned", basePlanId = "plan-a"),
            orderId = "GPA.owned",
            acknowledged = true,
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes when the app acknowledges purchases itself`() {
        appConfig.finishTransactions = false

        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `pending purchase completes outside the Play Store`() {
        // Simulated store purchases have no signature, so this Play-like purchase only isolates the store check.
        buildPurchases(anonymous = false, store = Store.TEST_STORE)

        val outcome = launchPlanBAndDeliverPurchase(
            customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
        )

        assertThat(outcome.completed).isTrue
    }

    @Test
    fun `deferred product change completes although the backend reports the old base plan for the order`() {
        assertThat(launchDeferredProductChangeAndDeliverOldPurchase(acknowledged = true)).isTrue
    }

    @Test
    fun `deferred product change completes even if Play hands back an unacknowledged purchase`() {
        assertThat(launchDeferredProductChangeAndDeliverOldPurchase(acknowledged = false)).isTrue
    }

    @Test
    fun doesntPostIfNotOK() {
        val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)
        verify(exactly = 0) {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = any(),
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = any(),
                appUserID = any(),
                initiationSource = any(),
                sdkOriginated = any(),
                onSuccess = any(),
                onError = any(),
            )
        }
    }

    @Test
    fun passesUpErrors() {
        var errorCalled = false
        val storeProduct = stubStoreProduct("productId")
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseParams,
            onError = { error, _ ->
                errorCalled = true
                assertThat(error.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
            }) { _, _ -> }

        val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)
        assertThat(errorCalled).isTrue
    }

    @Test
    fun `when making another purchase for a product for a pending product, error is issued`() {
        purchases.updatedCustomerInfoListener = updatedCustomerInfoListener

        val storeProduct = stubStoreProduct("productId")
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseParams,
            onError = { _, _ -> fail("Should be success") }) { _, _ ->
            // First one works
        }

        var errorCalled: PurchasesError? = null
        purchases.purchaseWith(
            purchaseParams,
            onError = { error, _ ->
                errorCalled = error
            }) { _, _ ->
            fail("Should be error")
        }

        assertThat(errorCalled!!.code).isEqualTo(PurchasesErrorCode.OperationAlreadyInProgressError)
    }

    @Test
    fun `when making purchase, completion block is called once`() {
        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"

        mockQueryingProductDetails(productId, ProductType.SUBS)

        val storeProduct = stubStoreProduct(productId)
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        var callCount = 0
        purchases.purchaseWith(
            purchaseParams,
            onSuccess = { _, _ ->
                callCount++
            }, onError = { _, _ -> fail("should be successful") })

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)
        )
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)
        )

        assertThat(callCount).isEqualTo(1)
    }

    @Test
    fun `when making purchase, completion block not called for different products`() {
        val productId = "onemonth_freetrial"
        val productId1 = "onemonth_freetrial_1"
        val purchaseToken1 = "crazy_purchase_token_1"
        var callCount = 0
        mockQueryingProductDetails(productId1, ProductType.SUBS)
        val storeProduct = stubStoreProduct(productId)
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseParams,
            onSuccess = { _, _ ->
                callCount++
            }, onError = { _, _ -> fail("should be successful") })

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(productId1, purchaseToken1, ProductType.SUBS)
        )

        assertThat(callCount).isEqualTo(0)
    }

    @Test
    fun `when multiple make purchase callbacks, a failure doesn't throw ConcurrentModificationException`() {
        val storeProduct = stubStoreProduct("productId")
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        purchases.purchaseWith(
            purchaseParams
        ) { _, _ -> }

        purchases.purchaseWith(
            purchaseParams
        ) { _, _ -> }

        try {
            val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
            capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)
        } catch (_: ConcurrentModificationException) {
            fail("Test throws ConcurrentModificationException")
        }
    }

    @Test
    fun `when making product change purchase, error is forwarded`() {
        val productId = "onemonth_freetrial"

        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)

        val stubBillingResult = mockk<BillingResult>()
        every { stubBillingResult.responseCode } returns BillingClient.BillingResponseCode.ERROR

        val underlyingErrorMessage = PurchaseStrings.ERROR_FINDING_PURCHASE.format("oldProductId")
        val error =
            stubBillingResult.responseCode.billingResponseToPurchasesError(underlyingErrorMessage)

        val oldPurchase = mockPurchaseFound(error)

        var receivedError: PurchasesError? = null
        var receivedUserCancelled: Boolean? = null

        val purchaseUpgradeParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(),
            oldPurchase.productIds[0]
        )

        purchases.purchaseWith(
            purchaseUpgradeParams,
            onError = { purchaseError, userCancelled ->
                receivedError = purchaseError
                receivedUserCancelled = userCancelled
            }) { _, _ ->
            fail("should be error")
        }

        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(receivedUserCancelled).isFalse
    }

    @Test
    fun `no OperationAlreadyInProgress error if first purchase already returned error`() {
        val productId = "onemonth_freetrial"
        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)

        val error = PurchasesError(PurchasesErrorCode.PurchaseInvalidError, PurchaseStrings.NO_EXISTING_PURCHASE)

        // force failure before starting purchase with store by ensuring old purchase not found
        val oldPurchase = mockPurchaseFound(error)

        var receivedError: PurchasesError? = null
        val purchaseParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(), oldPurchase.productIds[0]
        )
        purchases.purchaseWith(
            purchaseParams,
            onError = { _, _ -> }
        ) { _, _ ->
            fail("should be error")
        }

        purchases.purchaseWith(
            purchaseParams,
            onError = { error, _ ->
                receivedError = error
            }
        ) { _, _ -> }
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isNotEqualTo(PurchasesErrorCode.OperationAlreadyInProgressError)
    }

    @Test
    fun `when making product change purchase, failures purchasing are forwarded`() {
        val productId = "onemonth_freetrial"

        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)

        val oldPurchase = mockPurchaseFound()

        var receivedError: PurchasesError? = null
        var receivedUserCancelled: Boolean? = null

        val purchaseParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(), oldPurchase.productIds[0]
        )
        purchases.purchaseWith(
            purchaseParams,
            onError = { error, userCancelled ->
                receivedError = error
                receivedUserCancelled = userCancelled
            }) { _, _ ->
            fail("should be error")
        }

        val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)


        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(receivedUserCancelled).isFalse
    }

    @Test
    fun `when purchasing a product with multiple subscription options, we choose the default`() {
        val productId = "onemonth_freetrial"

        val basePlanSubscriptionOption = stubSubscriptionOption("base-plan-purchase-option", productId)
        val expectedDefaultSubscriptionOption = stubSubscriptionOption(
            "free-trial-purchase-option",
            pricingPhases = listOf(stubFreeTrialPricingPhase(), stubPricingPhase()),
            productId = productId
        )
        val storeProduct = stubStoreProduct(
            productId = productId,
            defaultOption = expectedDefaultSubscriptionOption,
            subscriptionOptions = listOf(expectedDefaultSubscriptionOption, basePlanSubscriptionOption)
        )

        mockQueryingProductDetails(storeProduct)
        val purchaseProductParams = getPurchaseParams(storeProduct)

        purchases.purchaseWith(
            purchaseProductParams,
            onError = { _, _ -> }
        ) { _, _ -> }

        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                mockActivity,
                appUserId,
                expectedDefaultSubscriptionOption.purchasingData,
                null,
                null,
                any()
            )
        }
    }

    @Test
    fun `when purchasing a package with multiple subscription options, we choose the default`() {
        val productId = "onemonth_freetrial"

        val basePlanSubscriptionOption = stubSubscriptionOption("base-plan-purchase-option", productId)
        val expectedDefaultSubscriptionOption = stubSubscriptionOption(
            "free-trial-purchase-option",
            pricingPhases = listOf(stubFreeTrialPricingPhase(), stubPricingPhase()),
            productId = productId
        )
        val storeProduct = stubStoreProduct(
            productId = productId,
            defaultOption = expectedDefaultSubscriptionOption,
            subscriptionOptions = listOf(expectedDefaultSubscriptionOption, basePlanSubscriptionOption)
        )
        val (_, offerings) = stubOfferings(storeProduct)

        mockQueryingProductDetails(storeProduct)
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!
        val purchasePackageParams = getPurchaseParams(packageToPurchase)
        purchases.purchaseWith(
            purchasePackageParams,
            onError = { _, _ -> }
        ) { _, _ -> }

        verify(exactly = 1) {
            mockBillingAbstract.makePurchaseAsync(
                mockActivity,
                appUserId,
                expectedDefaultSubscriptionOption.purchasingData,
                null,
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                any()
            )
        }
    }

    @Test
    fun `when purchasing a package as product change, completion block is called`() {
        val productId = "onemonth_freetrial"

        val (_, offerings) = stubOfferings(productId)
        mockQueryingProductDetails(productId, ProductType.SUBS)

        val purchaseToken = "crazy_purchase_token"

        val oldPurchase = mockPurchaseFound()

        var callCount = 0

        val purchasePackageUpgradeParams = getPurchaseParams(
            offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!,
            oldPurchase.productIds[0]
        )
        purchases.purchaseWith(
            purchasePackageUpgradeParams,
            onError = { _, _ ->
                fail("should be successful")
            }
        ) { _, _ ->
            callCount++
        }
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(
                offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!.product.id,
                purchaseToken,
                ProductType.SUBS
            )
        )
        assertThat(callCount).isEqualTo(1)
    }



    @Test
    fun `when purchasing a package as product change, error is forwarded`() {
        val productId = "onemonth_freetrial"
        val (_, offerings) = stubOfferings(productId)

        mockQueryingProductDetails(productId, ProductType.SUBS)

        val stubBillingResult = mockk<BillingResult>()
        every { stubBillingResult.responseCode } returns BillingClient.BillingResponseCode.ERROR

        val underlyingErrorMessage = PurchaseStrings.ERROR_FINDING_PURCHASE.format("oldProductId")
        val error = stubBillingResult.responseCode.billingResponseToPurchasesError(underlyingErrorMessage)

        val oldPurchase = mockPurchaseFound(error)

        var receivedError: PurchasesError? = null
        var receivedUserCancelled: Boolean? = null
        val purchasePackageUpgradeParams = getPurchaseParams(
            offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!,
            oldPurchase.productIds[0]
        )
        purchases.purchaseWith(
            purchasePackageUpgradeParams,
            onError = { error, userCancelled ->
                receivedError = error
                receivedUserCancelled = userCancelled
            }
        ) { _, _ ->
            fail("should be error")
        }
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(receivedUserCancelled).isFalse
    }

    @Test
    fun `when purchasing a package as product change, failures purchasing are forwarded`() {
        val productId = "onemonth_freetrial"
        val (_, offerings) = stubOfferings(productId)

        val oldPurchase = mockPurchaseFound()

        var receivedError: PurchasesError? = null
        var receivedUserCancelled: Boolean? = null
        val purchasePackageUpgradeParams =
            getPurchaseParams(
                offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!,
                oldPurchase.productIds[0]
            )
        purchases.purchaseWith(
            purchasePackageUpgradeParams,
            onError = { error, userCancelled ->
                receivedError = error
                receivedUserCancelled = userCancelled
            }
        ) { _, _ ->
            fail("should be error")
        }

        val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)

        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(receivedUserCancelled).isFalse
    }

    @Test
    fun `Send error if cannot find the old purchase associated when upgrading a productId`() {
        val (storeProduct, offerings) = stubOfferings("onemonth_freetrial")

        val message = PurchaseStrings.NO_EXISTING_PURCHASE
        val error = PurchasesError(PurchasesErrorCode.PurchaseInvalidError, message)

        val oldPurchase = mockPurchaseFound(error)

        var receivedError: PurchasesError? = null
        var receivedUserCancelled: Boolean? = null

        val purchasePackageUpgradeParams = getPurchaseParams(
            offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!,
            oldPurchase.productIds[0]
        )
        purchases.purchaseWith(
            purchasePackageUpgradeParams,
            onError = { error, userCancelled ->
                receivedError = error
                receivedUserCancelled = userCancelled
            }
        ) { _, _ -> }

        verify(exactly = 0) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!!.first().purchasingData,
                ReplaceProductInfo(oldPurchase, StoreReplacementMode.WITHOUT_PRORATION),
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                any()
            )
        }
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.PurchaseInvalidError)
        assertThat(receivedUserCancelled).isFalse
    }

    @Test
    fun `Send error if cannot find the old purchase associated when upgrading a product due to a billingclient error`() {
        val (storeProduct, offerings) = stubOfferings("onemonth_freetrial")
        val oldProductId = "oldProductId"

        val stubBillingResult = mockk<BillingResult>()
        every { stubBillingResult.responseCode } returns BillingClient.BillingResponseCode.ERROR

        val underlyingErrorMessage = PurchaseStrings.ERROR_FINDING_PURCHASE.format(oldProductId)
        val error =
            stubBillingResult.responseCode.billingResponseToPurchasesError(underlyingErrorMessage)

        val oldPurchase = mockPurchaseFound(error)

        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                productId = oldProductId,
                onCompletion = any(),
                onError = captureLambda()
            )
        } answers {
            val underlyingErrorMessage = PurchaseStrings.ERROR_FINDING_PURCHASE.format(oldProductId)
            val error =
                stubBillingResult.responseCode.billingResponseToPurchasesError(underlyingErrorMessage)
            lambda<(PurchasesError) -> Unit>().captured.invoke(error)
        }

        var receivedError: PurchasesError? = null
        var receivedUserCancelled: Boolean? = null

        val purchasePackageUpgradeParams = getPurchaseParams(
            offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!,
            oldPurchase.productIds[0]
        )
        purchases.purchaseWith(
            purchasePackageUpgradeParams,
            onError = { error, userCancelled ->
                receivedError = error
                receivedUserCancelled = userCancelled
            }
        ) { _, _ -> }

        verify(exactly = 0) {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!!.first().purchasingData,
                ReplaceProductInfo(oldPurchase, StoreReplacementMode.WITHOUT_PRORATION),
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                any()
            )
        }
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(receivedUserCancelled).isFalse()
    }

    @Test
    fun `product not found when querying productId details while purchasing still posts product`() {
        val productId = "productId"
        val purchaseToken = "token"

        mockStoreProduct(listOf(productId), emptyList(), ProductType.INAPP)

        val transactions = getMockedPurchaseList(
            productId,
            purchaseToken,
            ProductType.INAPP,
            PresentedOfferingContext("offering_a"),
        )

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(transactions)
        verify(exactly = 1) {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = transactions[0],
                storeProduct = null,
                subscriptionOptionForProductIDs = null,
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun `isPersonalizedPrice value is passed through to purchase`() {
        val storeProduct = stubStoreProduct("abc")
        val expectedPersonalizedPrice = true

        val purchaseParams = getPurchaseParams(storeProduct, null, expectedPersonalizedPrice)

        purchases.purchaseWith(
            purchaseParams
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!![0].purchasingData,
                null,
                any(),
                expectedPersonalizedPrice
            )
        }
    }

    @Test
    fun `isPersonalizedPrice value is passed through to product change purchase`() {
        val storeProduct = stubStoreProduct("abc")
        val expectedPersonalizedPrice = true
        val oldSubId = "123"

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

        val upgradePurchaseParams = getPurchaseParams(storeProduct, oldSubId, expectedPersonalizedPrice)

        purchases.purchaseWith(
            upgradePurchaseParams
        ) { _, _ -> }

        val expectedReplaceProductInfo = ReplaceProductInfo(
            oldTransaction,
            StoreReplacementMode.WITHOUT_PRORATION
        )

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!![0].purchasingData,
                expectedReplaceProductInfo,
                any(),
                expectedPersonalizedPrice
            )
        }
    }

    @Test
    fun `isPersonalizedPrice defaults to null for purchase with purchaseparams`() {
        val (_, offerings) = stubOfferings("onemonth_freetrial")
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!

        val purchaseParams = PurchaseParams.Builder(mockActivity, packageToPurchase).build()

        purchases.purchaseWith(
            purchaseParams
        ) { _, _ -> }

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                packageToPurchase.product.purchasingData,
                null,
                PresentedOfferingContext(STUB_OFFERING_IDENTIFIER),
                null
            )
        }
    }

    @Test
    fun `isPersonalizedPrice value defaults to null for product change purchase`() {
        val storeProduct = stubStoreProduct("abc")
        val oldSubId = "123"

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

        val upgradePurchaseParams = getPurchaseParams(storeProduct, oldSubId)

        purchases.purchaseWith(
            upgradePurchaseParams
        ) { _, _ -> }

        val expectedReplaceProductInfo = ReplaceProductInfo(
            oldTransaction,
            StoreReplacementMode.WITHOUT_PRORATION
        )

        verify {
            mockBillingAbstract.makePurchaseAsync(
                eq(mockActivity),
                eq(appUserId),
                storeProduct.subscriptionOptions!![0].purchasingData,
                expectedReplaceProductInfo,
                any(),
                null
            )
        }
    }

    @Test
    fun `when making a purchase, backup manager is notified of data change`() {
        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"

        mockQueryingProductDetails(productId, ProductType.SUBS)

        val storeProduct = stubStoreProduct(productId)
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())
        var callCount = 0
        purchases.purchaseWith(
            purchaseParams,
            onSuccess = { _, _ ->
                callCount++
            }, onError = { _, _ -> fail("should be successful") })

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)
        )

        verify(exactly = 1) {
            mockBackupManager.dataChanged()
        }
        assertThat(callCount).isEqualTo(1)
    }

    // endregion

    // region customer info

    @Test
    fun doesNotGetCustomerInfoOnCreated() {
        verify(exactly = 0) {
            mockCustomerInfoHelper.retrieveCustomerInfo(appUserId, any(), any(), any())
        }
    }

    @Test
    fun `getCustomerInfo for a given app user ID asks about exactly that user`() {
        val callback = mockk<ReceiveCustomerInfoCallback>(relaxed = true)

        purchases.purchasesOrchestrator.getCustomerInfo(
            appUserID = "other_user",
            fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
            trackDiagnostics = true,
            callback = callback,
        )

        verify(exactly = 1) {
            mockCustomerInfoHelper.retrieveCustomerInfo(
                "other_user",
                CacheFetchPolicy.FETCH_CURRENT,
                appInBackground = false,
                allowSharingPlayStoreAccount = false,
                trackDiagnostics = true,
                callback = callback,
            )
        }
    }

    @Test
    fun `getCustomerInfo without an explicit app user ID asks about the current user`() {
        val callback = mockk<ReceiveCustomerInfoCallback>(relaxed = true)

        purchases.purchasesOrchestrator.getCustomerInfo(
            fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
            trackDiagnostics = false,
            callback = callback,
        )

        verify(exactly = 1) {
            mockCustomerInfoHelper.retrieveCustomerInfo(
                appUserId,
                CacheFetchPolicy.FETCH_CURRENT,
                appInBackground = false,
                allowSharingPlayStoreAccount = false,
                trackDiagnostics = false,
                callback = callback,
            )
        }
    }

    @Test
    fun `fetch customer info on foregrounded if it's stale`() {
        mockCacheStale(customerInfoStale = true)
        mockSynchronizeSubscriberAttributesForAllUsers()
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) {
            mockCustomerInfoHelper.retrieveCustomerInfo(
                appUserId,
                CacheFetchPolicy.FETCH_CURRENT,
                false,
                any(),
                callback = any(),
            )
        }
    }

    @Test
    fun `does not fetch customer info on foregrounded if custom entitlement computation mode`() {
        buildPurchases(anonymous = false, customEntitlementComputation = true)
        mockCacheStale(customerInfoStale = true)
        mockSynchronizeSubscriberAttributesForAllUsers()
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 0) {
            mockCustomerInfoHelper.retrieveCustomerInfo(any(), any(), any(), any())
        }
    }

    @Test
    fun `standard checkpoint foreground stays inactive when remote config is disabled`() {
        every { mockRemoteConfigManager.isDisabled } returns true
        buildPurchases(anonymous = false, customEntitlementComputation = true)
        mockSynchronizeSubscriberAttributesForAllUsers()
        mockOfferingsManagerAppForeground()
        val orchestrator = Purchases.sharedInstance.purchasesOrchestrator

        orchestrator.onAppForegrounded()
        assertThat(orchestrator.isCurrentCheckpointForeground(1L)).isFalse()

        orchestrator.onAppBackgrounded()
        orchestrator.onAppForegrounded()
        assertThat(orchestrator.isCurrentCheckpointForeground(1L)).isFalse()
    }

    @Test
    fun `checks promotional entitlement expirations on foregrounded`() {
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) {
            mockCustomerInfoUpdateHandler.checkPromotionalEntitlementExpirations()
        }
    }

    @Test
    fun `fetch product entitlement mapping on foreground if it's stale`() {
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) {
            mockOfflineEntitlementsManager.updateProductEntitlementMappingCache()
        }
    }

    @Test
    fun `foreground starts product entitlement mapping update before fetching customer info`() {
        mockCacheStale(customerInfoStale = true)
        mockSynchronizeSubscriberAttributesForAllUsers()
        mockOfferingsManagerAppForeground()

        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()

        verifyOrder {
            mockRemoteConfigManager.refreshRemoteConfigIfStale(any(), any(), any())
            mockOfflineEntitlementsManager.updateProductEntitlementMappingCache()
            mockCustomerInfoHelper.retrieveCustomerInfo(any(), any(), any(), any(), any(), any())
        }
    }

    @Test
    fun `does not fetch purchaser info on foregrounded if it's not stale`() {
        mockCacheStale()
        mockSynchronizeSubscriberAttributesForAllUsers()
        purchases.purchasesOrchestrator.state = purchases.purchasesOrchestrator.state.copy(firstTimeInForeground = false)
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 0) {
            mockCustomerInfoHelper.retrieveCustomerInfo(
                appUserId,
                CacheFetchPolicy.FETCH_CURRENT,
                false,
                any()
            )
        }
        verify(exactly = 1) {
            mockCache.isCustomerInfoCacheStale(appInBackground = false, appUserID = appUserId)
        }
    }

    // endregion

    // region Diagnostics sync

    @Test
    fun `diagnostics is synced on app foregrounded`() {
        verify(exactly = 0) { mockDiagnosticsSynchronizer.syncDiagnosticsFileIfNeeded() }
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockDiagnosticsSynchronizer.syncDiagnosticsFileIfNeeded() }
    }

    @Test
    fun `diagnostics is synced only on first app foregrounded`() {
        verify(exactly = 0) { mockDiagnosticsSynchronizer.syncDiagnosticsFileIfNeeded() }
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockDiagnosticsSynchronizer.syncDiagnosticsFileIfNeeded() }
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockDiagnosticsSynchronizer.syncDiagnosticsFileIfNeeded() }
    }

    @Test
    fun `sdk settings are resolved only on first app foregrounded`() {
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockSdkSettingsConfigProvider.ensureSettingsDelivered() }
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockSdkSettingsConfigProvider.ensureSettingsDelivered() }
    }

    @Test
    fun `sdk settings changes apply the remote diagnostics setting`() {
        val orchestrator = Purchases.sharedInstance.purchasesOrchestrator

        orchestrator.onSdkSettingsChanged(SdkSettings(diagnostics = DiagnosticsSettings(enabled = false)))
        verify(exactly = 1) { mockDiagnosticsTracker.applyRemoteCollectionSetting(false) }

        orchestrator.onSdkSettingsChanged(SdkSettings.DEFAULT)
        verify(exactly = 1) { mockDiagnosticsTracker.applyRemoteCollectionSetting(null) }
    }

    // endregion Diagnostics sync

    // region Diagnostics event - Get Purchases

    @Test
    fun `getProducts tracks diagnostics on start`() {
        val productIds = listOf("onemonth_freetrial")
        mockStoreProduct(productIds, productIds, ProductType.SUBS)

        purchases.getProducts(
            productIds,
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {}
                override fun onError(error: PurchasesError) {}
            }
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGetProductsStarted(productIds.toSet())
        }
    }

    @Test
    fun `getProducts tracks diagnostics on success`() {
        val productIds = listOf("onemonth_freetrial")
        mockStoreProduct(productIds, productIds, ProductType.SUBS)

        mockStoreProduct(productIds, productIds, ProductType.SUBS)

        every { mockDateProvider.now } returnsMany listOf(
            Date(0),
            Date(123) // End time
        )

        purchases.getProducts(
            productIds,
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {}
                override fun onError(error: PurchasesError) {}
            }
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGetProductsResult(
                requestedProductIds = productIds.toSet(),
                notFoundProductIds = emptySet(),
                errorMessage = null,
                errorCode = null,
                responseTime = 123.milliseconds
            )
        }
    }

    @Test
    fun `getProducts tracks diagnostics with INAPP and SUBS queries`() {
        val subscriptionProductId = "subscription"
        val inAppProductId = "inapp"
        val productIds = listOf(subscriptionProductId, inAppProductId)

        every { mockDateProvider.now } returnsMany listOf(
            Date(0),
            Date(123),
        )
        mockStoreProduct(productIds, listOf(subscriptionProductId), ProductType.SUBS)
        mockStoreProduct(listOf(inAppProductId), listOf(inAppProductId), ProductType.INAPP)

        purchases.getProducts(
            productIds,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) = Unit
                override fun onError(error: PurchasesError) = fail("shouldn't be error")
            },
        )

        verifyOrder {
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.SUBS,
                productIds.toSet(),
                false,
                any(),
                any(),
            )
            mockBillingAbstract.queryProductDetailsAsync(
                ProductType.INAPP,
                setOf(inAppProductId),
                true,
                any(),
                any(),
            )
        }
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGetProductsResult(
                requestedProductIds = productIds.toSet(),
                notFoundProductIds = emptySet(),
                errorMessage = null,
                errorCode = null,
                responseTime = 123.milliseconds,
            )
        }
    }

    @Test
    fun `getProducts tracks diagnostics on error`() {
        val productIds = setOf("product_1", "product_2")
        val error = PurchasesError(PurchasesErrorCode.ConfigurationError, "Test error")

        every { mockDateProvider.now } returnsMany listOf(
            Date(0),  // Start time
            Date(123) // End time
        )

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                productType = ProductType.SUBS,
                productIds = productIds,
                logUnfetchedProducts = any(),
                onReceive = any(),
                onError = captureLambda()
            )
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(error)
        }

        purchases.getProducts(
            productIds.toList(),
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {}
                override fun onError(error: PurchasesError) {}
            }
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGetProductsResult(
                requestedProductIds = productIds,
                notFoundProductIds = productIds,
                errorMessage = error.message,
                errorCode = error.code.code,
                responseTime = 123.milliseconds
            )
        }
    }

    @Test
    fun `getProducts tracks diagnostics with not found products`() {
        val foundProductIds = setOf("product_1")
        val notFoundProductIds = setOf("product_2")
        val requestedProductIds = foundProductIds + notFoundProductIds

        every { mockDateProvider.now } returnsMany listOf(
            Date(0),  // Start time
            Date(123) // End time
        )

        mockStoreProduct(
            requestedProductIds.toList(),
            foundProductIds.toList(),
            ProductType.SUBS
        )

        purchases.getProducts(
            requestedProductIds.toList(),
            ProductType.SUBS,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {}
                override fun onError(error: PurchasesError) {}
            }
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGetProductsResult(
                requestedProductIds = requestedProductIds,
                notFoundProductIds = notFoundProductIds,
                errorMessage = null,
                errorCode = null,
                responseTime = 123.milliseconds
            )
        }
    }

    // endregion Diagnostics event - Get Purchases

    // region Diagnostics event - Restore purchases

    @Test
    fun `restore purchases tracks restore purchases started event`() {
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = captureLambda(),
                onReceivePurchaseHistoryError = any(),
            )
        } answers {
            lambda<(List<Purchase>) -> Unit>().captured.invoke(kotlin.collections.emptyList())
        }

        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        purchases.restorePurchases(mockCompletion)

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackRestorePurchasesStarted()
        }
    }

    @Test
    fun `restore purchases tracks restore purchases result event on success`() {
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = captureLambda(),
                onReceivePurchaseHistoryError = any(),
            )
        } answers {
            lambda<(List<Purchase>) -> Unit>().captured.invoke(kotlin.collections.emptyList())
        }

        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        purchases.restorePurchases(mockCompletion)

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackRestorePurchasesResult(
                errorCode = null,
                errorMessage = null,
                responseTime = any(),
            )
        }
    }

    @Test
    fun `restore purchases tracks restore purchases result event on error`() {
        every {
            mockBillingAbstract.queryAllPurchases(
                appUserID = appUserId,
                onReceivePurchaseHistory = any(),
                onReceivePurchaseHistoryError = captureLambda(),
            )
        } answers {
            lambda<(PurchasesError) -> Unit>().captured.invoke(PurchasesError(PurchasesErrorCode.StoreProblemError))
        }

        val mockCompletion = mockk<ReceiveCustomerInfoCallback>(relaxed = true)
        purchases.restorePurchases(mockCompletion)

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackRestorePurchasesResult(
                errorCode = PurchasesErrorCode.StoreProblemError.code,
                errorMessage = "There was a problem with the store.",
                responseTime = any(),
            )
        }
    }

    // endregion Diagnostics event - Restore purchases

    // region Diagnostics event - Purchase

    @Test
    fun `purchase tracks purchaseStart diagnostics event`() {
        val (_, offerings) = stubOfferings(subProductId)
        val packageToPurchase = offerings[STUB_OFFERING_IDENTIFIER]!!.monthly!!
        val purchasePackageParams = getPurchaseParams(packageToPurchase)
        purchases.purchaseWith(
            purchasePackageParams
        ) { _, _ -> }

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackPurchaseStarted(subProductId, ProductType.SUBS)
        }
    }

    @Test
    fun `purchase tracks purchaseResult diagnostics event on success`() {
        mockQueryingProductDetails(inAppProductId, ProductType.INAPP)

        val stubOtpProduct = stubINAPPStoreProduct(inAppProductId)
        val purchaseParams = PurchaseParams.Builder(
            mockActivity,
            stubOtpProduct
        )

        purchases.purchaseWith(
            purchaseParams.build(),
            onSuccess = { _, _ -> }
        )

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(inAppProductId, "crazy_purchase_token", ProductType.INAPP)
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackPurchaseResult(
                inAppProductId,
                ProductType.INAPP,
                errorCode = null,
                errorMessage = null,
                responseTime = any(),
                verificationResult = VerificationResult.VERIFIED,
            )
        }
    }

    @Test
    fun `purchase tracks purchaseResult diagnostics event on error`() {
        val storeProduct = stubStoreProduct("productId")
        val purchaseParams = getPurchaseParams(storeProduct.subscriptionOptions!!.first())

        purchases.purchaseWith(
            purchaseParams,
            onSuccess = { _, _ -> fail("Expected error") }
        )

        val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackPurchaseResult(
                "productId",
                ProductType.SUBS,
                errorCode = error.code.code,
                errorMessage = error.message,
                responseTime = any(),
                verificationResult = null,
            )
        }
    }

    @Test
    fun `purchase product change tracks purchaseStart diagnostics event`() {
        val productId = "onemonth_freetrial"
        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)
        val oldPurchase = mockPurchaseFound()
        val productChangeParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(),
            oldPurchase.productIds.first()
        )

        purchases.purchaseWith(
            productChangeParams,
            onSuccess = { _, _ -> }
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackPurchaseStarted(productId, ProductType.SUBS)
        }
    }

    @Test
    fun `purchase product change tracks purchaseResult diagnostics event on success`() {
        mockCustomerInfo(VerificationResult.VERIFIED_ON_DEVICE)

        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"
        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)
        val oldPurchase = mockPurchaseFound()
        val productChangeParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(),
            oldPurchase.productIds.first()
        )
        purchases.purchaseWith(
            productChangeParams,
            onSuccess = { _, _ -> }
        )

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(
            getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackPurchaseResult(
                productId,
                ProductType.SUBS,
                errorCode = null,
                errorMessage = null,
                responseTime = any(),
                verificationResult = VerificationResult.VERIFIED_ON_DEVICE,
            )
        }
    }

    @Test
    fun `purchase product change tracks purchaseResult diagnostics event on error`() {
        val productId = "onemonth_freetrial"
        val storeProduct = mockQueryingProductDetails(productId, ProductType.SUBS)
        val oldPurchase = mockPurchaseFound()
        val productChangeParams = getPurchaseParams(
            storeProduct.subscriptionOptions!!.first(),
            oldPurchase.productIds.first()
        )
        purchases.purchaseWith(
            productChangeParams,
            onSuccess = { _, _ -> fail("Expected error") }
        )

        val error = PurchasesError(PurchasesErrorCode.StoreProblemError)
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(error)

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackPurchaseResult(
                productId,
                ProductType.SUBS,
                errorCode = error.code.code,
                errorMessage = error.message,
                responseTime = any(),
                verificationResult = null,
            )
        }
    }

    // endregion Diagnostics event - Purchase

    @Test
    fun `paywall events synced on app foregrounded`() {
        verify(exactly = 0) { mockEventsManager.flushEvents() }
        mockOfferingsManagerAppForeground()
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockEventsManager.flushEvents(Delay.DEFAULT) }
    }

    @Test
    fun `paywall events synced on app backgrounded`() {
        verify(exactly = 0) { mockEventsManager.flushEvents() }
        Purchases.sharedInstance.purchasesOrchestrator.onAppBackgrounded()
        verify(exactly = 1) { mockEventsManager.flushEvents(Delay.NONE) }
    }

    // endregion

    // region offerings

    @Test
    fun `on foreground delegates logic`() {
        mockSynchronizeSubscriberAttributesForAllUsers()
        every { mockOfferingsManager.onAppForeground(any()) } just Runs
        Purchases.sharedInstance.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) { mockOfferingsManager.onAppForeground(appUserId) }
    }

    @Test
    fun `getOfferings success calls success callback`() {
        val offerings = mockOfferingsManagerGetOfferings()
        var receivedOfferings: Offerings? = null
        Purchases.sharedInstance.getOfferingsWith(
            onError = { fail("Expected success") },
            onSuccess = { receivedOfferings = it }
        )
        assertThat(receivedOfferings).isEqualTo(offerings)
    }

    @Test
    fun `getOfferings error calls error callback`() {
        val error = PurchasesError(PurchasesErrorCode.UnknownError)
        mockOfferingsManagerGetOfferings(error)
        var receivedError: PurchasesError? = null
        Purchases.sharedInstance.getOfferingsWith(
            onError = { receivedError = it },
            onSuccess = { fail("Expected error") }
        )
        assertThat(receivedError).isEqualTo(error)
    }

    // endregion

    // region overridePreferredUILocale

    @Test
    fun `overridePreferredUILocale clears cache before fetching`() {
        every { mockOfferingsManager.clearInMemoryOfferingsCache() } just Runs
        mockOfferingsManagerGetOfferings()

        val result = Purchases.sharedInstance.purchasesOrchestrator.overridePreferredUILocale("fr_FR")

        assertThat(result).isTrue
        verifyOrder {
            mockOfferingsManager.clearInMemoryOfferingsCache()
            mockOfferingsManager.getOfferings(appUserId, any(), any(), any())
        }
    }

    @Test
    fun `overridePreferredUILocale returns false if locale unchanged`() {
        val result = Purchases.sharedInstance.purchasesOrchestrator.overridePreferredUILocale(null)

        assertThat(result).isFalse
        verify(exactly = 0) { mockOfferingsManager.clearInMemoryOfferingsCache() }
        verify(exactly = 0) { mockOfferingsManager.getOfferings(any(), any(), any(), any()) }
    }

    @Test
    fun `overridePreferredUILocale skips cache clear and fetch when rate limited`() {
        every { mockOfferingsManager.clearInMemoryOfferingsCache() } just Runs
        mockOfferingsManagerGetOfferings()

        val result1 = Purchases.sharedInstance.purchasesOrchestrator.overridePreferredUILocale("fr_FR")
        val result2 = Purchases.sharedInstance.purchasesOrchestrator.overridePreferredUILocale("es_ES")
        val result3 = Purchases.sharedInstance.purchasesOrchestrator.overridePreferredUILocale("de_DE")

        assertThat(result1).isTrue
        assertThat(result2).isTrue
        assertThat(result3).isFalse
        verify(exactly = 2) { mockOfferingsManager.clearInMemoryOfferingsCache() }
        verify(exactly = 2) { mockOfferingsManager.getOfferings(any(), any(), any(), any()) }
    }

    @Test
    fun `overridePreferredUILocale returns true even when fetch fails`() {
        every { mockOfferingsManager.clearInMemoryOfferingsCache() } just Runs
        val error = PurchasesError(PurchasesErrorCode.NetworkError, "test error")
        mockOfferingsManagerGetOfferings(error)

        val result = Purchases.sharedInstance.purchasesOrchestrator.overridePreferredUILocale("ja_JP")

        assertThat(result).isTrue
        verify(exactly = 1) { mockOfferingsManager.clearInMemoryOfferingsCache() }
    }

    // endregion

    // region restoring

    @Test
    fun isRestoreWhenUsingNullAppUserID() {
        anonymousSetup(true)

        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"

        mockQueryingProductDetails(productId, ProductType.SUBS)
        val transactions = getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(transactions)
        verify {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = transactions[0],
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = true,
                appUserID = randomAppUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    @Test
    fun doesntRestoreNormally() {
        val productId = "onemonth_freetrial"
        val purchaseToken = "crazy_purchase_token"

        mockQueryingProductDetails(productId, ProductType.SUBS)
        val transactions = getMockedPurchaseList(productId, purchaseToken, ProductType.SUBS)

        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(transactions)

        verify {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = transactions[0],
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = false,
                appUserID = appUserId,
                initiationSource = initiationSource,
                sdkOriginated = false,
                onSuccess = any(),
                onError = any()
            )
        }
    }

    // endregion

    // region teardown

    @Test
    fun `when closing instance, activity lifecycle callbacks are unregistered`() {
        every {
            mockLifecycle.removeObserver(any())
        } just Runs
        purchases.close()
        verify(exactly = 1) {
            mockLifecycle.removeObserver(any())
        }
    }

    @Test
    fun closeCloses() {
        mockCloseActions()

        purchases.close()
        verifyClose()
    }

    @Test
    fun `when closing instance, the customer info update handler is closed`() {
        mockCloseActions()

        purchases.close()

        verify(exactly = 1) {
            mockCustomerInfoUpdateHandler.close()
        }
    }

    @Test
    fun `when closing instance, the remote config manager is closed`() {
        mockCloseActions()

        purchases.close()

        verify(exactly = 1) {
            mockRemoteConfigManager.close()
        }
    }

    // endregion

    // region getWorkflow

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `presentation allows waiting for a refresh on a miss even without a paywall marker`() {
        val offering = Offering("launch", "Launch", emptyMap(), emptyList())
        assertThat(offering.hasPaywall).isFalse()
        coEvery {
            mockWorkflowManager.resolveWorkflowForPresentation("launch", any())
        } returns WorkflowResolution.NoWorkflow

        runBlocking { purchases.purchasesOrchestrator.resolveWorkflowForPresentation(offering) }

        coVerify(exactly = 1) {
            mockWorkflowManager.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true)
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `renderable preview components skip the refresh wait on a miss`() {
        val offering = Offering("preview", "Preview", emptyMap(), emptyList(), paywallComponents = mockk())
        coEvery {
            mockWorkflowManager.resolveWorkflowForPresentation("preview", any())
        } returns WorkflowResolution.NoWorkflow

        runBlocking { purchases.purchasesOrchestrator.resolveWorkflowForPresentation(offering) }

        coVerify(exactly = 1) {
            mockWorkflowManager.resolveWorkflowForPresentation("preview", waitForRefreshOnMiss = false)
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `getWorkflow delivers the manager success result to the caller`() {
        val expected = mockk<PublishedWorkflow>()
        coEvery { mockWorkflowManager.getWorkflow("wf_1") } returns expected

        val result = runBlocking { purchases.purchasesOrchestrator.getWorkflow("wf_1") }

        assertThat(result).isEqualTo(expected)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `getWorkflow surfaces the manager error to the caller`() {
        val expectedError = PurchasesError(PurchasesErrorCode.UnknownError, "boom")
        coEvery { mockWorkflowManager.getWorkflow("wf_1") } throws PurchasesException(expectedError)

        val thrown = runBlocking {
            runCatching { purchases.purchasesOrchestrator.getWorkflow("wf_1") }.exceptionOrNull()
        }

        assertThat(thrown).isInstanceOf(PurchasesException::class.java)
        assertThat((thrown as PurchasesException).error).isEqualTo(expectedError)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `getWorkflow returns ConfigurationError and never calls manager when uiPreviewMode is true`() {
        buildPurchases(anonymous = true, uiPreviewMode = true)

        val thrown = runBlocking {
            runCatching { purchases.purchasesOrchestrator.getWorkflow("wf_1") }.exceptionOrNull()
        }

        assertThat(thrown).isInstanceOf(PurchasesException::class.java)
        assertThat((thrown as PurchasesException).error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflow(any()) }
    }

    // endregion

    // region getUiConfig

    @Test
    fun `getUiConfig delivers the provider's result to the caller`() {
        val expected = emptyUiConfig()
        coEvery { mockUiConfigProvider.getUiConfig() } returns expected

        val received = runBlocking { purchases.purchasesOrchestrator.getUiConfig() }

        assertThat(received).isEqualTo(expected)
    }

    @Test
    fun `getUiConfig throws UnknownError when the provider returns null`() {
        coEvery { mockUiConfigProvider.getUiConfig() } returns null

        assertThatExceptionOfType(PurchasesException::class.java)
            .isThrownBy { runBlocking { purchases.purchasesOrchestrator.getUiConfig() } }
            .extracting { it.code }
            .isEqualTo(PurchasesErrorCode.UnknownError)
    }

    @Test
    fun `getUiConfig propagates a provider failure to the caller without wrapping it`() {
        val failure = RuntimeException("boom")
        coEvery { mockUiConfigProvider.getUiConfig() } throws failure

        assertThatExceptionOfType(RuntimeException::class.java)
            .isThrownBy { runBlocking { purchases.purchasesOrchestrator.getUiConfig() } }
            .isSameAs(failure)
    }

    @Test
    fun `getUiConfig throws ConfigurationError and never calls the provider when uiPreviewMode is true`() {
        buildPurchases(anonymous = true, uiPreviewMode = true)

        assertThatExceptionOfType(PurchasesException::class.java)
            .isThrownBy { runBlocking { purchases.purchasesOrchestrator.getUiConfig() } }
            .extracting { it.code }
            .isEqualTo(PurchasesErrorCode.ConfigurationError)
        coVerify(exactly = 0) {
            mockUiConfigProvider.getUiConfig()
        }
    }

    // endregion

    // region queryPurchases

    @Test
    fun `on billing wrapper connected, sync pending purchases`() {
        mockGetStorefront()
        capturedBillingWrapperStateListener.captured.onConnected()
        verify(exactly = 1) {
            mockPostPendingTransactionsHelper.syncPendingPurchaseQueue(any(), any())
        }
    }

    @Test
    fun `on app foregrounded sync pending purchases`() {
        mockSynchronizeSubscriberAttributesForAllUsers()
        mockOfferingsManagerAppForeground()
        purchases.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) {
            mockPostPendingTransactionsHelper.syncPendingPurchaseQueue(any(), any())
        }
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded refreshes remote config`() {
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                appUserId,
                any(),
                any(),
                captureLambda(),
            )
        } answers { lambda<() -> Unit>().captured.invoke() }
        every {
            mockOfferingsManager.getOfferings(appUserId, false, any(), any(), fetchCurrent = true)
        } just Runs

        purchases.purchasesOrchestrator.syncAttributesAndOfferingsIfNeeded(
            object : SyncAttributesAndOfferingsCallback {
                override fun onSuccess(offerings: Offerings) {}
                override fun onError(error: PurchasesError) {}
            },
        )

        verify(exactly = 1) {
            mockRemoteConfigManager.refreshRemoteConfig(false, appUserId, RemoteConfigFetchContext.Read)
        }
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded returns attribute sync error without fetching offerings`() {
        val expectedError = PurchasesError(PurchasesErrorCode.NetworkError)
        assertAttributeSyncErrorBlocksOfferings(expectedError)
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded fetches offerings for reserved attribute 7263 error`() {
        val expectedError = PurchasesError(PurchasesErrorCode.InvalidSubscriberAttributesError)
        buildPurchasesWithAttributeSyncError(
            expectedError,
            listOf(
                SubscriberAttributeError(
                    "\$idfv",
                    "IDFV cannot be modified.",
                    BackendErrorCode.BackendInvalidSubscriberAttributes.value,
                ),
            ),
        )
        every {
            mockOfferingsManager.getOfferings(appUserId, false, any(), any(), fetchCurrent = true)
        } just Runs

        purchases.purchasesOrchestrator.syncAttributesAndOfferingsIfNeeded(
            object : SyncAttributesAndOfferingsCallback {
                override fun onSuccess(offerings: Offerings) {}
                override fun onError(error: PurchasesError) = fail("Expected offerings to be fetched")
            },
        )

        verify(exactly = 1) {
            mockOfferingsManager.getOfferings(appUserId, false, any(), any(), fetchCurrent = true)
        }
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded returns custom attribute 7263 error`() {
        val expectedError = PurchasesError(PurchasesErrorCode.InvalidSubscriberAttributesError)
        assertAttributeSyncErrorBlocksOfferings(
            expectedError,
            listOf(
                SubscriberAttributeError(
                    "favorite_color",
                    "Value is too long.",
                    BackendErrorCode.BackendInvalidSubscriberAttributes.value,
                ),
            ),
        )
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded returns mixed attribute 7263 error`() {
        val expectedError = PurchasesError(PurchasesErrorCode.InvalidSubscriberAttributesError)
        assertAttributeSyncErrorBlocksOfferings(
            expectedError,
            listOf(
                SubscriberAttributeError(
                    "\$idfv",
                    "IDFV cannot be modified.",
                    BackendErrorCode.BackendInvalidSubscriberAttributes.value,
                ),
                SubscriberAttributeError(
                    "favorite_color",
                    "Value is too long.",
                    BackendErrorCode.BackendInvalidSubscriberAttributes.value,
                ),
            ),
        )
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded returns 7263 error without attribute details`() {
        val expectedError = PurchasesError(PurchasesErrorCode.InvalidSubscriberAttributesError)
        assertAttributeSyncErrorBlocksOfferings(expectedError)
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded returns reserved attribute 7264 error`() {
        val expectedError = PurchasesError(PurchasesErrorCode.InvalidSubscriberAttributesError)
        assertAttributeSyncErrorBlocksOfferings(
            expectedError,
            listOf(
                SubscriberAttributeError(
                    "\$idfv",
                    "IDFV cannot be modified.",
                    BackendErrorCode.BackendInvalidSubscriberAttributesBody.value,
                ),
            ),
        )
    }

    private fun assertAttributeSyncErrorBlocksOfferings(
        expectedError: PurchasesError,
        attributeErrors: List<SubscriberAttributeError> = emptyList(),
    ) {
        buildPurchasesWithAttributeSyncError(expectedError, attributeErrors)
        every {
            mockOfferingsManager.getOfferings(appUserId, false, any(), any(), fetchCurrent = true)
        } just Runs

        var receivedError: PurchasesError? = null
        purchases.purchasesOrchestrator.syncAttributesAndOfferingsIfNeeded(
            object : SyncAttributesAndOfferingsCallback {
                override fun onSuccess(offerings: Offerings) = fail("Expected attribute sync to fail")

                override fun onError(error: PurchasesError) {
                    receivedError = error
                }
            },
        )

        assertThat(receivedError).isEqualTo(expectedError)
        verify(exactly = 0) {
            mockOfferingsManager.getOfferings(appUserId, false, any(), any(), fetchCurrent = true)
        }
    }

    private fun buildPurchasesWithAttributeSyncError(
        error: PurchasesError,
        attributeErrors: List<SubscriberAttributeError> = emptyList(),
    ) {
        val subscriberAttribute = SubscriberAttribute("key", "value", isSynced = false)
        val subscriberAttributesCache = mockk<SubscriberAttributesCache>()
        val subscriberAttributesPoster = mockk<SubscriberAttributesPoster>()

        every {
            subscriberAttributesCache.getUnsyncedSubscriberAttributes()
        } returns mapOf(appUserId to mapOf("key" to subscriberAttribute))
        every {
            subscriberAttributesPoster.postSubscriberAttributes(
                any(),
                appUserId,
                any(),
                any(),
                captureLambda(),
            )
        } answers {
            lambda<(PurchasesError, Boolean, List<SubscriberAttributeError>) -> Unit>().captured.invoke(
                error,
                false,
                attributeErrors,
            )
        }

        val subscriberAttributesManager = SubscriberAttributesManager(
            subscriberAttributesCache,
            subscriberAttributesPoster,
            mockk<DeviceIdentifiersFetcher>(),
            deviceIdentifierCollectionMode = DeviceIdentifierCollectionMode.AUTOMATIC,
        )
        buildPurchases(
            anonymous = false,
            subscriberAttributesManager = subscriberAttributesManager,
        )
    }

    @Test
    fun `syncAttributesAndOfferingsIfNeeded does not refresh remote config when rate limited`() {
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
                appUserId,
                any(),
                any(),
                captureLambda(),
            )
        } answers { lambda<() -> Unit>().captured.invoke() }
        every {
            mockOfferingsManager.getOfferings(appUserId, false, any(), any(), any())
        } just Runs

        val callback = object : SyncAttributesAndOfferingsCallback {
            override fun onSuccess(offerings: Offerings) {}
            override fun onError(error: PurchasesError) {}
        }
        // The rate limiter allows 5 calls per minute; the 6th takes the rate-limited early-return branch,
        // which serves cached offerings and must not force a remote config refresh.
        repeat(6) { purchases.purchasesOrchestrator.syncAttributesAndOfferingsIfNeeded(callback) }

        verify(exactly = 5) {
            mockRemoteConfigManager.refreshRemoteConfig(false, appUserId, RemoteConfigFetchContext.Read)
        }
    }

    // endregion

    @Test
    fun `on billing wrapper connection ready, gets storefront`() {
        mockGetStorefront()
        capturedBillingWrapperStateListener.captured.onConnectionReady()
        verify(exactly = 1) {
            mockBillingAbstract.getStorefront(any(), any())
        }
    }

    @Test
    fun `on billing wrapper connected, does not get storefront again`() {
        mockGetStorefront()
        capturedBillingWrapperStateListener.captured.onConnected()
        verify(exactly = 0) {
            mockBillingAbstract.getStorefront(any(), any())
        }
    }

    // region Private Methods
    private fun mockSynchronizeSubscriberAttributesForAllUsers() {
        every {
            mockSubscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(appUserId, any(), any())
        } just Runs
    }

    private fun mockCloseActions() {
        every {
            mockLifecycleOwner.lifecycle
        } returns mockLifecycle
        every {
            mockLifecycle.removeObserver(any())
        } just Runs
        every {
            mockBackend.close()
        } just Runs
        every {
            mockBillingAbstract.purchasesUpdatedListener = null
        } just Runs
    }

    private fun verifyClose() {
        verify {
            mockOfflineEntitlementsManager.close()
            mockBackend.close()
            mockRemoteConfigManager.close()
            mockBillingAbstract.close()
        }
        assertThat(purchases.updatedCustomerInfoListener).isNull()
        verify(exactly = 1) {
            mockLifecycle.removeObserver(any())
        }
        verifyOrder {
            mockBillingAbstract.purchasesUpdatedListener = capturedPurchasesUpdatedListener.captured
            mockBillingAbstract.purchasesUpdatedListener = null
        }
    }

    private fun mockQueryingProductDetails(
        productId: String,
        type: ProductType,
    ): StoreProduct {
        return if (type == ProductType.SUBS) {
            val productDetails = createMockProductDetailsFreeTrial(productId, 2.00)

            val storeProduct = productDetails.toStoreProduct(
                productDetails.subscriptionOfferDetails!!
            )!!

            mockQueryingProductDetails(storeProduct)
        } else {
            val productDetails = createMockOneTimeProductDetails(productId, 2.00)
            val storeProduct = productDetails.toInAppStoreProduct()!!

            mockQueryingProductDetails(storeProduct)
        }
    }

    private fun mockQueryingProductDetails(storeProduct: StoreProduct): StoreProduct {
        val productId = storeProduct.purchasingData.productId

        every {
            mockBillingAbstract.queryProductDetailsAsync(
                productType = storeProduct.type,
                productIds = setOf(productId),
                logUnfetchedProducts = any(),
                onReceive = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(storeProduct))
        }

        return storeProduct
    }

    private fun mockQueryingSubscriptionWithTwoBasePlans(): Pair<SubscriptionOption, SubscriptionOption> {
        val offerA = mockSubscriptionOfferDetails(token = "offer-token-a", basePlanId = "plan-a")
        val offerB = mockSubscriptionOfferDetails(token = "offer-token-b", basePlanId = "plan-b")
        val productDetails = mockProductDetails(productId = "sub", subscriptionOfferDetails = listOf(offerA, offerB))
        val planA = productDetails.toStoreProduct(listOf(offerA))!!
        val planB = productDetails.toStoreProduct(listOf(offerB))!!
        every {
            mockBillingAbstract.queryProductDetailsAsync(
                productType = ProductType.SUBS,
                productIds = setOf("sub"),
                onReceive = captureLambda(),
                onError = any(),
            )
        } answers {
            lambda<(List<StoreProduct>) -> Unit>().captured.invoke(listOf(planA, planB))
        }
        return planA.subscriptionOptions!!.first() to planB.subscriptionOptions!!.first()
    }

    private class PlanBOutcome {
        var completed = false
        var error: PurchasesError? = null
        var userCancelled: Boolean? = null
    }

    private fun launchPlanBAndDeliverPurchase(
        customerInfo: CustomerInfo,
        orderId: String = "GPA.plan-a",
        acknowledged: Boolean = false,
        launchAndCancelPlanAFirst: Boolean = true,
    ): PlanBOutcome {
        val (planA, planB) = mockQueryingSubscriptionWithTwoBasePlans()
        if (launchAndCancelPlanAFirst) {
            purchases.purchaseWith(getPurchaseParams(planA), onError = { _, _ -> }) { _, _ ->
                fail("plan A was cancelled")
            }
            capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(
                PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
            )
        }
        val outcome = PlanBOutcome()
        purchases.purchaseWith(
            getPurchaseParams(planB),
            onError = { error, userCancelled ->
                outcome.error = error
                outcome.userCancelled = userCancelled
            },
        ) { _, _ -> outcome.completed = true }
        deliverSubscriptionPurchase(
            orderId = orderId,
            stampedOptionId = planB.id,
            customerInfo = customerInfo,
            acknowledged = acknowledged,
        )
        return outcome
    }

    private fun launchDeferredProductChangeAndDeliverOldPurchase(acknowledged: Boolean): Boolean {
        val (_, planB) = mockQueryingSubscriptionWithTwoBasePlans()
        val oldProductId = mockPurchaseFound().productIds.first()
        mockQueryingProductDetails(oldProductId, ProductType.SUBS)
        // The old plan is launched first, so the session check alone can't let the change complete.
        val oldPlanOffer = mockSubscriptionOfferDetails(token = "offer-token-old", basePlanId = "old-plan")
        val oldPlan = mockProductDetails(productId = oldProductId, subscriptionOfferDetails = listOf(oldPlanOffer))
            .toStoreProduct(listOf(oldPlanOffer))!!
            .subscriptionOptions!!
            .first()
        purchases.purchaseWith(getPurchaseParams(oldPlan), onError = { _, _ -> }) { _, _ -> }
        capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(
            PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
        )
        var completed = false
        purchases.purchaseWith(
            getPurchaseParams(planB, oldProductId, storeReplacementMode = StoreReplacementMode.DEFERRED),
            onError = { error, _ -> fail("deferred product change should complete: $error") },
        ) { _, _ -> completed = true }

        // DEFERRED delivers the old purchase, stamped with the new option.
        deliverSubscriptionPurchase(
            orderId = "GPA.old",
            stampedOptionId = planB.id,
            customerInfo = customerInfoWithSubscription(
                storeTransactionId = "GPA.old",
                basePlanId = "old-plan",
                productId = oldProductId,
            ),
            productId = oldProductId,
            replacementMode = StoreReplacementMode.DEFERRED,
            acknowledged = acknowledged,
        )
        return completed
    }

    private fun assertReceiptResponseResolvesOriginalPurchase(receiptSucceeds: Boolean) {
        val (planA, _) = mockQueryingSubscriptionWithTwoBasePlans()
        var completed = 0
        var failed = 0
        purchases.purchaseWith(
            getPurchaseParams(planA),
            onError = { error, userCancelled ->
                assertThat(error.code).isEqualTo(PurchasesErrorCode.NetworkError)
                assertThat(userCancelled).isFalse
                failed++
            },
        ) { _, _ -> completed++ }
        val pendingReceipt = deliverSubscriptionPurchase(
            orderId = "GPA.plan-a",
            stampedOptionId = planA.id,
            customerInfo = customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
            completeReceiptImmediately = false,
        )

        repeat(2) {
            if (receiptSucceeds) pendingReceipt.complete() else {
                pendingReceipt.fail(PurchasesError(PurchasesErrorCode.NetworkError))
            }
        }

        assertThat(completed).isEqualTo(if (receiptSucceeds) 1 else 0)
        assertThat(failed).isEqualTo(if (receiptSucceeds) 0 else 1)
    }

    private fun assertReceiptResponseDoesNotResolveNewPurchase(
        cancelBeforeReceiptPost: Boolean,
        receiptSucceeds: Boolean,
        reuseCallback: Boolean = false,
    ) {
        val (planA, planB) = mockQueryingSubscriptionWithTwoBasePlans()
        var completed = 0
        var cancelled = 0
        var failed = 0
        fun callback() = object : PurchaseCallback {
            override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                completed++
            }

            override fun onError(error: PurchasesError, userCancelled: Boolean) {
                if (userCancelled) cancelled++ else failed++
            }
        }
        val planACallback = callback()
        purchases.purchase(getPurchaseParams(planA), planACallback)
        fun cancelPlanA() {
            capturedPurchasesUpdatedListener.captured.onPurchasesFailedToUpdate(
                PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
            )
        }
        if (cancelBeforeReceiptPost) cancelPlanA()
        val pendingReceipt = deliverSubscriptionPurchase(
            orderId = "GPA.plan-a",
            stampedOptionId = planA.id,
            customerInfo = customerInfoWithSubscription(storeTransactionId = "GPA.plan-a", basePlanId = "plan-a"),
            completeReceiptImmediately = false,
        )
        if (!cancelBeforeReceiptPost) cancelPlanA()
        purchases.purchase(getPurchaseParams(planB), if (reuseCallback) planACallback else callback())

        if (receiptSucceeds) {
            pendingReceipt.complete()
        } else {
            pendingReceipt.fail(PurchasesError(PurchasesErrorCode.NetworkError))
        }

        assertThat(completed).isZero()
        assertThat(failed).isZero()
        assertThat(cancelled).isEqualTo(1)

        // B's callback must remain registered and complete only when B's own receipt succeeds.
        deliverSubscriptionPurchase(
            orderId = "GPA.plan-b",
            stampedOptionId = planB.id,
            customerInfo = customerInfoWithSubscription(storeTransactionId = "GPA.plan-b", basePlanId = "plan-b"),
        )
        assertThat(completed).isEqualTo(1)
        assertThat(failed).isZero()
        assertThat(cancelled).isEqualTo(1)
    }

    private class PendingReceiptPost(val complete: () -> Unit, val fail: (PurchasesError) -> Unit)

    private fun deliverSubscriptionPurchase(
        orderId: String,
        stampedOptionId: String,
        customerInfo: CustomerInfo,
        productId: String = "sub",
        replacementMode: StoreReplacementMode? = null,
        acknowledged: Boolean = false,
        completeReceiptImmediately: Boolean = true,
    ): PendingReceiptPost {
        val transaction = stubGooglePurchase(
            productIds = listOf(productId),
            purchaseToken = "token-$orderId",
            orderId = orderId,
            acknowledged = acknowledged,
        ).toStoreTransaction(
            ProductType.SUBS,
            subscriptionOptionId = stampedOptionId,
            replacementMode = replacementMode,
        )
        val onSuccess = slot<SuccessfulPurchaseCallback>()
        val onError = slot<ErrorPurchaseCallback>()
        every {
            mockPostReceiptHelper.postTransactionAndConsumeIfNeeded(
                purchase = transaction,
                storeProduct = any(),
                subscriptionOptionForProductIDs = any(),
                isRestore = any(),
                appUserID = any(),
                initiationSource = any(),
                sdkOriginated = any(),
                onSuccess = capture(onSuccess),
                onError = capture(onError),
            )
        } answers {
            if (completeReceiptImmediately) onSuccess.captured.invoke(transaction, customerInfo)
        }
        capturedPurchasesUpdatedListener.captured.onPurchasesUpdated(listOf(transaction))
        return PendingReceiptPost(
            complete = { onSuccess.captured.invoke(transaction, customerInfo) },
            fail = { onError.captured.invoke(transaction, it) },
        )
    }

    private fun customerInfoWithSubscription(
        storeTransactionId: String?,
        basePlanId: String?,
        productId: String = "sub",
    ): CustomerInfo {
        val subscription = JSONObject()
            .put("purchase_date", "2026-10-14T00:00:00Z")
            .put("expires_date", "2099-10-14T00:00:00Z")
            .put("store", "play_store")
            .put("is_sandbox", false)
            .put("period_type", "normal")
        storeTransactionId?.let { subscription.put("store_transaction_id", it) }
        basePlanId?.let { subscription.put("product_plan_identifier", it) }
        val response = JSONObject(Responses.validEmptyPurchaserResponse)
        response.getJSONObject("subscriber").getJSONObject("subscriptions").put(productId, subscription)
        return createCustomerInfo(response)
    }

    private fun mockPurchaseFound(error: PurchasesError? = null): StoreTransaction {
        val oldProductId = "oldProductId"
        val oldPurchase = getMockedStoreTransaction(
            productId = oldProductId,
            purchaseToken = "another_purchase_token",
            productType = ProductType.SUBS
        )

        every {
            mockBillingAbstract.findPurchaseInPurchaseHistory(
                appUserID = appUserId,
                productType = ProductType.SUBS,
                productId = oldProductId,
                onCompletion = if (error == null) captureLambda() else any(),
                onError = if (error != null) captureLambda() else any()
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

    private fun mockGetStorefront() {
        every {
            mockBillingAbstract.getStorefront(
                onSuccess = captureLambda(),
                onError = any()
            )
        } answers {
            lambda<(String) -> Unit>().captured.invoke("US")
        }
    }

    // endregion

}
