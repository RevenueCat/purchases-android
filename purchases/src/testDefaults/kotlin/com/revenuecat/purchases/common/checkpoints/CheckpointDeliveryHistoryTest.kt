@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import android.database.SQLException
import androidx.test.core.app.ApplicationProvider
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.rules.EventCountMode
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

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CheckpointDeliveryHistoryTest {
    private val clock = object : DateProvider {
        override val now = Date(1_000_000)
    }

    @Test
    fun `interrupted identity switch and stale confirmations cannot restore prior history`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("history-test", Context.MODE_PRIVATE)
        val project = "../project/a"
        val cache = DeviceCache(prefs, project)
        val first = CheckpointDeliveryHistory(context, cache, clock, project)
        cache.cacheAppUserID("A")
        val originalGeneration = checkNotNull(cache.checkpointIdentity)
        val staleSource = first.sourceAt(clock.now)
        first.record(originalGeneration, "rule")
        withContext(CheckpointDeliveryHistory.io) {
            assertThat(staleSource.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
            // Enqueue a confirmation, then switch twice before the writer can run.
            first.record(originalGeneration, "late")
            cache.cacheAppUserID("B")
            cache.cacheAppUserID("A")
        }

        // Reopen before any access has reconciled SQLite with the new generation.
        val reopenedCache = DeviceCache(prefs, project)
        reopenedCache.cacheAppUserID("A")
        val current = checkNotNull(reopenedCache.checkpointIdentity)
        assertThat(current).isNotEqualTo(originalGeneration)
        val stores = mutableListOf<CheckpointRuleDeliveryStore>()
        val reopened = CheckpointDeliveryHistory(context, reopenedCache, clock, project) { app, name ->
            CheckpointRuleDeliveryStore(app, name).also(stores::add)
        }
        val connection = withContext(CheckpointDeliveryHistory.io) {
            val source = reopened.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isZero()
            assertThat(source.countRuleDeliveries("late", EventCountMode.Ever)).isZero()
            stores.single().readableDatabase
        }
        reopened.record(current, "rule")
        withContext(CheckpointDeliveryHistory.io) {
            assertThatThrownBy { staleSource.countRuleDeliveries("rule", EventCountMode.Ever) }
                .isInstanceOf(IllegalStateException::class.java)
            first.record(originalGeneration, "rule")
            first.close()
        }
        withContext(CheckpointDeliveryHistory.io) {
            assertThat(reopened.sourceAt(clock.now).countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
            assertThat(connection.isOpen).isTrue()
            assertThat(stores.single().readableDatabase).isSameAs(connection)
            val files = CheckpointRuleDeliveryStore.directory(context).list().orEmpty().filter { it.endsWith(".db") }
            assertThat(files.single()).matches("revenuecat_checkpoint_[0-9a-f]{64}\\.db")
        }
        reopened.close()
        withContext(CheckpointDeliveryHistory.io) { assertThat(connection.isOpen).isFalse() }
    }

    @Test
    fun `changing one project leaves another history intact`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("projects", Context.MODE_PRIVATE)
        val firstCache = DeviceCache(prefs, "first")
        val secondCache = DeviceCache(prefs, "second")
        firstCache.cacheAppUserID("A")
        secondCache.cacheAppUserID("A")
        val first = CheckpointDeliveryHistory(context, firstCache, clock, "first")
        val second = CheckpointDeliveryHistory(context, secondCache, clock, "second")
        second.record(checkNotNull(secondCache.checkpointIdentity), "rule")
        firstCache.cacheAppUserID("B")
        withContext(CheckpointDeliveryHistory.io) {
            assertThat(first.sourceAt(clock.now).countRuleDeliveries("rule", EventCountMode.Ever)).isZero()
            assertThat(second.sourceAt(clock.now).countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
        }
        first.close()
        second.close()
        withContext(CheckpointDeliveryHistory.io) { /* Drain close. */ }
    }

    @Test
    fun `period session and ever counts use the confirmed app session scope`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("scoped-history", Context.MODE_PRIVATE)
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        val identity = checkNotNull(cache.checkpointIdentity)
        val firstSession = CheckpointDeliveryHistory(
            context = context,
            cache = cache,
            clock = clock,
            projectKey = "project",
            appSessionId = "session-a",
        )
        firstSession.record(identity, "rule")
        withContext(CheckpointDeliveryHistory.io) {
            val source = firstSession.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Period(60))).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Session)).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
        }
        firstSession.close()
        withContext(CheckpointDeliveryHistory.io) { /* Finish closing the first app session. */ }

        val reopenedCache = DeviceCache(prefs, "project")
        reopenedCache.cacheAppUserID("A")
        assertThat(reopenedCache.checkpointIdentity).isEqualTo(identity)
        val secondSession = CheckpointDeliveryHistory(
            context = context,
            cache = reopenedCache,
            clock = clock,
            projectKey = "project",
            appSessionId = "session-b",
        )
        withContext(CheckpointDeliveryHistory.io) {
            val source = secondSession.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Period(60))).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Session)).isZero()
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(1)
            secondSession.record(identity, "rule")
        }
        withContext(CheckpointDeliveryHistory.io) {
            val source = secondSession.sourceAt(clock.now)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Session)).isEqualTo(1)
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Ever)).isEqualTo(2)
        }
        secondSession.close()
        withContext(CheckpointDeliveryHistory.io) { /* Drain close before the sandbox is torn down. */ }
    }

    @Test
    fun `can retry an unavailable database path`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("store-retry", Context.MODE_PRIVATE)
        val cache = DeviceCache(prefs, "project")
        cache.cacheAppUserID("A")
        lateinit var blockedPath: File
        val history = CheckpointDeliveryHistory(context, cache, clock, "project") { app, name ->
            blockedPath = File(CheckpointRuleDeliveryStore.directory(app), name)
            blockedPath.mkdirs()
            File(blockedPath, "blocker").writeText("occupied")
            CheckpointRuleDeliveryStore(app, name)
        }
        withContext(CheckpointDeliveryHistory.io) {
            val source = history.sourceAt(clock.now)
            assertThatThrownBy {
                source.countRuleDeliveries("rule", EventCountMode.Period(60))
            }.isInstanceOf(SQLException::class.java)
            assertThat(blockedPath.deleteRecursively()).isTrue()
            assertThat(source.countRuleDeliveries("rule", EventCountMode.Period(60))).isZero()
        }
        history.close()
        withContext(CheckpointDeliveryHistory.io) { /* Drain close before the sandbox is torn down. */ }
    }
}
