package com.revenuecat.purchases.common.events

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.checkpoints.CheckpointHitResult
import com.revenuecat.purchases.checkpoints.CheckpointType
import com.revenuecat.purchases.common.Config
import com.revenuecat.purchases.customercenter.CustomerCenterConfigData
import com.revenuecat.purchases.customercenter.events.CustomerCenterDisplayMode
import com.revenuecat.purchases.customercenter.events.CustomerCenterEventType
import com.revenuecat.purchases.paywalls.events.CustomPaywallEvent
import com.revenuecat.purchases.utils.Event
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Backend events
 */
@Serializable
internal sealed class BackendEvent : Event {

    /**
     * Represents an event related to the Customer Center.
     *
     * @property id Unique identifier for the event.
     * @property revisionID The revision identifier.
     * @property type Type of the event.
     * @property appUserID The app user identifier associated with this event.
     * @property appSessionID The session ID of the app session when this event occurred.
     * Differs from PaywallEvent.sessionID
     * @property timestamp Unix timestamp representing when the event occurred.
     * @property darkMode Whether the app was in dark mode at the time of the event.
     * @property locale The locale setting of the device.
     * @property isSandbox Whether the event originated from a sandbox environment.
     * @property displayMode The display mode of the Customer Center.
     */
    @OptIn(InternalRevenueCatAPI::class)
    @Serializable
    @SerialName("customer_center")
    data class CustomerCenter constructor(
        val id: String,
        @SerialName("revision_id")
        val revisionID: Int,
        val type: CustomerCenterEventType,
        @SerialName("app_user_id")
        val appUserID: String,
        @SerialName("app_session_id")
        val appSessionID: String,
        val timestamp: Long,
        @SerialName("dark_mode")
        val darkMode: Boolean,
        val locale: String,
        @SerialName("display_mode")
        val displayMode: CustomerCenterDisplayMode,

        // only valid for survey option chosen
        val path: CustomerCenterConfigData.HelpPath.PathType?,
        val url: String?,
        @SerialName("survey_option_id")
        val surveyOptionID: String?,
    ) : BackendEvent()

