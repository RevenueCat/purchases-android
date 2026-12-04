package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import dev.drewhamilton.poko.Poko
import java.util.Date
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent as PaywallFlowEvent

@Poko
internal class CheckpointContext(
    val identifier: String,
    val traceId: String,
    val customVariables: Map<String, CustomVariableValue>,
)

internal interface CheckpointListener {
    fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) {}
    fun onCheckpointResolved(context: CheckpointListenerEvent.CheckpointResolved) {}
    fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {}
    fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {}
    fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) {}
}

internal object CheckpointListenerEvent {
    @Poko
    class CheckpointHit(val checkpoint: CheckpointContext)

    @Poko
    class CheckpointResolved(val checkpoint: CheckpointContext, val outcome: Outcome) {
        @Poko
        class Outcome(val value: String) {
            companion object {
                val MATCHED_FLOW = Outcome("matched_flow")
                val MATCHED_OFFERING = Outcome("matched_offering")
                val MATCHED_AD = Outcome("matched_ad")
                val NO_MATCH = Outcome("no_match")
                val UNKNOWN_CHECKPOINT = Outcome("unknown_checkpoint")
            }
        }
    }

    @Suppress("LongParameterList")
    class FlowEvent(
        val checkpoint: CheckpointContext,
        val type: EventType,
        private val timestampMillis: Long,
        val flowIdentifier: String?,
        val stepIdentifier: String?,
        val stepType: String?,
        private val source: PaywallFlowEvent,
        val scope: Scope?,
    ) {
        val timestamp: Date
            get() = Date(timestampMillis)

        fun <T : Any> getProperty(key: PaywallFlowEvent.Key<T>): T? =
            if (key == PaywallFlowEvent.Keys.TRACE_ID) null else source.getProperty(key)

        @Poko
        class Scope private constructor(val value: String) {
            companion object {
                val FLOW = Scope("flow")
                val PAYWALL = Scope("paywall")
            }
        }

        @Poko
        class EventType(val value: String) {
            companion object {
                val FLOW_STEP_STARTED = EventType("flow_step_started")
                val FLOW_STEP_COMPLETED = EventType("flow_step_completed")
                val FLOW_CLOSED = EventType("flow_close")
            }
        }
    }

    @Poko
    class CheckpointCompleted(val checkpoint: CheckpointContext, val result: CheckpointResult)

    class CheckpointError(
        val checkpoint: CheckpointContext,
        val error: Throwable,
        val failureKind: CheckpointFailureKind,
    )
}
