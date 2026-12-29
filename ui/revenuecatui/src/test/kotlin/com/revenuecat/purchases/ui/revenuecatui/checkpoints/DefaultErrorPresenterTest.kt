package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.ui.revenuecatui.R
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class DefaultErrorPresenterTest {

    private lateinit var controller: ActivityController<Activity>
    private lateinit var mockPurchases: Purchases
    private lateinit var presenter: DefaultErrorPresenter

    private val messages = mutableListOf<String>()
    private val errorIcons = mutableListOf<Boolean>()
    private val resourceContexts = mutableListOf<Context>()
    private var acknowledge: (() -> Unit)? = null
    private var localeOverride: String? = null
    private var completions = 0
    private val completion = ErrorPresenter.Completion { completions++ }

    @Before
    fun setup() {
        controller = Robolectric.buildActivity(Activity::class.java).setup()
        mockPurchases = mockk {
            every { currentActivity } answers { controller.get() }
            every { preferredUILocaleOverride } answers { localeOverride }
        }
        presenter = DefaultErrorPresenter(mockPurchases) { activity, resources, content, showErrorIcon, onAcknowledged ->
            messages += content.message
            errorIcons += showErrorIcon
            resourceContexts += resources
            acknowledge = onAcknowledged
            View(activity)
        }
    }

    @Test
    fun `presenting shows a dialog over the current activity`() {
        present()

        val dialog = ShadowDialog.getLatestDialog()
        assertThat(dialog).isNotNull
        assertThat(dialog.isShowing).isTrue
        assertThat(completions).isZero
    }

    @Test
    fun `an error before the flow says the content could not be loaded`() {
        present(
            params(
                kind = CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN,
                error = PurchasesError(PurchasesErrorCode.ConfigurationError, "Step 'x' has no screen_id"),
            ),
        )

        assertThat(messages).containsExactly(string(R.string.revenuecatui_checkpoint_error_load))
    }

    @Test
    fun `an error after the flow says the purchases could not be verified`() {
        present(
            params(
                kind = CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED,
                error = PurchasesError(PurchasesErrorCode.UnknownBackendError, "500"),
            ),
        )

        assertThat(messages).containsExactly(string(R.string.revenuecatui_checkpoint_error_sync))
    }

    @Test
    fun `a network error reads the same whatever the kind of failure`() {
        listOf(
            CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN,
            CheckpointFailureKind.FLOW_ACTION_FAILED,
            CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED,
        ).forEach { kind ->
            present(params(kind = kind, error = PurchasesError(PurchasesErrorCode.NetworkError, "timeout")))
        }

        assertThat(messages).containsOnly(string(R.string.revenuecatui_checkpoint_error_network))
        assertThat(messages).hasSize(3)
    }

    @Test
    fun `an error during the flow is worded by its code`() {
        val expected = mapOf(
            PurchasesErrorCode.StoreProblemError to R.string.revenuecatui_checkpoint_error_store,
            PurchasesErrorCode.PurchaseNotAllowedError to R.string.revenuecatui_checkpoint_error_purchase_not_allowed,
            PurchasesErrorCode.ProductNotAvailableForPurchaseError to
                R.string.revenuecatui_checkpoint_error_product_unavailable,
            PurchasesErrorCode.ProductAlreadyPurchasedError to R.string.revenuecatui_checkpoint_error_already_purchased,
            PurchasesErrorCode.PaymentPendingError to R.string.revenuecatui_checkpoint_error_payment_pending,
            PurchasesErrorCode.UnknownError to R.string.revenuecatui_checkpoint_error_generic,
            PurchasesErrorCode.InvalidReceiptError to R.string.revenuecatui_checkpoint_error_generic,
        )

        expected.keys.forEach { code -> present(params(error = PurchasesError(code, "raw detail"))) }

        assertThat(messages).containsExactlyElementsOf(expected.values.map { string(it) })
    }

    @Test
    fun `only a pending payment during the flow omits the error icon`() {
        val pending = PurchasesError(PurchasesErrorCode.PaymentPendingError)
        present(params(error = pending))
        present(params(error = PurchasesError(PurchasesErrorCode.StoreProblemError)))
        present(params(kind = CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN, error = pending))
        present(params(kind = CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED, error = pending))

        assertThat(errorIcons).containsExactly(false, true, true, true)
    }

    @Test
    fun `a pending payment keeps the app's dialog copy without an error icon`() {
        val dialog = CheckpointErrorDialog("Awaiting approval", "Got it")
        var shown: CheckpointErrorDialog? = null
        presenter = DefaultErrorPresenter(mockPurchases, dialogOverride = dialog) { activity, _, content, icon, _ ->
            shown = content
            errorIcons += icon
            View(activity)
        }

        present(params(error = PurchasesError(PurchasesErrorCode.PaymentPendingError)))

        assertThat(shown).isEqualTo(dialog)
        assertThat(errorIcons).containsExactly(false)
    }

    @Test
    fun `a simulated Test Store failure shows its own description`() {
        present(params(error = PurchasesError(PurchasesErrorCode.TestStoreSimulatedPurchaseError, "Simulated.")))

        assertThat(messages).containsExactly(PurchasesErrorCode.TestStoreSimulatedPurchaseError.description)
    }

    @Test
    fun `the copy never shows the developer's reason`() {
        present(params(error = PurchasesError(PurchasesErrorCode.StoreProblemError, "raw store detail")))

        assertThat(messages.single()).doesNotContain("raw store detail")
        assertThat(messages.single()).isNotEqualTo(PurchasesErrorCode.StoreProblemError.description)
    }

    @Test
    fun `the copy follows the preferred UI locale override`() {
        localeOverride = "es"

        present(params(kind = CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN))

        assertThat(messages).containsExactly(string(R.string.revenuecatui_checkpoint_error_load, Locale("es")))
        assertThat(messages.single()).isNotEqualTo(string(R.string.revenuecatui_checkpoint_error_load))
        assertThat(resourceContexts.single().resources.configuration.locales[0]).isEqualTo(Locale("es"))
    }

    @Test
    fun `without an override the copy and resources are the activity's`() {
        present(params(kind = CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN))

        assertThat(messages).containsExactly(string(R.string.revenuecatui_checkpoint_error_load))
        assertThat(resourceContexts.single()).isSameAs(controller.get())
    }

    @Test
    fun `presenting without a started activity throws and shows nothing`() {
        every { mockPurchases.currentActivity } returns null
        val dialogsShown = ShadowDialog.getShownDialogs().size

        assertThatThrownBy { present() }
            .isInstanceOf(PurchasesException::class.java)
            .matches { (it as PurchasesException).error.code == PurchasesErrorCode.ConfigurationError }

        assertThat(ShadowDialog.getShownDialogs()).hasSize(dialogsShown)
        assertThat(completions).isZero
    }

    @Test
    fun `acknowledging the error completes and takes the dialog down`() {
        present()

        acknowledge!!()

        assertThat(completions).isEqualTo(1)
        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
    }

    @Test
    fun `cancelling the host window acknowledges the error instead of leaving it on screen`() {
        present()

        ShadowDialog.getLatestDialog().cancel()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(completions).isEqualTo(1)
        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
    }

    @Test
    fun `only the first acknowledgement counts`() {
        present()

        acknowledge!!()
        acknowledge!!()

        assertThat(completions).isEqualTo(1)
    }

    @Test
    fun `a configuration change shows the dialog again over the recreated activity`() {
        present()
        val firstDialog = ShadowDialog.getLatestDialog()

        controller.recreate()

        val secondDialog = ShadowDialog.getLatestDialog()
        assertThat(secondDialog).isNotSameAs(firstDialog)
        assertThat(firstDialog.isShowing).isFalse
        assertThat(secondDialog.isShowing).isTrue
        assertThat(completions).isZero
        acknowledge!!()
        assertThat(completions).isEqualTo(1)
    }

    @Test
    fun `the host activity finishing completes`() {
        present()

        controller.get().finish()
        controller.pause().stop().destroy()

        assertThat(completions).isEqualTo(1)
        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
    }

    @Test
    fun `a second error replaces the first, which completes`() {
        present()
        val firstDialog = ShadowDialog.getLatestDialog()
        var secondCompletions = 0

        presenter.present(
            params(kind = CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN),
            ErrorPresenter.Completion { secondCompletions++ },
        )

        assertThat(completions).isEqualTo(1)
        assertThat(firstDialog.isShowing).isFalse
        assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue
        acknowledge!!()
        assertThat(secondCompletions).isEqualTo(1)
        assertThat(completions).isEqualTo(1)
    }

    @Test
    fun `no dialog is shown on activities started after the presentation finished`() {
        present()
        acknowledge!!()
        val dialogsShown = ShadowDialog.getShownDialogs().size

        controller.recreate()

        assertThat(ShadowDialog.getShownDialogs()).hasSize(dialogsShown)
    }

    private fun present(params: ErrorPresenter.Params = params()) = presenter.present(params, completion)

    private fun string(id: Int, locale: Locale? = null): String {
        val activity = controller.get()
        if (locale == null) return activity.getString(id)
        val configuration = Configuration(activity.resources.configuration).apply { setLocale(locale) }
        return activity.createConfigurationContext(configuration).getString(id)
    }

    private fun params(
        kind: CheckpointFailureKind = CheckpointFailureKind.FLOW_ACTION_FAILED,
        error: PurchasesError = PurchasesError(PurchasesErrorCode.StoreProblemError, "boom"),
    ) = ErrorPresenter.Params(error, "test_checkpoint", emptyMap(), kind)
}