    /**
     * Represents an event related to Paywalls.
     *
     * @property id Unique identifier for the event.
     * @property version Version number of the Paywall.
     * @property type Type of the event.
     * @property appUserID The app user identifier associated with this event.
     * @property sessionID The session ID of the app session when this event occurred.
     * @property offeringID The offering ID related to this paywall event.
     * @property paywallRevision Revision number of the paywall.
     * @property timestamp Unix timestamp representing when the event occurred.
     * @property displayMode The display mode of the Paywall.
     * @property darkMode Whether the app was in dark mode at the time of the event.
     * @property localeIdentifier The locale identifier of the device.
     * @property exitOfferType The type of exit offer shown. Only for exit offer events.
     * @property exitOfferingID The offering ID of the exit offer shown. Only for exit offer events.
     * @property packageID The package ID of the purchase attempted. Only for purchase attempt events.
     * @property productID The product ID of the purchase attempted. Only for purchase attempt events.
     * @property errorCode The error code if an error occurred. Only for purchase attempt error events.
     * @property errorMessage The error message if an error occurred. Only for purchase attempt error events.
     */
    @Serializable
    @SerialName("paywalls")
    data class Paywalls(
        val id: String,
        val version: Int,
        val type: String,
        @SerialName("app_user_id")
        val appUserID: String,
        @SerialName("app_session_id")
        val appSessionID: String? = null,
        @SerialName("session_id")
        val sessionID: String,
        @SerialName("offering_id")
        val offeringID: String,
        @SerialName("paywall_id")
        val paywallID: String?,
        @SerialName("paywall_revision")
        val paywallRevision: Int,
        val timestamp: Long,
        @SerialName("display_mode")
        val displayMode: String,
        @SerialName("dark_mode")
        val darkMode: Boolean,
        @SerialName("locale")
        val localeIdentifier: String,
        @SerialName("workflow_id")
        val workflowID: String? = null,
        @SerialName("presented_offering_context")
        val presentedOfferingContext: PresentedOfferingContextData? = null,
        @SerialName("exit_offer_type")
        val exitOfferType: String? = null,
        @SerialName("exit_offering_id")
        val exitOfferingID: String? = null,
        @SerialName("package_id")
        val packageID: String? = null,
        @SerialName("product_id")
        val productID: String? = null,
        @SerialName("error_code")
        val errorCode: Int? = null,
        @SerialName("error_message")
        val errorMessage: String? = null,
        @SerialName("component_type")
        val componentType: String? = null,
        @SerialName("component_name")
        val componentName: String? = null,
        @SerialName("component_value")
        val componentValue: String? = null,
        @SerialName("component_url")
        val componentUrl: String? = null,
        @SerialName("origin_index")
        val originIndex: Int? = null,
        @SerialName("destination_index")
        val destinationIndex: Int? = null,
        @SerialName("origin_context_name")
        val originContextName: String? = null,
        @SerialName("destination_context_name")
        val destinationContextName: String? = null,
        @SerialName("default_index")
        val defaultIndex: Int? = null,
        @SerialName("origin_package_id")
        val originPackageIdentifier: String? = null,
        @SerialName("destination_package_id")
        val destinationPackageIdentifier: String? = null,
        @SerialName("default_package_id")
        val defaultPackageIdentifier: String? = null,
        @SerialName("origin_product_id")
        val originProductIdentifier: String? = null,
        @SerialName("destination_product_id")
        val destinationProductIdentifier: String? = null,
        @SerialName("default_product_id")
        val defaultProductIdentifier: String? = null,
        @SerialName("current_package_id")
        val currentPackageIdentifier: String? = null,
        @SerialName("resulting_package_id")
        val resultingPackageIdentifier: String? = null,
        @SerialName("current_product_id")
        val currentProductIdentifier: String? = null,
        @SerialName("resulting_product_id")
        val resultingProductIdentifier: String? = null,
        @SerialName("ms_since_configure")
        val msSinceConfigure: Int? = null,
        @SerialName("loading_duration_ms")
        val loadingDurationMs: Int? = null,
        @SerialName("loading_incomplete_reason")
        val loadingIncompleteReason: String? = null,
    ) : BackendEvent()

    @Serializable
    data class PresentedOfferingContextData(
        @SerialName("placement_identifier")
        val placementIdentifier: String? = null,
        @SerialName("targeting_revision")
        val targetingRevision: Int? = null,
        @SerialName("targeting_rule_id")
        val targetingRuleId: String? = null,
        @SerialName("paywall_id")
        val paywallID: String? = null,
        @SerialName("workflow_id")
        val workflowID: String? = null,
        @SerialName("trace_id")
        val traceId: String? = null,
    ) {
        companion object {
            fun fromContext(
                context: PresentedOfferingContext,
                paywallId: String? = null,
                workflowId: String? = null,
                traceId: String? = null,
            ): PresentedOfferingContextData? {
                val hasPlacement = context.placementIdentifier != null || context.targetingContext != null
                val hasAttribution = paywallId != null || workflowId != null || traceId != null
                if (!hasPlacement && !hasAttribution) {
                    return null
                }
                return PresentedOfferingContextData(
                    placementIdentifier = context.placementIdentifier,
                    targetingRevision = context.targetingContext?.revision,
                    targetingRuleId = context.targetingContext?.ruleId,
                    paywallID = paywallId,
                    workflowID = workflowId,
                    traceId = traceId,
                )
            }
        }
    }

    /**
     * Represents an event related to a custom paywall.
     *
     * @property id Unique identifier for the event.
     * @property version Version number of the event schema.
     * @property type Type of the event.
     * @property appUserID The app user identifier associated with this event.
     * @property appSessionID The session ID of the app session when this event occurred.
     * @property timestamp Unix timestamp representing when the event occurred.
     * @property paywallID The identifier of the custom paywall.
     * @property offeringID The offering ID related to this custom paywall event.
     * @property presentedOfferingContext The placement and targeting context for the offering, if any.
     */
    @Serializable
    @SerialName("custom_paywall_event")
    data class CustomPaywall(
        val id: String,
        val version: Int,
        val type: String,
        @SerialName("app_user_id")
        val appUserID: String,
        @SerialName("app_session_id")
        val appSessionID: String? = null,
        val timestamp: Long,
        @SerialName("paywall_id")
        val paywallID: String? = null,
        @SerialName("offering_id")
        val offeringID: String? = null,
        @SerialName("presented_offering_context")
        val presentedOfferingContext: CustomPaywallPresentedOfferingContextData? = null,
    ) : BackendEvent()

