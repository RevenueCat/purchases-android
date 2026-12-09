package com.revenuecat.purchases.common.checkpoints

import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.identity.IdentityManager
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class CheckpointDeliveriesTest {

    @Test
    fun `the App User ID reader waits for an identity switch to write the next ID`() {
        val identityManager = mockk<IdentityManager>()
        var cachedAppUserID: String? = "user"
        val cache = mockk<DeviceCache> { every { getCachedAppUserID() } answers { cachedAppUserID } }
        val read = CheckpointDeliveries.currentAppUserID(identityManager, cache)
        val switching = CountDownLatch(1)
        val finishSwitch = CountDownLatch(1)

        // Same shape as a same-user IAM sign-in: clear the ID, then write it back, under IdentityManager's lock.
        val switch = Thread {
            synchronized(identityManager) {
                cachedAppUserID = null
                switching.countDown()
                finishSwitch.await()
                cachedAppUserID = "user"
            }
        }.apply { start() }
        switching.await()

        val reader = CompletableFuture.supplyAsync { read() }
        val readDuringSwitch = runCatching { reader.get(200, TimeUnit.MILLISECONDS) }
        assertThat(readDuringSwitch.exceptionOrNull()).isInstanceOf(TimeoutException::class.java)

        finishSwitch.countDown()
        switch.join()
        assertThat(reader.get(5, TimeUnit.SECONDS)).isEqualTo("user")
    }
}
