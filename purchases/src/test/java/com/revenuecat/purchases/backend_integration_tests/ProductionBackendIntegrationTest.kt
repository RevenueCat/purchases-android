@file:OptIn(com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI::class)

package com.revenuecat.purchases.backend_integration_tests

import com.revenuecat.purchases.CustomerInfoOriginalSource
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.ads.events.AdEventType
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.HTTPResponseOriginalSource
import com.revenuecat.purchases.common.events.BackendEvent
import com.revenuecat.purchases.common.events.BackendStoredEvent
import com.revenuecat.purchases.common.events.EventsRequest
import com.revenuecat.purchases.common.events.toBackendEvent
import com.revenuecat.purchases.common.networking.ETagCacheMetadata
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.verification.SignatureVerificationMode
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.customercenter.CustomerCenterConfigData
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import io.mockk.every
import io.mockk.verify
import kotlinx.serialization.json.Json
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.Test
import java.net.URL

internal class ProductionBackendIntegrationTest: BaseBackendIntegrationTest() {
    override fun apiKey() = Constants.apiKey

    @Test
    fun `can perform product entitlement mapping backend request`() {
        var error: PurchasesError? = null
        ensureBlockFinishes { latch ->
            backend.getProductEntitlementMapping(
                onSuccessHandler = { productEntitlementMapping ->
                    assertThat(productEntitlementMapping.mappings.size).isEqualTo(2)
                    assertThat(productEntitlementMapping.mappings["cheapest_subs"]).isEqualTo(
                        ProductEntitlementMapping.Mapping(
                            productIdentifier = "cheapest_subs",
                            basePlanId = "annual",
                            entitlements = listOf("pro_cat")
                        )
                    )
                    assertThat(productEntitlementMapping.originalSource).isEqualTo(HTTPResponseOriginalSource.MAIN)
                    assertThat(productEntitlementMapping.loadedFromCache).isFalse
                    latch.countDown()
                },
                onErrorHandler = {
                    error = it
                    latch.countDown()
                }
            )
        }
        assertThat(error).isNull()
        val urlString = URL(appConfig.baseURL, Endpoint.GetProductEntitlementMapping.getPath()).toString()
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(urlString, any())
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningNotPerformed()
    }

    @Test
    fun `can perform verified product entitlement mapping backend request`() {
        setupTest(SignatureVerificationMode.Enforced())
        ensureBlockFinishes { latch ->
            backend.getProductEntitlementMapping(
                onSuccessHandler = { productEntitlementMapping ->
                    assertThat(productEntitlementMapping.mappings.size).isEqualTo(2)
                    assertThat(productEntitlementMapping.mappings["cheapest_subs"]).isEqualTo(
                        ProductEntitlementMapping.Mapping(
                            productIdentifier = "cheapest_subs",
                            basePlanId = "annual",
                            entitlements = listOf("pro_cat")
                        )
                    )
                    assertThat(productEntitlementMapping.originalSource).isEqualTo(HTTPResponseOriginalSource.MAIN)
                    assertThat(productEntitlementMapping.loadedFromCache).isFalse
                    latch.countDown()
                },
                onErrorHandler = {
                    fail("Expected success but got error: $it")
                }
            )
        }
        assertSigningPerformed()
    }

    @Test
    fun `can perform offerings backend request`() {
        ensureBlockFinishes { latch ->
            backend.getOfferings(
                appUserID = "test-user-id",
                appInBackground = false,
                onSuccess = { offeringsResponse, originalDataSource, _ ->
                    assertThat(offeringsResponse.length()).isPositive
                    assertThat(originalDataSource).isEqualTo(HTTPResponseOriginalSource.MAIN)
                    latch.countDown()
                },
                onError = { _, _ ->
                    fail("Expected success")
                }
            )
        }
        val urlString = URL(appConfig.baseURL, Endpoint.GetOfferings("test-user-id").getPath()).toString()
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(urlString, any())
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningNotPerformed()
    }

    @Test
    fun `can perform verified offerings backend request`() {
        setupTest(SignatureVerificationMode.Enforced())
        ensureBlockFinishes { latch ->
            backend.getOfferings(
                appUserID = "test-user-id",
                appInBackground = false,
                onSuccess = { offeringsResponse, originalDataSource, _ ->
                    assertThat(offeringsResponse.length()).isPositive
                    assertThat(originalDataSource).isEqualTo(HTTPResponseOriginalSource.MAIN)
                    latch.countDown()
                },
                onError = { error, _ ->
                    fail("Expected success. Got error: $error")
                }
            )
        }
        assertSigningPerformed()
    }

