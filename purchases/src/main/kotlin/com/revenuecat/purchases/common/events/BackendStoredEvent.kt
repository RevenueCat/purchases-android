@file:Suppress("TooManyFunctions")

package com.revenuecat.purchases.common.events

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.VerifiedReward
import com.revenuecat.purchases.ads.events.AdEvent
import com.revenuecat.purchases.checkpoints.CheckpointEvent
import com.revenuecat.purchases.common.workflows.events.WorkflowEvent
import com.revenuecat.purchases.customercenter.events.CustomerCenterImpressionEvent
import com.revenuecat.purchases.customercenter.events.CustomerCenterSurveyOptionChosenEvent
import com.revenuecat.purchases.paywalls.events.CustomPaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import com.revenuecat.purchases.paywalls.events.toBackendComponentFields
import com.revenuecat.purchases.utils.Event
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Stored backend events to be flushed together by EventsManager.
 */
@Serializable
internal sealed class BackendStoredEvent : Event {

    /**
     * Represents a stored event related to the Customer Center.
     *
     * @property event The `BackendEvent.CustomerCenter` event that is being stored.
     */
    @Serializable
    @SerialName("customer_center")
    data class CustomerCenter(val event: BackendEvent.CustomerCenter) : BackendStoredEvent()

    /**
     * Represents a stored event related to Paywalls.
     *
     * @property event The `BackendEvent.Paywalls` event that is being stored.
     */
    @Serializable
    @SerialName("paywalls")
    data class Paywalls(val event: BackendEvent.Paywalls) : BackendStoredEvent()

    /**
     * Represents a stored event related to Ads.
     *
     * @property event The `BackendEvent.Ad` event that is being stored.
     */
    @Serializable
    @SerialName("ad")
    data class Ad(val event: BackendEvent.Ad) : BackendStoredEvent()

    /**
     * Represents a stored event related to a custom paywall.
     *
     * @property event The `BackendEvent.CustomPaywall` event that is being stored.
     */
    @Serializable
    @SerialName("custom_paywall_event")
    data class CustomPaywall(val event: BackendEvent.CustomPaywall) : BackendStoredEvent()

    /**
     * Represents a stored checkpoint hit event.
     */
    @Serializable
    @SerialName("checkpoint")
    data class Checkpoint(val event: BackendEvent.Checkpoint) : BackendStoredEvent()

    /**
     * Represents a stored event related to Workflows.
     */
    @Serializable
    @SerialName("workflows")
    data class Workflows(val event: BackendEvent.Workflows) : BackendStoredEvent()
}

/**
 * Converts a `BackendStoredEvent` into a `BackendEvent`.
 *
 * @receiver The stored backend event to be converted.
 * @return A `BackendEvent` instance.
 */
internal fun BackendStoredEvent.toBackendEvent(): BackendEvent {
    return when (this) {
        is BackendStoredEvent.Paywalls -> { this.event }
        is BackendStoredEvent.CustomerCenter -> { this.event }
        is BackendStoredEvent.Ad -> { this.event }
        is BackendStoredEvent.CustomPaywall -> { this.event }
        is BackendStoredEvent.Checkpoint -> { this.event }
        is BackendStoredEvent.Workflows -> { this.event }
    }
}

/**
 * Converts a checkpoint hit into its persisted backend representation.
 */
@JvmSynthetic
@OptIn(InternalRevenueCatAPI::class)
internal fun CheckpointEvent.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent.Checkpoint = BackendStoredEvent.Checkpoint(
    BackendEvent.Checkpoint(
        id = id.toString(),
        version = BackendEvent.CHECKPOINT_EVENT_SCHEMA_VERSION,
        type = BackendEvent.CHECKPOINT_EVENT_TYPE,
        identifier = identifier,
        checkpointType = checkpointType,
        appUserID = appUserID,
        appSessionID = appSessionID,
        timestamp = timestamp.time,
        result = result,
        workflowID = workflowId,
        offeringID = offeringId,
        checkpointRuleID = checkpointRuleId,
        traceID = traceId,
    ),
)