    /**
     * Represents a checkpoint hit and what the checkpoint resolved to.
     *
     * @property checkpointType Whether the checkpoint is one RevenueCat defines or one the app declares.
     * @property result What the checkpoint resolved to. Null only for hits recorded by an SDK version that sent
     * the event before evaluating the checkpoint.
     * @property workflowID The workflow the checkpoint matched, when it matched one.
     * @property offeringID The offering the checkpoint resolved to, when it resolved to one.
     * @property checkpointRuleID The checkpoint rule that was served, when the checkpoint matched one.
     * @property traceID Shared with the events of the workflow run the checkpoint started, if any.
     */
    @OptIn(InternalRevenueCatAPI::class)
    @Serializable
    @SerialName("checkpoint")
    data class Checkpoint(
        val id: String,
        val version: Int,
        val type: String,
        val identifier: String,
        @SerialName("checkpoint_type")
        val checkpointType: CheckpointType? = null,
        @SerialName("app_user_id")
        val appUserID: String,
        @SerialName("app_session_id")
        val appSessionID: String,
        val timestamp: Long,
        val result: CheckpointHitResult? = null,
        @SerialName("workflow_id")
        val workflowID: String? = null,
        @SerialName("offering_id")
        val offeringID: String? = null,
        @SerialName("checkpoint_rule_id")
        val checkpointRuleID: String? = null,
        @SerialName("trace_id")
        val traceID: String? = null,
    ) : BackendEvent()

    /**
     * Wire shape for workflow lifecycle events. Matches khepri's WorkflowsEvent schema.
     */
    @Serializable
    @SerialName("workflows")
    @OptIn(ExperimentalSerializationApi::class)
    data class Workflows(
        val id: String,
        val version: Int,
        val type: String,
        @SerialName("event_name")
        val eventName: String,
        @SerialName("timestamp_ms")
        val timestampMs: Long,
        @SerialName("app_user_id")
        val appUserID: String,
        @SerialName("app_session_id")
        val appSessionID: String? = null,
        @EncodeDefault(EncodeDefault.Mode.ALWAYS)
        val context: Context = Context(),
        val properties: Properties,
    ) : BackendEvent() {

        @Serializable
        @OptIn(ExperimentalSerializationApi::class, InternalRevenueCatAPI::class)
        data class Context(
            @EncodeDefault(EncodeDefault.Mode.ALWAYS)
            val platform: String = WORKFLOW_CONTEXT_PLATFORM,
            @SerialName("sdk_version")
            @EncodeDefault(EncodeDefault.Mode.ALWAYS)
            val sdkVersion: String = Config.frameworkVersion,
            val locale: String? = null,
        ) {
            private companion object {
                const val WORKFLOW_CONTEXT_PLATFORM = "android"
            }
        }

        @Serializable
        data class Properties(
            @SerialName("workflow_id")
            val workflowId: String,
            @SerialName("step_id")
            val stepId: String,
            @SerialName("trace_id")
            val traceId: String? = null,
            @SerialName("from_step_id")
            val fromStepId: String? = null,
            @SerialName("to_step_id")
            val toStepId: String? = null,
            @SerialName("entry_reason")
            val entryReason: String? = null,
            @SerialName("is_first_step")
            val isFirstStep: Boolean? = null,
            @SerialName("is_last_step")
            val isLastStep: Boolean? = null,
            @SerialName("experiment_id")
            val experimentId: String? = null,
            @SerialName("experiment_variant")
            val experimentVariant: String? = null,
            @SerialName("blob_ref")
            val workflowBlobRef: String? = null,
            @SerialName("fallback_original_step_id")
            val fallbackOriginalStepId: String? = null,
        )
    }

