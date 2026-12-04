package com.revenuecat.purchases

import android.annotation.SuppressLint
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.utils.DefaultIsDebugBuildProvider
import java.net.URL

/** Debug-only configuration entry point used by the E2E test app. */
@InternalRevenueCatAPI
@JvmSynthetic
public fun Purchases.Companion.configureForE2ETests(
    configuration: PurchasesConfiguration,
    workflowPreviewFixture: String? = null,
    currentForceServerErrorStrategy: () -> E2EForceServerErrorStrategy,
): Purchases {
    val forceServerErrorStrategy = object : ForceServerErrorStrategy {
        override fun shouldForceServerError(baseURL: URL, endpoint: Endpoint): Boolean = false

        override fun fakeResponseWithoutPerformingRequest(baseURL: URL, endpoint: Endpoint): HTTPResult? {
            if (endpoint !is Endpoint.GetWorkflowPreview || workflowPreviewFixture == null) return null
            return HTTPResult(
                responseCode = 200,
                payload = workflowPreviewFixture,
                origin = HTTPResult.Origin.BACKEND,
                requestDate = null,
                verificationResult = SignatureVerificationResult.NotRequested,
                isLoadShedderResponse = false,
                isFallbackURL = false,
            )
        }

        override fun modifyRequestURL(url: URL, endpoint: Endpoint): URL {
            return when (currentForceServerErrorStrategy()) {
                E2EForceServerErrorStrategy.Never -> url
                E2EForceServerErrorStrategy.RemoteConfigNetworkError -> {
                    if (endpoint.isRemoteConfig()) remoteConfigOfflineURL else url
                }
            }
        }
    }

    return PurchasesFactory(
        isDebugBuild = DefaultIsDebugBuildProvider(configuration.context),
    ).createPurchases(
        configuration = configuration,
        platformInfo = platformInfo,
        proxyURL = proxyURL,
        forceServerErrorStrategy = forceServerErrorStrategy,
    ).also {
        @SuppressLint("RestrictedApi")
        sharedInstance = it
        serviceDispatcher.initialize(it)
    }
}

private fun Endpoint.isRemoteConfig(): Boolean =
    this is Endpoint.GetRemoteConfig || this is Endpoint.GetRemoteConfigFallback

private val remoteConfigOfflineURL = URL("https://config-offline.invalid/")
