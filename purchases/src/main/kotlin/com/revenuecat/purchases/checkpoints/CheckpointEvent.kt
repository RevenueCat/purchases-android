package com.revenuecat.purchases.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.events.FeatureEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Date
import java.util.UUID

/**
 * What a checkpoint resolved to, as reported in the `result` field of a checkpoint hit. The values are the
 * vocabulary khepri validates the field against, which describes what the SDK did rather than what it matched.
 */
@Serializable
internal enum class CheckpointHitResult {
    /** A workflow matched and RevenueCat-managed UI is presented for it. */
    @SerialName("present_ui")
    PRESENT_UI,

    /** An offering matched and is handed back to the app, which decides whether to present anything. */
    @SerialName("return_data")
    RETURN_DATA,

    @SerialName("no_match")
    NO_MATCH,

    @SerialName("configuration_unavailable")
    CONFIGURATION_UNAVAILABLE,

    @SerialName("unknown_checkpoint")
    UNKNOWN_CHECKPOINT,
}

/**
 * Whether a checkpoint is one RevenueCat defines or one the app declares.
 *
 * Every checkpoint is [CUSTOM] today. [STANDARD] is declared so the backend vocabulary and this one stay in
 * step, and so producing it later is a one-line change rather than a new type.
 */
@Serializable
internal enum class CheckpointType {
    @SerialName("standard")
    STANDARD,

    @SerialName("custom")
    CUSTOM,
}

/**
 * Records that a checkpoint was hit and what it resolved to. This is persisted and sent through the shared
 * analytics events pipeline.
 */
@OptIn(InternalRevenueCatAPI::class)
internal data class CheckpointEvent(
    val identifier: String,
    val checkpointType: CheckpointType,
    val result: CheckpointHitResult,
    val workflowId: String? = null,
    val offeringId: String? = null,
    val checkpointRuleId: String? = null,
    val traceId: String? = null,
    val id: UUID = UUID.randomUUID(),
    val timestamp: Date = Date(),
) : FeatureEvent

/**
 * Builds the hit event for a resolved checkpoint.
 */
@JvmSynthetic
@OptIn(InternalRevenueCatAPI::class)
internal fun CheckpointResolution.toCheckpointEvent(identifier: String, timestamp: Date): CheckpointEvent =
    when (this) {
        is CheckpointResolution.MatchedWorkflow -> CheckpointEvent(
            identifier = identifier,
            checkpointType = CheckpointType.CUSTOM,
            result = CheckpointHitResult.PRESENT_UI,
            workflowId = workflow.id,
            checkpointRuleId = checkpointRuleId,
            traceId = traceId,
            timestamp = timestamp,
        )
        is CheckpointResolution.MatchedOffering -> CheckpointEvent(
            identifier = identifier,
            checkpointType = CheckpointType.CUSTOM,
            result = CheckpointHitResult.RETURN_DATA,
            offeringId = offering.identifier,
            checkpointRuleId = checkpointRuleId,
            traceId = traceId,
            timestamp = timestamp,
        )
        // An ad is handed to the app's registered presenter rather than presented by RevenueCat UI.
        is CheckpointResolution.MatchedAd -> CheckpointEvent(
            identifier = identifier,
            checkpointType = CheckpointType.CUSTOM,
            result = CheckpointHitResult.RETURN_DATA,
            checkpointRuleId = checkpointRuleId,
            traceId = traceId,
            timestamp = timestamp,
        )
        // A NoAction carries no rule id by construction: CONFIGURATION_UNAVAILABLE is about this SDK's state
        // rather than about the rule that matched.
        is CheckpointResolution.NoAction -> CheckpointEvent(
            identifier = identifier,
            checkpointType = CheckpointType.CUSTOM,
            result = reason.toCheckpointHitResult(),
            traceId = traceId ?: UUID.randomUUID().toString(),
            timestamp = timestamp,
        )
    }

@OptIn(InternalRevenueCatAPI::class)
private fun CheckpointResolution.NoAction.Reason.toCheckpointHitResult(): CheckpointHitResult =
    when (this) {
        CheckpointResolution.NoAction.Reason.NO_MATCH -> CheckpointHitResult.NO_MATCH
        CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE ->
            CheckpointHitResult.CONFIGURATION_UNAVAILABLE
        CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT -> CheckpointHitResult.UNKNOWN_CHECKPOINT
    }
