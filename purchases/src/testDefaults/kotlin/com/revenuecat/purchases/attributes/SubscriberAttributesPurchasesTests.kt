@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.attributes

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.APIKeyValidator
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerAttribute
import com.revenuecat.purchases.CustomerInfoHelper
import com.revenuecat.purchases.CustomerInfoUpdateHandler
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.PostPendingTransactionsHelper
import com.revenuecat.purchases.PostReceiptHelper
import com.revenuecat.purchases.PostTransactionWithProductDetailsHelper
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy.REVENUECAT
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesOrchestrator
import com.revenuecat.purchases.PurchasesState
import com.revenuecat.purchases.PurchasesStateCache
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.DefaultLocaleProvider
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.caching.LocalTransactionMetadataStore
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.common.offerings.OfferingsManager
import com.revenuecat.purchases.common.offlineentitlements.OfflineEntitlementsManager
import com.revenuecat.purchases.common.subscriberattributes.SubscriberAttributeKey
import com.revenuecat.purchases.identity.IdentityManager
import com.revenuecat.purchases.paywalls.PaywallPresentedCache
import com.revenuecat.purchases.paywalls.FontLoader
import com.revenuecat.purchases.strings.AttributionStrings
import com.revenuecat.purchases.subscriberattributes.SubscriberAttribute
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesManager
import com.revenuecat.purchases.interfaces.SyncAttributesAndOfferingsCallback
import com.revenuecat.purchases.utils.PurchaseParamsValidator
import com.revenuecat.purchases.utils.SyncDispatcher
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencyManager
import io.mockk.Runs
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date

@RunWith(AndroidJUnit4::class)
class SubscriberAttributesPurchasesTests {

    private lateinit var underTest: Purchases
    private val appUserId = "juan"
    private val subscriberAttributesManagerMock = mockk<SubscriberAttributesManager>()
    private val backendMock = mockk<Backend>(relaxed = true)
    private val billingWrapperMock = mockk<BillingAbstract>(relaxed = true)
    private val customerInfoHelperMock = mockk<CustomerInfoHelper>()
    private val customerInfoUpdateHandlerMock = mockk<CustomerInfoUpdateHandler>()
    private val offlineEntitlementsManagerMock = mockk<OfflineEntitlementsManager>()
    private val postReceiptHelperMock = mockk<PostReceiptHelper>()
    private val localTransactionMetadataStore = mockk<LocalTransactionMetadataStore>()
    private val offeringsManagerMock = mockk<OfferingsManager>()
    private val fontLoaderMock = mockk<FontLoader>()
    private val virtualCurrencyManagerMock = mockk<VirtualCurrencyManager>()
    private val purchaseParamsValidator = mockk<PurchaseParamsValidator>()
    private val eventsManagerMock = mockk<EventsManager>()
    private val adEventsManagerMock = mockk<EventsManager>()
    private lateinit var applicationMock: Application
    private lateinit var identityManagerMock: IdentityManager

