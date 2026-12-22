package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class ExitOfferDismissalHandoffTest {
    @Test
    fun `completion consumes the staged dismissal once and preserves the presentation decision`() {
        val presentationDecisions = mutableListOf<Boolean>()
        val handoff = ExitOfferDismissalHandoff()
        handoff.stage { presentationDecisions += it }
        handoff.stage { error("A second dismissal cannot replace the originating dismissal") }

        val completion = handoff.takeCompletion()
        assertThat(presentationDecisions).isEmpty()
        completion(false)
        completion(true)
        handoff.complete()

        assertThat(presentationDecisions).containsExactly(false)
    }
}
