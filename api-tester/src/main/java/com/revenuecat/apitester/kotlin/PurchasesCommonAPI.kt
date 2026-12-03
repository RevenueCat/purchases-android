package com.revenuecat.apitester.kotlin

import android.app.Activity
import android.content.Context
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.DeviceIdentifierCollectionMode
import com.revenuecat.purchases.EntitlementVerificationMode
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackagePurchaseReference
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.PurchaseResult
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.awaitCanMakePayments
import com.revenuecat.purchases.awaitGetProducts
import com.revenuecat.purchases.awaitGetProductsResult
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitOfferingsResult
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitPurchaseResult
import com.revenuecat.purchases.awaitStorefrontCountryCode
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.getProductsWith
import com.revenuecat.purchases.getStorefrontCountryCodeWith
import com.revenuecat.purchases.interfaces.GetPackagesForPurchaseCallback
import com.revenuecat.purchases.interfaces.GetStoreProductsCallback
import com.revenuecat.purchases.interfaces.GetStorefrontCallback
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.BillingFeature
import com.revenuecat.purchases.models.GoogleReplacementMode
import com.revenuecat.purchases.models.InAppMessageType
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import java.net.URL
import java.util.concurrent.ExecutorService

@Suppress("unused", "UNUSED_VARIABLE", "EmptyFunctionBlock")
private class PurchasesCommonAPI {
    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class, InternalRevenueCatAPI::class)
    @SuppressWarnings("LongParameterList")
    fun check(
        purchases: Purchases,
        activity: Activity,
    ) {
        val productIds = ArrayList<String>()
        val receiveCustomerInfoCallback = object : ReceiveCustomerInfoCallback {
            override fun onReceived(customerInfo: CustomerInfo) {}
            override fun onError(error: PurchasesError) {}
        }
        val receiveOfferingsCallback = object : ReceiveOfferingsCallback {
            override fun onReceived(offerings: Offerings) {}
            override fun onError(error: PurchasesError) {}
        }
        val productsResponseCallback = object : GetStoreProductsCallback {
            override fun onReceived(storeProducts: List<StoreProduct>) {}
            override fun onError(error: PurchasesError) {}
        }
        val getStorefrontCallback = object : GetStorefrontCallback {
            override fun onReceived(storefrontCountryCode: String) {}
            override fun onError(error: PurchasesError) {}
        }

        purchases.getOfferings(receiveOfferingsCallback)
        val reference = PackagePurchaseReference("offering", "package")
        val offeringIdentifier: String = reference.offeringIdentifier
        val packageIdentifier: String = reference.packageIdentifier
        purchases.getPackagesForPurchase(
            reference,
            listOf(reference),
            object : GetPackagesForPurchaseCallback {
                override fun onReceived(packageToPurchase: Package, addOnPackages: List<Package>) {}
                override fun onError(error: PurchasesError) {}
            },
        )

        purchases.getProducts(productIds, productsResponseCallback)
        purchases.getProducts(productIds, ProductType.SUBS, productsResponseCallback)

        purchases.restorePurchases(receiveCustomerInfoCallback)

        val appUserID: String = purchases.appUserID

        val countryCode: String? = purchases.storefrontCountryCode
        purchases.getStorefrontCountryCode(getStorefrontCallback)

        purchases.removeUpdatedCustomerInfoListener()
        purchases.close()

        val updatedCustomerInfoListener: UpdatedCustomerInfoListener? = purchases.updatedCustomerInfoListener
        purchases.updatedCustomerInfoListener = UpdatedCustomerInfoListener { _: CustomerInfo? -> }

        val inAppMessageTypeList = listOf<InAppMessageType>()
        purchases.showInAppMessagesIfNeeded(activity)
        purchases.showInAppMessagesIfNeeded(activity, inAppMessageTypeList)
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @SuppressWarnings("LongParameterList", "EmptyFunctionBlock")
    fun checkPurchasing(
        purchases: Purchases,
        activity: Activity,
        storeProduct: StoreProduct,
        packageToPurchase: Package,
        subscriptionOption: SubscriptionOption,
    ) {
        val purchaseCallback = object : PurchaseCallback {
            override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {}
            override fun onError(error: PurchasesError, userCancelled: Boolean) {}
        }

        val oldProductId = "old"
        val googleReplacementMode = GoogleReplacementMode.WITH_TIME_PRORATION
        val storeReplacementMode = StoreReplacementMode.WITH_TIME_PRORATION
        val isPersonalizedPrice = true

        val purchasePackageBuilder: PurchaseParams.Builder = PurchaseParams.Builder(activity, packageToPurchase)
        purchasePackageBuilder
            .oldProductId(oldProductId)
            .googleReplacementMode(googleReplacementMode)
            .replacementMode(storeReplacementMode)
            .isPersonalizedPrice(isPersonalizedPrice)
        val purchasePackageParams: PurchaseParams = purchasePackageBuilder.build()
        purchases.purchase(purchasePackageParams, purchaseCallback)

        val purchaseProductBuilder: PurchaseParams.Builder = PurchaseParams.Builder(activity, storeProduct)
        purchaseProductBuilder
            .oldProductId(oldProductId)
            .googleReplacementMode(googleReplacementMode)
            .replacementMode(storeReplacementMode)
            .isPersonalizedPrice(isPersonalizedPrice)
        val purchaseProductParams: PurchaseParams = purchaseProductBuilder.build()
        purchases.purchase(purchaseProductParams, purchaseCallback)

        val purchaseOptionBuilder: PurchaseParams.Builder = PurchaseParams.Builder(activity, subscriptionOption)
        purchaseOptionBuilder
            .oldProductId(oldProductId)
            .googleReplacementMode(googleReplacementMode)
            .replacementMode(storeReplacementMode)
            .isPersonalizedPrice(isPersonalizedPrice)
        val purchaseOptionsParams: PurchaseParams = purchaseOptionBuilder.build()
        purchases.purchase(purchaseOptionsParams, purchaseCallback)
    }

    @Suppress("LongMethod", "LongParameterList")
    fun checkListenerConversions(
        purchases: Purchases,
        purchaseParams: PurchaseParams,
    ) {
        purchases.getStorefrontCountryCodeWith(
            onError = { _: PurchasesError -> },
            onSuccess = { _: String -> },
        )
        purchases.getOfferingsWith(
            onError = { _: PurchasesError -> },
            onSuccess = { _: Offerings -> },
        )
        purchases.getProductsWith(
            listOf(""),
            onError = { _: PurchasesError -> },
            onGetStoreProducts = { _: List<StoreProduct> -> },
        )
        purchases.getProductsWith(
            listOf(""),
            ProductType.SUBS,
            onError = { _: PurchasesError -> },
            onGetStoreProducts = { _: List<StoreProduct> -> },
        )
        purchases.purchaseWith(
            purchaseParams,
            onError = { _: PurchasesError, _: Boolean -> },
            onSuccess = { _: StoreTransaction?, _: CustomerInfo -> },
        )
        purchases.purchaseWith(
            purchaseParams,
        ) { _: StoreTransaction?, _: CustomerInfo -> }
        purchases.restorePurchasesWith(
            onError = { _: PurchasesError -> },
            onSuccess = { _: CustomerInfo -> },
        )
    }

    suspend fun checkCoroutines(
        purchases: Purchases,
        activity: Activity,
        packageToPurchase: Package,
    ) {
        val storefrontCountryCode: String = purchases.awaitStorefrontCountryCode()
        val offerings: Offerings = purchases.awaitOfferings()
        val canMakePayments: Boolean = Purchases.awaitCanMakePayments(activity)
        val canMakePayments2: Boolean = Purchases.awaitCanMakePayments(activity, listOf(BillingFeature.SUBSCRIPTIONS))

        val purchasePackageBuilder: PurchaseParams.Builder = PurchaseParams.Builder(activity, packageToPurchase)
        val purchaseResult: PurchaseResult = purchases.awaitPurchase(purchasePackageBuilder.build())
        val getProductsResult: List<StoreProduct> = purchases.awaitGetProducts(listOf("product"))
    }

    suspend fun checkCoroutinesResult(
        purchases: Purchases,
        activity: Activity,
        packageToPurchase: Package,
    ) {
        val offerings: Offerings = purchases.awaitOfferingsResult().getOrThrow()

        val purchasePackageBuilder: PurchaseParams.Builder = PurchaseParams.Builder(activity, packageToPurchase)
        val purchaseResult: Result<PurchaseResult> = purchases.awaitPurchaseResult(purchasePackageBuilder.build())
        val getProductsResult: Result<List<StoreProduct>> = purchases.awaitGetProductsResult(listOf("product"))
    }

    @Suppress("ForbiddenComment")
    fun checkConfiguration(context: Context, executorService: ExecutorService) {
        val features: List<BillingFeature> = ArrayList()
        val configured: Boolean = Purchases.isConfigured

        Purchases.canMakePayments(context, features) { _: Boolean -> }
        Purchases.canMakePayments(context) { _: Boolean -> }

        Purchases.logLevel = LogLevel.INFO
        val logLevel: LogLevel = Purchases.logLevel

        Purchases.proxyURL = URL("")
        val url: URL? = Purchases.proxyURL

        val build: PurchasesConfiguration = PurchasesConfiguration.Builder(context, apiKey = "")
            .appUserID("")
            .observerMode(true)
            .observerMode(false)
            .purchasesAreCompletedBy(PurchasesAreCompletedBy.REVENUECAT)
            .purchasesAreCompletedBy(PurchasesAreCompletedBy.MY_APP)
            .showInAppMessagesAutomatically(true)
            .adTrackingEnabled(false)
            .service(executorService)
            .diagnosticsEnabled(true)
            .entitlementVerificationMode(EntitlementVerificationMode.INFORMATIONAL)
            .store(Store.PLAY_STORE)
            .pendingTransactionsForPrepaidPlansEnabled(true)
            .automaticDeviceIdentifierCollectionEnabled(true)
            .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.AUTOMATIC)
            .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
            .build()

        val showInAppMessagesAutomatically: Boolean = build.showInAppMessagesAutomatically
        val deviceIdentifierCollectionMode: DeviceIdentifierCollectionMode = build.deviceIdentifierCollectionMode
        val automaticDeviceIdentifierCollectionEnabled: Boolean = build.automaticDeviceIdentifierCollectionEnabled

        val instance: Purchases = Purchases.sharedInstance
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Suppress("ForbiddenComment")
    fun checkConfigurationDiagnostics(context: Context, executorService: ExecutorService) {
        val builder: PurchasesConfiguration.Builder = PurchasesConfiguration.Builder(context, apiKey = "")
            .informationalVerificationModeAndDiagnosticsEnabled(true)
    }

    fun checkLogHandler() {
        Purchases.logHandler = object : LogHandler {
            override fun v(tag: String, msg: String) {}
            override fun d(tag: String, msg: String) {}
            override fun i(tag: String, msg: String) {}
            override fun w(tag: String, msg: String) {}
            override fun e(tag: String, msg: String, throwable: Throwable?) {}
        }
        val handler = Purchases.logHandler
    }

    fun checkLogLevel(level: LogLevel) {
        when (level) {
            LogLevel.VERBOSE,
            LogLevel.DEBUG,
            LogLevel.INFO,
            LogLevel.WARN,
            LogLevel.ERROR,
            -> {}
        }.exhaustive
    }
}