    @Before
    fun setup() {
        every { customerInfoUpdateHandlerMock.checkPromotionalEntitlementExpirations() } just Runs
        every {
            offlineEntitlementsManagerMock.updateProductEntitlementMappingCacheIfStale()
        } just runs

        val cache: DeviceCache = mockk(relaxed = true)

        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        val identityManager = mockk<IdentityManager>(relaxed = true).also { identityManagerMock = it }.apply {
            every { currentAppUserID } returns appUserId
            every { checkIAMLoginNeeded(any()) } answers { firstArg<(Boolean) -> Unit>()(false) }
        }
        val postTransactionHelper = PostTransactionWithProductDetailsHelper(billingWrapperMock, postReceiptHelperMock)
        val postPendingTransactionsHelper = PostPendingTransactionsHelper(
            appConfig,
            cache,
            billingWrapperMock,
            SyncDispatcher(),
            identityManager,
            postTransactionHelper,
            postReceiptHelperMock,
        )

        val context = mockk<Application>(relaxed = true).also { applicationMock = it }

        val purchasesOrchestrator = PurchasesOrchestrator(
            application = context,
            backingFieldAppUserID = appUserId,
            backend = backendMock,
            billing = billingWrapperMock,
            deviceCache = cache,
            identityManager = identityManager,
            subscriberAttributesManager = subscriberAttributesManagerMock,
            appConfig = appConfig,
            customerInfoHelper = customerInfoHelperMock,
            customerInfoUpdateHandler = customerInfoUpdateHandlerMock,
            diagnosticsSynchronizer = null,
            diagnosticsTrackerIfEnabled = null,
            offlineEntitlementsManager = offlineEntitlementsManagerMock,
            postReceiptHelper = postReceiptHelperMock,
            postTransactionWithProductDetailsHelper = postTransactionHelper,
            postPendingTransactionsHelper = postPendingTransactionsHelper,
            syncPurchasesHelper = mockk(),
            offeringsManager = offeringsManagerMock,
            eventsManager = eventsManagerMock,
            adEventsManager = adEventsManagerMock,
            paywallPresentedCache = PaywallPresentedCache(),
            purchasesStateCache = PurchasesStateCache(PurchasesState()),
            dispatcher = SyncDispatcher(),
            initialConfiguration = PurchasesConfiguration.Builder(context, "mock-api-key").build(),
            fontLoader = fontLoaderMock,
            localeProvider = DefaultLocaleProvider(),
            virtualCurrencyManager = virtualCurrencyManagerMock,
            purchaseParamsValidator = purchaseParamsValidator,
            workflowManager = mockk(relaxed = true),
            remoteConfigManager = mockk(relaxed = true),
            configuredAdRewardsProvider = mockk(relaxed = true),
            uiConfigProvider = mockk(relaxed = true),
            workflowsConfigProvider = mockk(relaxed = true),
            checkpointsConfigProvider = mockk(relaxed = true),
            audiencesConfigProvider = mockk(relaxed = true),
            sdkSettingsConfigProvider = mockk(relaxed = true),
            subscriberDimensionsConfigProvider = mockk(relaxed = true),
            tokenManager = mockk(relaxed = true),
        )

        underTest = Purchases(purchasesOrchestrator)
    }

    @After
    fun tearDown() {
        clearMocks(
            customerInfoHelperMock,
            customerInfoUpdateHandlerMock,
            offeringsManagerMock,
            fontLoaderMock,
            localTransactionMetadataStore,
            postReceiptHelperMock,
        )
    }

    @Test
    fun `setAttributes warns only for reserved keys and forwards all attributes`() {
        val attributes = mapOf("\$appsflyerId" to "id", "\$custom" to null, "genre" to "rock")
        every { subscriberAttributesManagerMock.setAttributes(any(), appUserId) } just Runs
        val previousHandler = currentLogHandler
        val handler = mockk<LogHandler>(relaxed = true)
        currentLogHandler = handler
        try {
            underTest.setAttributes(attributes)

            verify(exactly = 1) { subscriberAttributesManagerMock.setAttributes(attributes, appUserId) }
            verify(exactly = 2) { handler.w(any(), any()) }
            for (key in listOf("\$appsflyerId", "\$custom")) {
                val warning = AttributionStrings.RESERVED_ATTRIBUTE.format(key)
                verify { handler.w(any(), match { it.contains(warning) }) }
            }
        } finally {
            currentLogHandler = previousHandler
        }
    }

    @Test
    fun `setting email attribute`() {
        every {
            subscriberAttributesManagerMock.setAttribute(any(), any(), appUserId)
        } just Runs

        val email = "email"
        underTest.setEmail(email)

        verify {
            subscriberAttributesManagerMock.setAttribute(
                SubscriberAttributeKey.Email,
                email,
                appUserId,
            )
        }
    }

    @Test
    fun `setting phone number attribute`() {
        val phoneNumber = "3154589485"

        every {
            subscriberAttributesManagerMock.setAttribute(SubscriberAttributeKey.PhoneNumber, phoneNumber, appUserId)
        } just Runs

        underTest.setPhoneNumber(phoneNumber)

        verify {
            subscriberAttributesManagerMock.setAttribute(
                SubscriberAttributeKey.PhoneNumber,
                phoneNumber,
                appUserId,
            )
        }
    }

    @Test
    fun `setting display name attribute`() {
        every {
            subscriberAttributesManagerMock.setAttribute(any(), any(), appUserId)
        } just Runs

        val displayName = "Cesar"
        underTest.setDisplayName(displayName)

        verify {
            subscriberAttributesManagerMock.setAttribute(
                SubscriberAttributeKey.DisplayName,
                displayName,
                appUserId,
            )
        }
    }

    @Test
    fun `setting push token attribute`() {
        every {
            subscriberAttributesManagerMock.setAttribute(any(), any(), appUserId)
        } just Runs

        val pushToken = "ajdjfh30203"
        underTest.setPushToken(pushToken)

        verify {
            subscriberAttributesManagerMock.setAttribute(
                SubscriberAttributeKey.FCMTokens,
                pushToken,
                appUserId,
            )
        }
    }