/**
 * Converts a `PaywallEvent` into a `BackendStoredEvent.Paywalls` instance.
 *
 * @receiver The `PaywallEvent` to be converted.
 * @param appUserID The user ID associated with the event.
 * @return A `BackendStoredEvent.Paywalls` containing a `BackendEvent.Paywalls`.
 */
@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun PaywallEvent.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent? {
    if (type == PaywallEventType.PURCHASE_INITIATED || type == PaywallEventType.PURCHASE_ERROR) {
        // WIP: We should implement support for these events in the backend.
        return null
    }
    val backendComponentFields = componentInteraction.toBackendComponentFields()
    return BackendStoredEvent.Paywalls(
        BackendEvent.Paywalls(
            id = creationData.id.toString(),
            version = BackendEvent.PAYWALL_EVENT_SCHEMA_VERSION,
            type = type.value,
            appUserID = appUserID,
            appSessionID = appSessionID,
            sessionID = data.sessionIdentifier.toString(),
            offeringID = data.presentedOfferingContext.offeringIdentifier,
            paywallID = data.paywallIdentifier,
            paywallRevision = data.paywallRevision,
            timestamp = creationData.date.time,
            displayMode = data.displayMode,
            darkMode = data.darkMode,
            localeIdentifier = data.localeIdentifier,
            workflowID = data.workflowId,
            presentedOfferingContext = BackendEvent.PresentedOfferingContextData.fromContext(
                context = data.presentedOfferingContext,
                paywallId = data.paywallIdentifier,
                workflowId = data.workflowId,
                traceId = data.traceId,
            ),
            exitOfferType = data.exitOfferType?.value,
            exitOfferingID = data.exitOfferingIdentifier,
            packageID = data.packageIdentifier,
            productID = data.productIdentifier,
            errorCode = data.errorCode,
            errorMessage = data.errorMessage,
            componentType = backendComponentFields.componentType,
            componentName = backendComponentFields.componentName,
            componentValue = backendComponentFields.componentValue,
            componentUrl = backendComponentFields.componentUrl,
            originIndex = backendComponentFields.originIndex,
            destinationIndex = backendComponentFields.destinationIndex,
            originContextName = backendComponentFields.originContextName,
            destinationContextName = backendComponentFields.destinationContextName,
            defaultIndex = backendComponentFields.defaultIndex,
            originPackageIdentifier = backendComponentFields.originPackageIdentifier,
            destinationPackageIdentifier = backendComponentFields.destinationPackageIdentifier,
            defaultPackageIdentifier = backendComponentFields.defaultPackageIdentifier,
            originProductIdentifier = backendComponentFields.originProductIdentifier,
            destinationProductIdentifier = backendComponentFields.destinationProductIdentifier,
            defaultProductIdentifier = backendComponentFields.defaultProductIdentifier,
            currentPackageIdentifier = backendComponentFields.currentPackageIdentifier,
            resultingPackageIdentifier = backendComponentFields.resultingPackageIdentifier,
            currentProductIdentifier = backendComponentFields.currentProductIdentifier,
            resultingProductIdentifier = backendComponentFields.resultingProductIdentifier,
            msSinceConfigure = data.msSinceConfigure,
            loadingDurationMs = data.loadingDurationMs,
            loadingIncompleteReason = data.loadingIncompleteReason,
        ),
    )
}

/**
 * Converts a `CustomerCenterImpressionEvent` into a `BackendStoredEvent.CustomerCenter` instance.
 *
 * @receiver The `CustomerCenterImpressionEvent` to be converted.
 * @param appUserID The user ID associated with the event.
 * @return A `BackendStoredEvent.CustomerCenter` containing a `BackendEvent.CustomerCenter`.
 */
