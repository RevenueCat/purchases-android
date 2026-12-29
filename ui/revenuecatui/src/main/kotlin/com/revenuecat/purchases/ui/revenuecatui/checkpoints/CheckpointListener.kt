package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import dev.drewhamilton.poko.Poko
import java.util.Collections
import java.util.Date
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent as PaywallFlowEvent

@ExperimentalPreviewRevenueCatUIPurchasesAPI
@Poko
public class CheckpointContext internal constructor(
    public val identifier: String,
    public val traceId: String,
    public val customVariables: Map<String, CustomVariableValue>,
)

@ExperimentalPreviewRevenueCatUIPurchasesAPI
public interface CheckpointListener {
    public fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) {}
    public fun onCheckpointResolved(context: CheckpointListenerEvent.CheckpointResolved) {}
    public fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {}
    public fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {}
    public fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) {}
}

@ExperimentalPreviewRevenueCatUIPurchasesAPI
public object CheckpointListenerEvent {
    @Poko
    public class CheckpointHit internal constructor(public val checkpoint: CheckpointContext)

    @Poko
    public class CheckpointResolved internal constructor(
        public val checkpoint: CheckpointContext,
        public val outcome: Outcome,
    ) {
        @Poko
        @Suppress("ForbiddenPublicConstructor")
        public class Outcome(public val value: String) {
            public companion object {
                public val MATCHED_FLOW: Outcome = Outcome("matched_flow")
                public val MATCHED_OFFERING: Outcome = Outcome("matched_offering")
                public val MATCHED_AD: Outcome = Outcome("matched_ad")
                public val NO_MATCH: Outcome = Outcome("no_match")
                public val UNKNOWN_CHECKPOINT: Outcome = Outcome("unknown_checkpoint")
            }
        }
    }

    @Suppress("LongParameterList")
    public class FlowEvent internal constructor(
        public val checkpoint: CheckpointContext,
        public val type: EventType,
        private val timestampMillis: Long,
        public val flowIdentifier: String?,
        public val stepIdentifier: String?,
        public val stepType: String?,
        private val source: PaywallFlowEvent,
        /** What the event applies to, or null for an unrecognized event type. */
        public val scope: Scope?,
    ) {
        private val screenTypes = source.getProperty(PaywallFlowEvent.Keys.SCREEN_TYPE)?.let {
            Collections.unmodifiableList(it.toList())
        }

        public val timestamp: Date
            get() = Date(timestampMillis)

        @Suppress("UNCHECKED_CAST")
        public fun <T : Any> getProperty(key: PaywallFlowEvent.Key<T>): T? = when (key) {
            PaywallFlowEvent.Keys.TRACE_ID -> null
            PaywallFlowEvent.Keys.SCREEN_TYPE -> screenTypes as T?
            else -> source.getProperty(key)
        }

        /** Whether the event applies to the Flow or a paywall session. */
        @Poko
        public class Scope private constructor(public val value: String) {
            public companion object {
                public val FLOW: Scope = Scope("flow")
                public val PAYWALL: Scope = Scope("paywall")
            }
        }

        @Poko
        @Suppress("ForbiddenPublicConstructor")
        public class EventType(public val value: String) {
            public companion object {
                public val FLOW_STEP_STARTED: EventType = EventType("flow_step_started")
                public val FLOW_STEP_COMPLETED: EventType = EventType("flow_step_completed")
                public val FLOW_COMPONENT_INTERACTED: EventType = EventType("flow_component_interacted")

                /** A Flow or a paywall session closed. See [FlowEvent.scope]. */
                public val FLOW_CLOSED: EventType = EventType("flow_close")
            }
        }
    }

    @Poko
    public class CheckpointCompleted internal constructor(
        public val checkpoint: CheckpointContext,
        public val result: CheckpointResult,
    )

    public class CheckpointError internal constructor(
        public val checkpoint: CheckpointContext,
        public val error: Throwable,
        public val failureKind: CheckpointFailureKind,
    )
}