    @Test
    fun `on app foregrounded attributes are synced with delay`() {
        every {
            eventsManagerMock.flushEvents()
        } just Runs
        every {
            adEventsManagerMock.flushEvents()
        } just Runs
        every {
            subscriberAttributesManagerMock.synchronizeSubscriberAttributesForAllUsers(appUserId, Delay.DEFAULT, any())
        } just Runs
        every {
            customerInfoHelperMock.retrieveCustomerInfo(
                appUserId,
                CacheFetchPolicy.FETCH_CURRENT,
                appInBackground = false,
                allowSharingPlayStoreAccount = any(),
                callback = any(),
            )
        } just Runs
        every {
            offeringsManagerMock.onAppForeground(appUserId)
        } just Runs
        underTest.purchasesOrchestrator.onAppForegrounded()
        verify(exactly = 1) {
            subscriberAttributesManagerMock.synchronizeSubscriberAttributesForAllUsers(appUserId, Delay.DEFAULT, any())
        }
    }

    @Test
    fun `on app backgrounded attributes are synced without delay`() {
        every {
            eventsManagerMock.flushEvents(Delay.NONE)
        } just Runs
        every {
            adEventsManagerMock.flushEvents(Delay.NONE)
        } just Runs
        every {
            subscriberAttributesManagerMock.synchronizeSubscriberAttributesForAllUsers(appUserId, Delay.NONE, any())
        } just Runs
        every {
            eventsManagerMock.debugEventListener
        } returns null
        underTest.purchasesOrchestrator.onAppBackgrounded()
        verify(exactly = 1) {
            subscriberAttributesManagerMock.synchronizeSubscriberAttributesForAllUsers(appUserId, Delay.NONE, any())
        }
    }

    // region attributesForCurrentUser

    @Test
    fun `attributesForCurrentUser is empty when nothing is stored`() {
        every { subscriberAttributesManagerMock.getStoredAttributes(appUserId) } returns emptyMap()

        assertThat(underTest.attributesForCurrentUser).isEmpty()
    }

    @Test
    fun `attributesForCurrentUser exposes key, value and last updated date`() {
        val setTime = Date(1_600_000_000_000)
        stubStoredAttributes(appUserId, SubscriberAttribute("\$email", "user@example.com", setTime = setTime))

        val attributes = underTest.attributesForCurrentUser

        assertThat(attributes).hasSize(1)
        val attribute: CustomerAttribute = attributes.single()
        assertThat(attribute.key).isEqualTo("\$email")
        assertThat(attribute.value).isEqualTo("user@example.com")
        assertThat(attribute.lastUpdatedDate).isEqualTo(setTime)
    }

    @Test
    fun `attributesForCurrentUser includes synced and unsynced attributes`() {
        stubStoredAttributes(
            appUserId,
            SubscriberAttribute("band", "Rush", isSynced = true),
            SubscriberAttribute("song", "YYZ", isSynced = false),
        )

        assertThat(underTest.attributesForCurrentUser.associate { it.key to it.value })
            .isEqualTo(mapOf("band" to "Rush", "song" to "YYZ"))
    }

    @Test
    fun `attributesForCurrentUser is sorted by key`() {
        stubStoredAttributes(
            appUserId,
            SubscriberAttribute("zeppelin", "IV"),
            SubscriberAttribute("\$email", "user@example.com"),
            SubscriberAttribute("band", "Rush"),
        )

        assertThat(underTest.attributesForCurrentUser.map { it.key }).containsExactly("\$email", "band", "zeppelin")
    }

    @Test
    fun `attributesForCurrentUser excludes synced attributes with null values`() {
        stubStoredAttributes(
            appUserId,
            SubscriberAttribute("band", "Rush", isSynced = true),
            SubscriberAttribute("\$email", null, isSynced = true),
        )

        assertThat(underTest.attributesForCurrentUser.map { it.key }).containsExactly("band")
    }

    @Test
    fun `attributesForCurrentUser excludes unsynced attributes with empty or null values`() {
        stubStoredAttributes(
            appUserId,
            SubscriberAttribute("band", "Rush", isSynced = false),
            SubscriberAttribute("\$email", "", isSynced = false),
            SubscriberAttribute("\$displayName", null, isSynced = false),
        )

        assertThat(underTest.attributesForCurrentUser.map { it.key }).containsExactly("band")
    }

