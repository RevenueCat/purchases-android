package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesService
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.util.ServiceLoader

@OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
class StandardCheckpointCoordinatorTest {

    @Test
    fun `coordinator is discoverable without a RevenueCatUI call`() {
        val services = ServiceLoader.load(PurchasesService::class.java, PurchasesService::class.java.classLoader)
        assertThat(services.toList().filterIsInstance<StandardCheckpointCoordinator>()).hasSize(1)
    }

    @Test
    fun `resolves each emitted foreground token once and stops after close`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val foregrounds = MutableSharedFlow<Long>(replay = 1)
        val purchases = mockk<Purchases> {
            every { appUserID } returns "user-a"
            every { internalCheckpointForegrounds } returns foregrounds
            every { internalIsCheckpointSessionStart(any()) } returns false
            every { internalIsCheckpointSessionStart(1) } returns true
            coEvery { internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a") } returns
                CheckpointResolution.NoAction(
                    CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT,
                    traceId = "session-trace",
                )
            every { internalCpManagerSlot } returns CheckpointsManager()
            coEvery { internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, any(), any(), "user-a") } returns
                CheckpointResolution.NoAction(
                    CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT,
                    traceId = "invocation-trace",
                )
        }
        val coordinator = StandardCheckpointCoordinator()
        try {
            foregrounds.emit(1)
            coordinator.initialize(purchases)
            runCurrent()
            foregrounds.emit(2)
            runCurrent()
            coordinator.close(purchases)
            foregrounds.emit(3)
            runCurrent()

            coVerify(exactly = 1) { purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, any(), "user-a") }
            coVerify(exactly = 1) { purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 2, any(), "user-a") }
            coVerify(exactly = 0) { purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 3, any(), "user-a") }
            coVerify(exactly = 1) { purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a") }
            coVerify(exactly = 0) { purchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 2, any(), "user-a") }
            verify(exactly = 0) { purchases.getCustomerInfo(any(), any()) }
        } finally {
            coordinator.close(purchases)
            Dispatchers.resetMain()
        }
    }
}
