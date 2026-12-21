package com.revenuecat.e2etests

/**
 * The E2E test flow to run, selected via a Maestro launch argument. On Android, Maestro
 * `launchApp.arguments` are delivered as Activity intent extras, read in [MainActivity].
 */
internal enum class E2ETestFlow(val rawValue: String) {
    OPEN_WORKFLOW("open_workflow"),
    OPEN_WORKFLOW_PRESENTED("open_workflow_presented"),
    OPEN_PAYWALL_VIEW_EXIT_OFFER("open_paywall_view_exit_offer"),
    OPEN_NO_PAYWALL("open_no_paywall"),
    OPEN_DEVELOPER_PROVIDED_OFFERING("open_developer_provided_offering"),
    OPEN_CHECKPOINT("open_checkpoint"),
    INTRO_OFFERS("intro_offers"),
    ;

    companion object {
        const val INTENT_EXTRA_KEY = "e2e_test_flow"

        fun fromRawValue(value: String?): E2ETestFlow? =
            entries.firstOrNull { it.rawValue == value }
    }
}