    @Test
    fun `attributesForCurrentUser keeps whitespace-only values`() {
        stubStoredAttributes(appUserId, SubscriberAttribute("band", " "))

        assertThat(underTest.attributesForCurrentUser.map { it.value }).containsExactly(" ")
    }

    @Test
    fun `attributesForCurrentUser is empty when every value is deleted`() {
        stubStoredAttributes(appUserId, SubscriberAttribute("\$email", null, isSynced = true))

        assertThat(underTest.attributesForCurrentUser).isEmpty()
    }

    @Test
    fun `attributesForCurrentUser reads the current app user's attributes`() {
        stubStoredAttributes("first_user", SubscriberAttribute("band", "Rush"))
        stubStoredAttributes("second_user", SubscriberAttribute("band", "Yes"))

        every { identityManagerMock.currentAppUserID } returns "first_user"
        assertThat(underTest.attributesForCurrentUser.map { it.value }).containsExactly("Rush")

        every { identityManagerMock.currentAppUserID } returns "second_user"
        assertThat(underTest.attributesForCurrentUser.map { it.value }).containsExactly("Yes")
    }

    @Test
    fun `attributesForCurrentUser doesn't modify stored attributes`() {
        stubStoredAttributes(appUserId, SubscriberAttribute("band", "Rush"))

        underTest.attributesForCurrentUser

        verify(exactly = 0) { subscriberAttributesManagerMock.setAttributes(any(), any()) }
        verify(exactly = 0) { subscriberAttributesManagerMock.setAttribute(any(), any(), any()) }
        verify(exactly = 0) { subscriberAttributesManagerMock.mergeAttributes(any(), any()) }
    }

    private fun stubStoredAttributes(appUserID: String, vararg attributes: SubscriberAttribute) {
        every {
            subscriberAttributesManagerMock.getStoredAttributes(appUserID)
        } returns attributes.associateBy { it.key.backendKey }
    }

    // endregion attributesForCurrentUser

    // region Attribution IDs

    @Test
    fun `collectDeviceIdentifiers`() {
        every {
            subscriberAttributesManagerMock.collectDeviceIdentifiers(appUserId, applicationMock)
        } just Runs

        underTest.collectDeviceIdentifiers()

        verify {
            subscriberAttributesManagerMock.collectDeviceIdentifiers(appUserId, applicationMock)
        }
    }