    @Serializable
    data class CustomPaywallPresentedOfferingContextData(
        @SerialName("placement_identifier")
        val placementIdentifier: String? = null,
        @SerialName("targeting_revision")
        val targetingRevision: Int? = null,
        @SerialName("targeting_rule_id")
        val targetingRuleId: String? = null,
        @SerialName("workflow_id")
        val workflowId: String? = null,
        @SerialName("step_id")
        val stepId: String? = null,
        @SerialName("blob_ref")
        val blobRef: String? = null,
    ) {
        companion object {
            @OptIn(InternalRevenueCatAPI::class)
            fun from(
                data: CustomPaywallEvent.Impression.Data,
            ): CustomPaywallPresentedOfferingContextData? {
                val hasPlacement = data.placementIdentifier != null || data.targetingRevision != null ||
                    data.targetingRuleId != null
                val hasWorkflow = data.workflowId != null || data.stepId != null || data.blobRef != null
                if (!hasPlacement && !hasWorkflow) {
                    return null
                }
                return CustomPaywallPresentedOfferingContextData(
                    placementIdentifier = data.placementIdentifier,
                    targetingRevision = data.targetingRevision,
                    targetingRuleId = data.targetingRuleId,
                    workflowId = data.workflowId,
                    stepId = data.stepId,
                    blobRef = data.blobRef,
                )
            }
        }
    }

    @Serializable
    @SerialName("ad")
    data class Ad(
        val id: String,
        val version: Int,
        val type: String,
        @SerialName("timestamp_ms")
        val timestamp: Long,
        @SerialName("network_name")
        val networkName: String? = null,
        @SerialName("mediator_name")
        val mediatorName: String,
        @SerialName("ad_format")
        val adFormat: String? = null,
        val placement: String?,
        @SerialName("ad_unit_id")
        val adUnitId: String,
        @SerialName("impression_id")
        val impressionId: String?,
        @SerialName("app_user_id")
        val appUserID: String,
        @SerialName("app_session_id")
        val appSessionID: String,
        @SerialName("capture_method")
        val captureMethod: String? = null,

        // Revenue event only fields
        @SerialName("revenue_micros")
        val revenueMicros: Long? = null,
        val currency: String? = null,
        val precision: String? = null,

        // Failed to load event only fields
        @SerialName("mediator_error_code")
        val mediatorErrorCode: Int? = null,

        // Reward event only fields
        @SerialName("reward_verification_enabled")
        val rewardVerificationEnabled: Boolean? = null,
        @SerialName("reward_type")
        val rewardType: String? = null,
        @SerialName("reward_virtual_currency_code")
        val rewardVirtualCurrencyCode: String? = null,
        @SerialName("reward_virtual_currency_amount")
        val rewardVirtualCurrencyAmount: Int? = null,
        @SerialName("reward_entitlement_id")
        val rewardEntitlementId: String? = null,
        @SerialName("reward_failure_reason")
        val rewardFailureReason: String? = null,
    ) : BackendEvent()

    /**
     * Companion object containing constants related to backend events.
     */
    companion object {
        /**
         * Defines the version number of the paywall event schema.
         */
        const val PAYWALL_EVENT_SCHEMA_VERSION = 1

        /**
         * Defines the version number of the customer center event schema.
         */
        const val CUSTOMER_CENTER_EVENT_SCHEMA_VERSION = 1

        /**
         * Defines the version number of the ad event schema.
         */
        const val AD_EVENT_SCHEMA_VERSION = 1

        /**
         * Defines the version number of the custom paywall event schema.
         */
        const val CUSTOM_PAYWALL_EVENT_SCHEMA_VERSION = 1

        /**
         * Defines the version number of the checkpoint event schema.
         */
        const val CHECKPOINT_EVENT_SCHEMA_VERSION = 1

        /**
         * Defines the type identifier for checkpoint hit events.
         */
        const val CHECKPOINT_EVENT_TYPE = "checkpoint_hit"

        /**
         * Defines the version number of the workflow event schema.
         */
        const val WORKFLOW_EVENT_SCHEMA_VERSION = 1

        /**
         * Defines the type identifier for workflow events.
         */
        const val WORKFLOW_EVENT_TYPE = "workflows"
    }
}