    @Test
    fun `can perform login backend request`() {
        ensureBlockFinishes { latch ->
            backend.logIn(
                appUserID = "test-user-id",
                newAppUserID = "new-test-user-id",
                onSuccessHandler = { customerInfo, _ ->
                    assertThat(customerInfo.originalAppUserId).isEqualTo("new-test-user-id")
                    assertThat(customerInfo.originalSource).isEqualTo(CustomerInfoOriginalSource.MAIN)
                    assertThat(customerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
                onErrorHandler = {
                    fail("Expected success")
                }
            )
        }
        val urlString = URL(appConfig.baseURL, Endpoint.LogIn.getPath()).toString()
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(urlString, any())
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningNotPerformed()
    }

    @Test
    fun `can perform verified login backend request`() {
        setupTest(SignatureVerificationMode.Enforced())
        ensureBlockFinishes { latch ->
            backend.logIn(
                appUserID = "test-user-id",
                newAppUserID = "new-test-user-id",
                onSuccessHandler = { customerInfo, _ ->
                    assertThat(customerInfo.originalAppUserId).isEqualTo("new-test-user-id")
                    assertThat(customerInfo.entitlements.verification).isEqualTo(VerificationResult.VERIFIED)
                    assertThat(customerInfo.originalSource).isEqualTo(CustomerInfoOriginalSource.MAIN)
                    assertThat(customerInfo.loadedFromCache).isFalse
                    latch.countDown()
                },
                onErrorHandler = {
                    fail("Expected success")
                }
            )
        }
        val urlString = URL(appConfig.baseURL, Endpoint.LogIn.getPath()).toString()
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(urlString, any())
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningPerformed()
    }

    @Test
    fun `can postPaywallEvents backend request`() {
        val request = EventsRequest(listOf(
            BackendStoredEvent.Paywalls(
                BackendEvent.Paywalls(
                    id = "id",
                    version = 1,
                    type = PaywallEventType.CANCEL.value,
                    appUserID = "appUserID",
                    sessionID = "sessionID",
                    offeringID = "offeringID",
                    paywallID = "paywallID",
                    paywallRevision = 5,
                    timestamp = 123456789,
                    displayMode = "footer",
                    darkMode = true,
                    localeIdentifier = "en_US",
                )
            )
        ).map { it.toBackendEvent() })

        ensureBlockFinishes { latch ->
            backend.postEvents(
                request,
                baseURL = AppConfig.paywallEventsURL,
                delay = Delay.NONE,
                onSuccessHandler = {
                    latch.countDown()
                },
                onErrorHandler = { error, _ ->
                    fail("Expected success. Got $error")
                }
            )
        }
        val urlString = URL(AppConfig.paywallEventsURL, Endpoint.PostEvents.getPath()).toString()
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(urlString, any())
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningNotPerformed()
    }

    @Test
    fun `can post ad events backend request`() {
        val request = EventsRequest(listOf(
            BackendStoredEvent.Ad(
                BackendEvent.Ad(
                    id = "id",
                    version = 1,
                    type = AdEventType.DISPLAYED.value,
                    timestamp = 123456789,
                    networkName = "networkName",
                    mediatorName = "mediatorName",
                    adFormat = "banner",
                    placement = "placement",
                    adUnitId = "adUnitId",
                    impressionId = "impressionId",
                    appUserID = "appUserID",
                    appSessionID = "appSessionID",
                )
            )
        ).map { it.toBackendEvent() })

        var receivedError: PurchasesError? = null
        ensureBlockFinishes { latch ->
            backend.postEvents(
                request,
                baseURL = AppConfig.adEventsURL,
                delay = Delay.NONE,
                onSuccessHandler = {
                    latch.countDown()
                },
                onErrorHandler = { error, _ ->
                    receivedError = error
                    latch.countDown()
                }
            )
        }
        if (receivedError != null) {
            error("Expected success but got error: $receivedError")
        }
        val urlString = URL(AppConfig.adEventsURL, Endpoint.PostEvents.getPath()).toString()
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(urlString, any())
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningNotPerformed()
    }

    @Test
    fun `can deserialize ad event without adFormat field`() {
        // JSON without ad_format field to simulate old stored events
        val jsonWithoutAdFormat = """
            {
                "id": "id",
                "version": 1,
                "type": "displayed",
                "timestamp_ms": 123456789,
                "network_name": "networkName",
                "mediator_name": "mediatorName",
                "placement": "placement",
                "ad_unit_id": "adUnitId",
                "impression_id": "impressionId",
                "app_user_id": "appUserID",
                "app_session_id": "appSessionID"
            }
        """.trimIndent()

        val deserialized = Json.decodeFromString<BackendEvent.Ad>(jsonWithoutAdFormat)

        assertThat(deserialized.id).isEqualTo("id")
        assertThat(deserialized.adFormat).isNull()
        assertThat(deserialized.networkName).isEqualTo("networkName")
    }

    @Test
    fun `can deserialize ad event with adFormat field`() {
        // JSON with ad_format field
        val jsonWithAdFormat = """
            {
                "id": "id",
                "version": 1,
                "type": "displayed",
                "timestamp_ms": 123456789,
                "network_name": "networkName",
                "mediator_name": "mediatorName",
                "ad_format": "banner",
                "placement": "placement",
                "ad_unit_id": "adUnitId",
                "impression_id": "impressionId",
                "app_user_id": "appUserID",
                "app_session_id": "appSessionID"
            }
        """.trimIndent()

        val deserialized = Json.decodeFromString<BackendEvent.Ad>(jsonWithAdFormat)

        assertThat(deserialized.id).isEqualTo("id")
        assertThat(deserialized.adFormat).isEqualTo("banner")
        assertThat(deserialized.networkName).isEqualTo("networkName")
    }

    @Test
    fun `a verified 304 is served from the cache when the cached entry has its eTag`() {
        setupTest(SignatureVerificationMode.Enforced())
        backSharedPreferencesWithMap()
        val endpoint = Endpoint.GetCustomerInfo("test-user-id")

        val firstResult = performGetRequest(endpoint)
        val secondResult = performGetRequest(endpoint)

        assertThat(recordedResponseCodes.drop(1)).containsExactly(304)
        assertThat(secondResult.origin).isEqualTo(HTTPResult.Origin.CACHE)
        assertThat(secondResult.payloadText).isEqualTo(firstResult.payloadText)
        assertThat(secondResult.verificationResult).isEqualTo(SignatureVerificationResult.Verified)
    }

    @Test
    fun `a verified 304 is not served from the cache when the cached entry has a different eTag`() {
        setupTest(SignatureVerificationMode.Enforced())
        val prefsBacking = backSharedPreferencesWithMap()
        val endpoint = Endpoint.GetCustomerInfo("test-user-id")
        val urlString = URL(appConfig.baseURL, endpoint.getPath()).toString()

        performGetRequest(endpoint)

        // The request goes out with the stored eTag, so the entry can only differ from the 304 if it changes
        // once the response is in. Verification runs between receiving the response and reading the cache,
        // and only a 304 is verified with an empty body.
        every {
            signingManager.verifyResponse(any(), any(), any(), any(), any(), any(), any(), any())
        } answers {
            if (arg<ByteArray?>(3)?.isEmpty() == true) {
                val metadata = ETagCacheMetadata.deserialize(prefsBacking.getValue(urlString)!!)!!
                prefsBacking[urlString] = metadata.copy(eTagData = metadata.eTagData.copy(eTag = "other-etag")).serialize()
            }
            callOriginal()
        }

        val result = performGetRequest(endpoint)

        assertThat(recordedResponseCodes.drop(1)).containsExactly(304, 200)
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.BACKEND)
        assertThat(result.verificationResult).isEqualTo(SignatureVerificationResult.Verified)
    }

    private fun performGetRequest(endpoint: Endpoint): HTTPResult {
        return httpClient.performRequest(
            appConfig.baseURL,
            endpoint,
            body = null,
            postFieldsToSign = null,
            requestHeaders = backendHelper.authenticationHeaders,
        )
    }

    @Test
    fun `can get customer center config data`() {
        var customerCenterConfigData: CustomerCenterConfigData? = null
        ensureBlockFinishes { latch ->
            backend.getCustomerCenterConfig(
                appUserID = "test-user-id",
                onSuccessHandler = { receivedData ->
                    customerCenterConfigData = receivedData
                    latch.countDown()
                },
                onErrorHandler = { error ->
                    fail("Expected success. Got $error")
                }
            )
        }
        if (customerCenterConfigData == null) {
            error("Expected customer center config data")
        }
        customerCenterConfigData?.let {
            val managementScreen = it.screens[CustomerCenterConfigData.Screen.ScreenType.MANAGEMENT] ?: fail("Expected management screen")
            assertThat(managementScreen.type).isEqualTo(CustomerCenterConfigData.Screen.ScreenType.MANAGEMENT)
            assertThat(managementScreen.paths.size).isEqualTo(4)
            val expectedLocalizationKeys = CustomerCenterConfigData.Localization.CommonLocalizedString.values().map { values ->
                values.name.lowercase()
            }.toTypedArray()
            assertThat(it.localization.localizedStrings.keys).contains(*expectedLocalizationKeys)
            assertThat(it.support.email).isNull()
        }

    }
}
