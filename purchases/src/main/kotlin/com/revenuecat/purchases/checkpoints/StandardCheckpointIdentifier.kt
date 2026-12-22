package com.revenuecat.purchases.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI

/** An identifier owned by the SDK for an automatic checkpoint. */
@InternalRevenueCatAPI
public class StandardCheckpointIdentifier private constructor(name: String) {
    public val value: String = "$" + name

    public companion object {
        // Before shipping a new Standard Checkpoint, add its exact `$`-prefixed raw value to Khepri's allowlist.
        public val APP_FOREGROUNDED: StandardCheckpointIdentifier = StandardCheckpointIdentifier("app_foregrounded")
        public val APP_SESSION_STARTED: StandardCheckpointIdentifier =
            StandardCheckpointIdentifier("app_session_started")
        public val CHECKOUT_CANCELLED: StandardCheckpointIdentifier = StandardCheckpointIdentifier("checkout_cancelled")
        public val FLOW_CLOSED: StandardCheckpointIdentifier = StandardCheckpointIdentifier("flow_closed")
        public val PAYWALL_CLOSED: StandardCheckpointIdentifier = StandardCheckpointIdentifier("paywall_closed")

        internal fun isKnown(identifier: String): Boolean =
            identifier == APP_FOREGROUNDED.value || identifier == APP_SESSION_STARTED.value ||
                identifier == CHECKOUT_CANCELLED.value || identifier == FLOW_CLOSED.value ||
                identifier == PAYWALL_CLOSED.value
    }
}
