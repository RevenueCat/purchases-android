package com.revenuecat.samplecat.config

/**
 * The checkpoint identifiers that the Checkpoints tab fires. Create each checkpoint in the RevenueCat dashboard,
 * or change these values to checkpoints that you already have.
 */
internal object CheckpointIdentifiers {
    const val HARD_PAYWALL = "hard_paywall"
    const val SOFT_PAYWALL = "soft_paywall"
    const val ONBOARDING_COMPLETE = "onboarding_complete"
    const val ENTITLEMENT_GATE = "entitlement_gate"
    const val INTERSTITIAL_AD = "interstitial_ad"
    const val REWARDED_AD = "rewarded_ad"
}