@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun CustomerCenterImpressionEvent.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.CustomerCenter(
        BackendEvent.CustomerCenter(
            id = creationData.id.toString(),
            revisionID = data.revisionID,
            type = data.type,
            appUserID = appUserID,
            appSessionID = appSessionID,
            timestamp = data.timestamp.time,
            darkMode = data.darkMode,
            locale = data.locale,
            displayMode = data.displayMode,
            path = null,
            url = null,
            surveyOptionID = null,
        ),
    )
}

/**
 * Converts a `CustomerCenterSurveyOptionChosenEvent` into a `BackendStoredEvent.CustomerCenter` instance.
 *
 * @receiver The `CustomerCenterSurveyOptionChosenEvent` to be converted.
 * @param appUserID The user ID associated with the event.
 * @return A `BackendStoredEvent.CustomerCenter` containing a `BackendEvent.CustomerCenter`.
 */
@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun CustomerCenterSurveyOptionChosenEvent.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.CustomerCenter(
        BackendEvent.CustomerCenter(
            id = creationData.id.toString(),
            revisionID = data.revisionID,
            type = data.type,
            appUserID = appUserID,
            appSessionID = appSessionID,
            timestamp = data.timestamp.time,
            darkMode = data.darkMode,
            locale = data.locale,
            displayMode = data.displayMode,
            path = data.path,
            url = data.url,
            surveyOptionID = data.surveyOptionID,
        ),
    )
}

/**
 * Converts an `AdEvent` into a `BackendStoredEvent`, dispatching to the matching subtype conversion.
 *
 * @receiver The `AdEvent` to be converted.
 * @param appUserID The user ID associated with the event.
 * @param appSessionID The session ID of the app session when this event occurred.
 * @return A `BackendStoredEvent` containing a `BackendEvent.Ad`.
 */
@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent = when (this) {
    is AdEvent.Displayed -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.Open -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.Revenue -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.Loaded -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.FailedToLoad -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.RewardEarnedUnverified -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.RewardVerified -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.RewardGranted -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.RewardFailedToVerify -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.RewardedAdPromptShown -> toBackendStoredEvent(appUserID, appSessionID)
    is AdEvent.RewardedAdPromptAccepted -> toBackendStoredEvent(appUserID, appSessionID)
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.Open.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.Displayed.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.Revenue.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
            revenueMicros = revenueMicros,
            currency = currency,
            precision = precision.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.Loaded.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.FailedToLoad.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
            mediatorErrorCode = mediatorErrorCode,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.RewardedAdPromptShown.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.RewardedAdPromptAccepted.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
private val VerifiedReward.wireType: String
    get() = when (this) {
        is VerifiedReward.VirtualCurrency -> "virtual_currency"
        is VerifiedReward.Entitlement -> "entitlement"
        VerifiedReward.NoReward -> "no_reward"
        VerifiedReward.UnsupportedReward -> "unsupported_reward"
    }

@OptIn(InternalRevenueCatAPI::class)
private val VerifiedReward.wireVirtualCurrencyCode: String?
    get() = (this as? VerifiedReward.VirtualCurrency)?.code

@OptIn(InternalRevenueCatAPI::class)
private val VerifiedReward.wireVirtualCurrencyAmount: Int?
    get() = (this as? VerifiedReward.VirtualCurrency)?.amount

@OptIn(InternalRevenueCatAPI::class)
private val VerifiedReward.wireEntitlementId: String?
    get() = (this as? VerifiedReward.Entitlement)?.identifier

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.RewardEarnedUnverified.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
            rewardVerificationEnabled = rewardVerificationEnabled,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.RewardVerified.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.RewardGranted.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
            rewardType = reward.wireType,
            rewardVirtualCurrencyCode = reward.wireVirtualCurrencyCode,
            rewardVirtualCurrencyAmount = reward.wireVirtualCurrencyAmount,
            rewardEntitlementId = reward.wireEntitlementId,
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun AdEvent.RewardFailedToVerify.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.Ad(
        BackendEvent.Ad(
            id = id,
            version = eventVersion,
            type = type.value,
            timestamp = timestamp,
            networkName = networkName,
            mediatorName = mediatorName.value,
            adFormat = adFormat.value,
            placement = placement,
            adUnitId = adUnitId,
            impressionId = impressionId,
            appUserID = appUserID,
            appSessionID = appSessionID,
            captureMethod = captureMethod.value,
            rewardFailureReason = failureReason.value,
        ),
    )
}

