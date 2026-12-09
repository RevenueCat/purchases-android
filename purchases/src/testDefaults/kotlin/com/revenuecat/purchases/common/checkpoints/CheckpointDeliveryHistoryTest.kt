@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import android.database.SQLException
import androidx.test.core.app.ApplicationProvider
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.models.Checksum
import com.revenuecat.purchases.rules.EventCountMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode
import java.io.File
import java.util.Date
import java.util.concurrent.CountDownLatch

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CheckpointDeliveryHistoryTest {
    private val clock = object : DateProvider {
        override val now = Date(1_000_000)
    }
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("history-test", Context.MODE_PRIVATE)

    private suspend fun CheckpointDeliveryHistory.count(rule: String = "rule") =
        withContext(CheckpointDeliveries.io) { sourceAt(clock.now).countRuleDeliveries(rule, EventCountMode.Ever) }

    private suspend fun CheckpointDeliveryHistory.closeAndDrain() {
        close()
        withContext(CheckpointDeliveries.io) { /* Drain close before the sandbox is torn down. */ }
    }

    @Test
    fun `a delivery confirmed after the App User ID changed is not recorded`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        withContext(CheckpointDeliveries.io) {
            // Queue the write, then switch users before the writer runs.
            history.record("A", "rule")
            cache.cacheAppUserID("B")
        }
        history.record("A", "rule")

        assertThat(history.count()).isZero()
        cache.cacheAppUserID("A")
        assertThat(history.count()).isZero()
        history.closeAndDrain()
    }

    @Test
    fun `a delivery confirmed before close is recorded even if its write runs after close`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        withContext(CheckpointDeliveries.io) {
            // Queue the write, then close before the writer runs.
            history.record("A", "rule")
            history.close()
        }

        val reopened = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        assertThat(reopened.count()).isEqualTo(1)
        reopened.closeAndDrain()
    }

    @Test
    fun `recording does not wait for a history read in progress`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val opening = CountDownLatch(1)
        val finishOpening = CountDownLatch(1)
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock) { app, name ->
            opening.countDown()
            finishOpening.await()
            CheckpointRuleDeliveryStore(app, name)
        }
        val read = async(Dispatchers.IO) { history.count() }
        opening.await()

        // Confirming a presentation runs on the main thread: it must not wait for the read's SQLite work.
        val recorder = Thread { history.record("A", "rule") }.apply { start() }
        try {
            recorder.join(1_000)
            assertThat(recorder.isAlive).isFalse()
        } finally {
            finishOpening.countDown()
        }
        assertThat(read.await()).isZero()
        assertThat(history.count()).isEqualTo(1)
        history.closeAndDrain()
    }

    @Test
    fun `a new user starts with zero counts and switching back starts at zero too`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        history.record("A", "rule")
        assertThat(history.count()).isEqualTo(1)

        cache.cacheAppUserID("B")
        assertThat(history.count()).isZero()
        history.record("B", "rule")
        assertThat(history.count()).isEqualTo(1)

        cache.cacheAppUserID("A")
        assertThat(history.count()).isZero()
        history.closeAndDrain()
    }

    @Test
    fun `a read for a user who is no longer current fails`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        val source = history.sourceAt(clock.now)
        cache.cacheAppUserID("B")

        withContext(CheckpointDeliveries.io) {
            assertThatThrownBy { source.countRuleDeliveries("rule", EventCountMode.Ever) }
                .isInstanceOf(IllegalStateException::class.java)
        }
        history.closeAndDrain()
    }

    @Test
    fun `the same user keeps its counts across a reconfigure in a file named by a hash`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("raw-app-user-id")
        val first = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        first.record("raw-app-user-id", "rule")
        assertThat(first.count()).isEqualTo(1)
        first.closeAndDrain()

        val reconfigured = CheckpointDeliveryHistory(context, DeviceCache(prefs, "project")::getCachedAppUserID, clock)
        assertThat(reconfigured.count()).isEqualTo(1)
        reconfigured.closeAndDrain()

        val directory = CheckpointRuleDeliveryStore.directory(context)
        val name = Checksum.generate("raw-app-user-id".toByteArray(), Checksum.Algorithm.SHA256).value
        assertThat(directory.list().orEmpty().filter { it.endsWith(".db") }).containsExactly("$name.db")
        assertThat(File(directory, "$name.db").readText(Charsets.ISO_8859_1)).doesNotContain("raw-app-user-id")
    }

    @Test
    fun `opening one user's history deletes every other user's files`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock)
        history.record("A", "rule")
        assertThat(history.count()).isEqualTo(1)
        val directory = CheckpointRuleDeliveryStore.directory(context)
        File(directory, "leftover.db-journal").writeText("stale")

        cache.cacheAppUserID("B")
        assertThat(history.count()).isZero()

        val name = Checksum.generate("B".toByteArray(), Checksum.Algorithm.SHA256).value
        assertThat(directory.list().orEmpty()).allMatch { it.startsWith(name) }
        history.closeAndDrain()
    }

    @Test
    fun `switching to another API key keeps the count source working`() = runTest {
        val first = DeviceCache(prefs, "first-key")
        first.cacheAppUserID("A")
        val firstHistory = CheckpointDeliveryHistory(context, first::getCachedAppUserID, clock)
        firstHistory.record("A", "rule")
        assertThat(firstHistory.count()).isEqualTo(1)
        firstHistory.closeAndDrain()

        val second = DeviceCache(prefs, "second-key")
        second.cacheAppUserID("B")
        val secondHistory = CheckpointDeliveryHistory(context, second::getCachedAppUserID, clock)
        assertThat(secondHistory.count()).isZero()
        secondHistory.record("B", "rule")
        assertThat(secondHistory.count()).isEqualTo(1)
        secondHistory.closeAndDrain()
    }

    @Test
    fun `period session and ever counts use the confirmed app session scope`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val firstSession = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock, appSessionId = "session-a")
        firstSession.record("A", "rule")
        withContext(CheckpointDeliveries.io) {
            val source = firstSession.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Period(60))).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Session)).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
        }
        firstSession.closeAndDrain()

        val secondSession = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock, appSessionId = "session-b")
        withContext(CheckpointDeliveries.io) {
            val source = secondSession.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Period(60))).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Session)).isZero()
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
            secondSession.record("A", "rule")
        }
        withContext(CheckpointDeliveries.io) {
            val source = secondSession.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Session)).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(2)
        }
        secondSession.closeAndDrain()
    }

    @Test
    fun `can retry an unavailable database path`() = runTest {
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        lateinit var blockedPath: File
        val history = CheckpointDeliveryHistory(context, cache::getCachedAppUserID, clock) { app, name ->
            blockedPath = File(CheckpointRuleDeliveryStore.directory(app), name)
            blockedPath.mkdirs()
            File(blockedPath, "blocker").writeText("occupied")
            CheckpointRuleDeliveryStore(app, name)
        }
        withContext(CheckpointDeliveries.io) {
            val source = history.sourceAt(clock.now)
            assertThatThrownBy {
                source.countRuleDeliveries("rule", EventCountMode.Period(60))
            }.isInstanceOf(SQLException::class.java)
            assertThat(blockedPath.deleteRecursively()).isTrue()
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Period(60))).isZero()
        }
        history.closeAndDrain()
    }

    @Test
    fun `the defaults flavor ships the delivery history`() {
        val deliveries = createCheckpointDeliveries(context, DeviceCache(prefs, "project")::getCachedAppUserID, clock)
        assertThat(deliveries).isInstanceOf(CheckpointDeliveryHistory::class.java)
        deliveries?.close()
    }
}
