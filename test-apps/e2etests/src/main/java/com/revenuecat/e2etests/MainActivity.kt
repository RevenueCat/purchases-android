package com.revenuecat.e2etests

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.revenuecat.e2etests.checkpoint.CheckpointScreen
import com.revenuecat.e2etests.main.DeveloperProvidedOfferingScreen
import com.revenuecat.e2etests.main.IntroOffersScreen
import com.revenuecat.e2etests.main.MainPage
import com.revenuecat.e2etests.main.NoPaywallScreen
import com.revenuecat.e2etests.ui.theme.PurchasesandroidTheme
import com.revenuecat.e2etests.workflow.PaywallViewExitOfferScreen
import com.revenuecat.e2etests.workflow.PresentedWorkflowScreen
import com.revenuecat.e2etests.workflow.WorkflowScreen
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallActivityLauncher
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResultHandler
import com.revenuecat.purchases.ui.revenuecatui.presentPaywall

class MainActivity : ComponentActivity(), PaywallResultHandler {

    private lateinit var paywallLauncher: PaywallActivityLauncher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Registered before the activity is started, per ActivityResultLauncher rules. Used by the
        // presented-workflow flow to exercise the exit-offer-aware Activity path.
        paywallLauncher = PaywallActivityLauncher(this, this)

        // Maestro delivers launch arguments as Activity intent extras; here we only use them to
        // pick which screen to show and to pass a custom-variable override. Purchases is configured
        // in E2ETestsApplication.
        val flow = E2ETestFlow.fromRawValue(intent.getStringExtra(E2ETestFlow.INTENT_EXTRA_KEY))
        val usersCountOverride = intent.getStringExtra(CUSTOM_USERS_COUNT_EXTRA_KEY)?.toIntOrNull()
        val offeringId = intent.getStringExtra(WORKFLOW_OFFERING_EXTRA_KEY)
        val logInAppUserIds = intent.getStringExtra(LOG_IN_APP_USER_IDS_EXTRA_KEY)
            ?.split(",")
            .orEmpty()
        val workflowId = intent.getStringExtra(WORKFLOW_ID_EXTRA_KEY)
        val checkpointIdentifier = intent.getStringExtra(CHECKPOINT_IDENTIFIER_EXTRA_KEY)
        val checkpointAttribute = intent.getStringExtra(CHECKPOINT_ATTRIBUTE_EXTRA_KEY)
        val checkpointPresenter = intent.getStringExtra(CHECKPOINT_PRESENTER_EXTRA_KEY)
        val productIds = intent.getStringExtra(PRODUCT_IDS_EXTRA_KEY)
            ?.split(",")
            .orEmpty()
        setContent {
            PurchasesandroidTheme {
                when (flow) {
                    E2ETestFlow.OPEN_WORKFLOW -> WorkflowScreen(
                        usersCountOverride = usersCountOverride,
                        offeringId = offeringId,
                        logInAppUserIds = logInAppUserIds,
                        workflowId = workflowId,
                    )
                    E2ETestFlow.OPEN_WORKFLOW_PRESENTED -> PresentedWorkflowScreen(
                        onPresentPaywall = { paywallLauncher.launch(it) },
                    )
                    E2ETestFlow.OPEN_PAYWALL_VIEW_EXIT_OFFER -> PaywallViewExitOfferScreen()
                    E2ETestFlow.OPEN_NO_PAYWALL -> NoPaywallScreen()
                    E2ETestFlow.OPEN_DEVELOPER_PROVIDED_OFFERING -> DeveloperProvidedOfferingScreen()
                    E2ETestFlow.OPEN_CHECKPOINT -> CheckpointScreen(
                        identifier = checkpointIdentifier ?: DEFAULT_CHECKPOINT_IDENTIFIER,
                        useAppPresenter = checkpointPresenter == APP_CHECKPOINT_PRESENTER,
                        attribute = checkpointAttribute,
                    )
                    E2ETestFlow.INTRO_OFFERS -> IntroOffersScreen(productIds = productIds)
                    null -> MainPage()
                }
            }
        }
        if (savedInstanceState == null && intent.action == Intent.ACTION_VIEW) {
            Purchases.sharedInstance.presentPaywall(intent, this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Purchases.sharedInstance.presentPaywall(intent, this)
    }

    override fun onActivityResult(result: PaywallResult) {
        // No-op: dismissing the presented paywall returns here and shows the launcher screen again.
    }

    private companion object {
        const val CUSTOM_USERS_COUNT_EXTRA_KEY = "custom_users_count"
        const val WORKFLOW_OFFERING_EXTRA_KEY = "workflow_offering_identifier"
        const val WORKFLOW_ID_EXTRA_KEY = "workflow_id"

        // Comma-separated app user ids. Each one gets a button that logs in as it.
        const val LOG_IN_APP_USER_IDS_EXTRA_KEY = "log_in_app_user_ids"
        const val CHECKPOINT_IDENTIFIER_EXTRA_KEY = "checkpoint_identifier"
        const val DEFAULT_CHECKPOINT_IDENTIFIER = "donottouch_sdk_everyone"

        // "app" presents the resolved offering with an app-owned presenter instead of the SDK's.
        const val CHECKPOINT_PRESENTER_EXTRA_KEY = "checkpoint_presenter"
        const val APP_CHECKPOINT_PRESENTER = "app"

        // Sets the `should_use_custom_ui` attribute before the hit.
        const val CHECKPOINT_ATTRIBUTE_EXTRA_KEY = "checkpoint_attribute"

        // Comma-separated product ids for the intro offers flow.
        const val PRODUCT_IDS_EXTRA_KEY = "product_ids"
    }
}