/**
 * Converts a `CustomPaywallEvent.Impression` into a `BackendStoredEvent.CustomPaywall` instance.
 *
 * @receiver The `CustomPaywallEvent.Impression` to be converted.
 * @param appUserID The user ID associated with the event.
 * @param appSessionID The session ID of the app session when this event occurred.
 * @return A `BackendStoredEvent.CustomPaywall` containing a `BackendEvent.CustomPaywall`.
 */
@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun CustomPaywallEvent.Impression.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    return BackendStoredEvent.CustomPaywall(
        BackendEvent.CustomPaywall(
            id = creationData.id.toString(),
            version = BackendEvent.CUSTOM_PAYWALL_EVENT_SCHEMA_VERSION,
            type = "custom_paywall_impression",
            appUserID = appUserID,
            appSessionID = appSessionID,
            timestamp = creationData.date.time,
            paywallID = data.paywallId,
            offeringID = data.offeringId,
            presentedOfferingContext = BackendEvent.CustomPaywallPresentedOfferingContextData.from(
                data = data,
            ),
        ),
    )
}

@OptIn(InternalRevenueCatAPI::class)
@JvmSynthetic
internal fun WorkflowEvent.toBackendStoredEvent(
    appUserID: String,
    appSessionID: String,
): BackendStoredEvent {
    val eventName = when (this) {
        is WorkflowEvent.StepStarted -> "workflow_step_started"
        is WorkflowEvent.StepCompleted -> "workflow_step_completed"
        is WorkflowEvent.Close -> "workflow_close"
    }
    val properties = when (this) {
        is WorkflowEvent.StepStarted -> BackendEvent.Workflows.Properties(
            workflowId = workflowId,
            stepId = stepId,
            traceId = traceId,
            fromStepId = fromStepId,
            entryReason = entryReason,
            isFirstStep = isFirstStep,
            isLastStep = isLastStep,
            experimentId = experiment?.experimentId,
            experimentVariant = experiment?.experimentVariant,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = fallbackOriginalStepId,
        )
        is WorkflowEvent.StepCompleted -> BackendEvent.Workflows.Properties(
            workflowId = workflowId,
            stepId = stepId,
            traceId = traceId,
            toStepId = toStepId,
            isFirstStep = isFirstStep,
            isLastStep = isLastStep,
            experimentId = experiment?.experimentId,
            experimentVariant = experiment?.experimentVariant,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = fallbackOriginalStepId,
        )
        is WorkflowEvent.Close -> BackendEvent.Workflows.Properties(
            workflowId = workflowId,
            stepId = stepId,
            traceId = traceId,
            isFirstStep = isFirstStep,
            isLastStep = isLastStep,
            experimentId = experiment?.experimentId,
            experimentVariant = experiment?.experimentVariant,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = fallbackOriginalStepId,
        )
    }
    return BackendStoredEvent.Workflows(
        BackendEvent.Workflows(
            id = creationData.id.toString(),
            version = BackendEvent.WORKFLOW_EVENT_SCHEMA_VERSION,
            type = BackendEvent.WORKFLOW_EVENT_TYPE,
            eventName = eventName,
            timestampMs = creationData.date.time,
            appUserID = appUserID,
            appSessionID = appSessionID,
            properties = properties,
        ),
    )
}
