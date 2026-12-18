package com.revenuecat.purchases.backend_integration_tests

import com.revenuecat.purchases.ForceServerErrorStrategy
import com.revenuecat.purchases.common.HTTPResponseOriginalSource
import com.revenuecat.purchases.common.verification.SignatureVerificationMode
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.Test

internal class FallbackURLBackendIntegrationTest: BaseBackendIntegrationTest() {
    override fun apiKey() = Constants.apiKey
    override val forceServerErrorStrategy: ForceServerErrorStrategy? = ForceServerErrorStrategy.failExceptFallbackUrls

    @Test
    fun `can perform offerings backend request`() {
        ensureBlockFinishes { latch ->
            backend.getOfferings(
                appUserID = "test-user-id",
                appInBackground = false,
                onSuccess = { offeringsResponse, originalDataSource, _ ->
                    assertThat(offeringsResponse.getJSONArray("offerings").length()).isGreaterThan(0)
                    assertThat(originalDataSource).isEqualTo(HTTPResponseOriginalSource.FALLBACK)
                    latch.countDown()
                },
                onError = { purchasesError, _ ->
                    fail("Expected success. Got error: $purchasesError")
                }
            )
        }
        verify(exactly = 1) {
            // Verify we save the backend response in the shared preferences
            sharedPreferencesEditor.putString(
                "https://api-production.8-lives-cat.io/v1/offerings",
                any(),
            )
        }
        verify(exactly = 1) { sharedPreferencesEditor.apply() }
        assertSigningNotPerformed()
    }

    @Test
    fun `can perform verified offerings backend request`() {
        setupTest(SignatureVerificationMode.Enforced())
        ensureBlockFinishes { latch ->
            backend.getOfferings(
                appUserID = "test-user-id",
                appInBackground = false,
                onSuccess = { offeringsResponse, originalDataSource, _ ->
                    assertThat(offeringsResponse.getJSONArray("offerings").length()).isGreaterThan(0)
                    assertThat(originalDataSource).isEqualTo(HTTPResponseOriginalSource.FALLBACK)
                    latch.countDown()
                },
                onError = { error, _ ->
                    fail("Expected success. Got error: $error")
                }
            )
        }
        assertSigningPerformed()
    }
}
