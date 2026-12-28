@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.checkpoints.CheckpointIdentifierValidator
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CheckpointIdentifierValidatorTest {

    @Test
    fun `valid checkpoint identifiers pass validation`() {
        val validIdentifiers = listOf(
            "a",
            "Z",
            "checkout",
            "checkout_123",
            "checkout-complete",
            "A-1_b",
            "1checkout",
            "_checkout",
            "-checkout",
            " \tchec\u212Aout\n",
        )

        validIdentifiers.forEach { identifier ->
            val normalized = CheckpointIdentifierValidator.normalize(identifier)
            assertThat(CheckpointIdentifierValidator.isValid(normalized))
                .describedAs("Expected '%s' to be valid", identifier)
                .isTrue()
        }
    }

    @Test
    fun `checkpoint identifier with 255 characters passes validation`() {
        val identifier = " " + "1".repeat(255) + " "
        val normalized = CheckpointIdentifierValidator.normalize(identifier)

        assertThat(CheckpointIdentifierValidator.isValid(normalized)).isTrue()
    }

    @Test
    fun `checkpoint identifier longer than 255 characters fails validation`() {
        val identifier = " " + "1".repeat(256) + " "
        val normalized = CheckpointIdentifierValidator.normalize(identifier)

        assertThat(CheckpointIdentifierValidator.isValid(normalized)).isFalse()
    }

    @Test
    fun `invalid checkpoint identifiers fail validation`() {
        val invalidIdentifiers = listOf(
            "",
            " \t\n",
            "check out",
            "check\nout",
            "check.out",
            "chéckout",
            "\u200Bcheckout",
            "checkout😀",
        )

        invalidIdentifiers.forEach { identifier ->
            val normalized = CheckpointIdentifierValidator.normalize(identifier)
            assertThat(CheckpointIdentifierValidator.isValid(normalized))
                .describedAs("Expected '%s' to be invalid", identifier)
                .isFalse()
        }
    }
}