    @Test
    fun `setAdjustID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.Adjust) { id ->
            underTest.setAdjustID(id)
        }
    }

    @Test
    fun `setAppsflyerID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.AppsFlyer) { id ->
            underTest.setAppsflyerID(id)
        }
    }

    @Test
    fun `setFBAnonymousID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.Facebook) { id ->
            underTest.setFBAnonymousID(id)
        }
    }

    @Test
    fun `setMparticleID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.Mparticle) { id ->
            underTest.setMparticleID(id)
        }
    }

    @Test
    fun `setCleverTapID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.CleverTap) { parameter ->
            underTest.setCleverTapID(parameter)
        }
    }

    @Test
    fun `setKochavaDeviceID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.Kochava) { parameter ->
            underTest.setKochavaDeviceID(parameter)
        }
    }

    @Test
    fun `setAirbridgeDeviceID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.Airbridge) { parameter ->
            underTest.setAirbridgeDeviceID(parameter)
        }
    }

    @Test
    fun `setSolarEngineDistinctId`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.SolarEngineDistinctId) { parameter ->
            underTest.setSolarEngineDistinctId(parameter)
        }
    }

    @Test
    fun `setSolarEngineAccountId`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.SolarEngineAccountId) { parameter ->
            underTest.setSolarEngineAccountId(parameter)
        }
    }

    @Test
    fun `setSolarEngineVisitorId`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.SolarEngineVisitorId) { parameter ->
            underTest.setSolarEngineVisitorId(parameter)
        }
    }

    @Test
    fun `setSingularDeviceID`() {
        attributionIDTest(SubscriberAttributeKey.AttributionIds.Singular) { parameter ->
            underTest.setSingularDeviceID(parameter)
        }
    }

    // endregion

    // region Integration IDs

    @Test
    fun `setMixpanelDistinctID`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.MixpanelDistinctId) { parameter ->
            underTest.setMixpanelDistinctID(parameter)
        }
    }

    @Test
    fun `setOnesignalID`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.OneSignal) { id ->
            underTest.setOnesignalID(id)
        }
    }

    @Test
    fun `setOnesignalUserID`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.OneSignalUserId) { id ->
            underTest.setOnesignalUserID(id)
        }
    }

    @Test
    fun `setAirshipChannelID`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.Airship) { id ->
            underTest.setAirshipChannelID(id)
        }
    }

    @Test
    fun `setFirebaseAppInstanceID`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.FirebaseAppInstanceId) { parameter ->
            underTest.setFirebaseAppInstanceID(parameter)
        }
    }

    @Test
    fun `setTenjinAnalyticsInstallationID`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.TenjinAnalyticsInstallationId) { parameter ->
            underTest.setTenjinAnalyticsInstallationID(parameter)
        }
    }

    @Test
    fun `setPostHogUserId`() {
        integrationIDTest(SubscriberAttributeKey.IntegrationIds.PostHogUserId) { parameter ->
            underTest.setPostHogUserId(parameter)
        }
    }

    // endregion

    // region Campaign parameters

    @Test
    fun `setMediaSource`() {
        campaignParameterTest(SubscriberAttributeKey.CampaignParameters.MediaSource) { parameter ->
            underTest.setMediaSource(parameter)
        }
    }

    @Test
    fun `setCampaign`() {
        campaignParameterTest(SubscriberAttributeKey.CampaignParameters.Campaign) { parameter ->
            underTest.setCampaign(parameter)
        }
    }

    @Test
    fun `setAdGroup`() {
        campaignParameterTest(SubscriberAttributeKey.CampaignParameters.AdGroup) { parameter ->
            underTest.setAdGroup(parameter)
        }
    }

    @Test
    fun `setAd`() {
        campaignParameterTest(SubscriberAttributeKey.CampaignParameters.Ad) { parameter ->
            underTest.setAd(parameter)
        }
    }

    @Test
    fun `setKeyword`() {
        campaignParameterTest(SubscriberAttributeKey.CampaignParameters.Keyword) { parameter ->
            underTest.setKeyword(parameter)
        }
    }

    @Test
    fun `setCreative`() {
        campaignParameterTest(SubscriberAttributeKey.CampaignParameters.Creative) { parameter ->
            underTest.setCreative(parameter)
        }
    }

    // endregion

    // region Appstack Attribution Data

    @Test
    fun `setAppstackAttributionParams sets attributes and triggers sync`() {
        val data = mapOf("appstack_id" to "test_id")
        every {
            subscriberAttributesManagerMock.setAppstackAttributionParams(appUserId, data, any())
        } just Runs
        every {
            subscriberAttributesManagerMock.synchronizeSubscriberAttributesForAllUsers(appUserId, any(), any(), any())
        } just Runs

        underTest.setAppstackAttributionParams(data, mockk(relaxed = true))

        verify { subscriberAttributesManagerMock.setAppstackAttributionParams(appUserId, data, any()) }
        verify {
            subscriberAttributesManagerMock.synchronizeSubscriberAttributesForAllUsers(appUserId, any(), any(), any())
        }
    }

    // endregion

    private fun attributionIDTest(
        network: SubscriberAttributeKey.AttributionIds,
        functionToTest: (String) -> Unit,
    ) {
        val id = "12345"

        every {
            subscriberAttributesManagerMock.setAttributionID(
                network,
                id,
                appUserId,
                applicationMock,
            )
        } just Runs

        functionToTest(id)

        verify {
            subscriberAttributesManagerMock.setAttributionID(
                network,
                id,
                appUserId,
                applicationMock,
            )
        }
    }

    private fun integrationIDTest(
        parameter: SubscriberAttributeKey.IntegrationIds,
        functionToTest: (String) -> Unit,
    ) {
        val parameterValue = "parametervalue"

        every {
            subscriberAttributesManagerMock.setAttribute(any(), parameterValue, appUserId)
        } just Runs

        functionToTest(parameterValue)

        verify {
            subscriberAttributesManagerMock.setAttribute(
                parameter,
                parameterValue,
                appUserId,
            )
        }
    }

    private fun campaignParameterTest(
        parameter: SubscriberAttributeKey.CampaignParameters,
        functionToTest: (String) -> Unit,
    ) {
        val parameterValue = "parametervalue"

        every {
            subscriberAttributesManagerMock.setAttribute(any(), parameterValue, appUserId)
        } just Runs

        functionToTest(parameterValue)

        verify {
            subscriberAttributesManagerMock.setAttribute(
                parameter,
                parameterValue,
                appUserId,
            )
        }
    }
}
