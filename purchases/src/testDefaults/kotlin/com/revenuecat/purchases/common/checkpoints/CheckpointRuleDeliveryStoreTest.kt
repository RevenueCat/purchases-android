package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CheckpointRuleDeliveryStoreTest {

    @Test
    fun `upgrading an unscoped database discards unowned history on first scoped access`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (version in 1..2) {
            val file = File(CheckpointRuleDeliveryStore.directory(context), "upgrade-$version.db")
            file.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                val session = if (version == 2) ", app_session_id TEXT" else ""
                db.execSQL(
                    "CREATE TABLE events (event_type TEXT, name TEXT, timestamp_ms INTEGER, properties TEXT$session)",
                )
                db.execSQL("INSERT INTO events (event_type, name, timestamp_ms) VALUES ('rule_delivered', 'A', 100)")
                db.version = version
            }
            CheckpointRuleDeliveryStore(context, file.name).use { store ->
                assertThat(store.countDeliveriesEver("A", 100)).isEqualTo(1L)
                assertThat(store.forGeneration("user", { true }) { countDeliveriesEver("A", 100) }).isZero()
                store.forGeneration("user", { true }) { recordDelivery("A", 100, "session") }
                assertThat(store.countDeliveriesInSession("A", "session", 100)).isEqualTo(1L)
            }
        }
    }

    @Test
    fun `identity change during a transaction rolls back its record and reset`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CheckpointRuleDeliveryStore(context, "generation.db").use { store ->
            store.forGeneration("first", { true }) { recordDelivery("first-rule", 100, "session") }
            var current = "second"
            val result = store.forGeneration("second", { current == "second" }) {
                recordDelivery("second-rule", 100, "session")
                current = "third"
            }
            assertThat(result).isNull()
            assertThat(store.countDeliveriesEver("first-rule", 100)).isEqualTo(1L)
            assertThat(store.countDeliveriesEver("second-rule", 100)).isZero()
            assertThat(store.forGeneration("third", { true }) { countDeliveriesEver("first-rule", 100) }).isZero()
        }
    }

    @Test
    fun `failed generation switch rolls back both the reset and generation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CheckpointRuleDeliveryStore(context, "generation.db").use { store ->
            store.forGeneration("first", { true }) { recordDelivery("rule", 100, "session") }
            store.writableDatabase.execSQL(
                "CREATE TRIGGER fail_switch BEFORE INSERT ON history_generation " +
                    "BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
            )
            assertThatThrownBy {
                store.forGeneration("second", { true }) { recordDelivery("rule", 200, "session") }
            }.isInstanceOf(SQLiteException::class.java)
        }
        CheckpointRuleDeliveryStore(context, "generation.db").use { store ->
            assertThat(store.forGeneration("first", { true }) { countDeliveriesEver("rule", 200) }).isEqualTo(1L)
            store.writableDatabase.execSQL("DROP TRIGGER fail_switch")
            assertThat(store.forGeneration("second", { true }) { countDeliveriesEver("rule", 200) }).isZero()
        }
    }

    @Test
    fun `delivery counts match the portable fixture`() {
        // A follow-up PR will export this fixture so iOS can run the same cases against its store.
        val resource = requireNotNull(javaClass.getResourceAsStream("/checkpoints/delivery_count_cases.json"))
        val fixture = resource.bufferedReader().use { JSONObject(it.readText()) }
        val query = fixture.getJSONObject("query")
        val cases = fixture.getJSONArray("cases")
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val databaseName = CheckpointRuleDeliveryStore(context, "deliveries-test.db").use { store ->
                val deliveries = case.getJSONArray("deliveries")
                for (row in 0 until deliveries.length()) {
                    val delivery = deliveries.getJSONObject(row)
                    store.recordDelivery(delivery.getString("rule_id"), delivery.getLong("timestamp_ms"), "session")
                }
                assertThat(store.countDeliveriesInWindow(
                    query.getString("rule_id"),
                    query.getLong("from_ms"),
                    query.getLong("through_ms"),
                )).describedAs(case.getString("name")).isEqualTo(case.getLong("expected"))
                store.databaseName
            }
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun `reopened store counts only deliveries for the requested rule within the inclusive snapshot window`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expectedFile = File(context.noBackupFilesDir, "RevenueCat/deliveries-test.db")
        assertThat(expectedFile.parentFile).doesNotExist()
        CheckpointRuleDeliveryStore(context, "deliveries-test.db").use { store ->
            assertThat(File(store.writableDatabase.path).canonicalFile).isEqualTo(expectedFile.canonicalFile)
            assertThat(expectedFile.isFile).isTrue()
            store.recordDelivery("A", 699_999L, "session")
            store.recordDelivery("A", 700_000L, "session")
            store.recordDelivery("A", 850_000L, "session")
            store.recordDelivery("A", 1_000_000L, "session")
            store.recordDelivery("A", 1_001_000L, "session")
            store.recordDelivery("B", 850_000L, "session")
        }

        CheckpointRuleDeliveryStore(context, "deliveries-test.db").use { store ->
            assertThat(store.countDeliveriesInWindow("A", cutoffMillis = 700_000L, evaluationMillis = 1_000_000L))
                .isEqualTo(3L)
        }
    }

    @Test
    fun `two deliveries for the same rule at the same millisecond both count`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CheckpointRuleDeliveryStore(context, "deliveries-test.db").use { store ->
            repeat(2) { store.recordDelivery("A", 101L, "session") }

            assertThat(store.countDeliveriesInWindow("A", cutoffMillis = 101L, evaluationMillis = 101L)).isEqualTo(2L)
        }
    }

    @Test
    fun `deliveries have null properties and counts exclude other event types with the same name`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CheckpointRuleDeliveryStore(context, "deliveries-test.db").use { store ->
            store.recordDelivery("A", 101L, "session")
            store.readableDatabase.rawQuery(
                "SELECT properties FROM events WHERE event_type = 'rule_delivered' AND name = 'A'",
                null,
            ).use { cursor ->
                assertThat(cursor.moveToFirst()).isTrue()
                assertThat(cursor.isNull(0)).isTrue()
            }

            val properties = buildJsonObject {
                put("placement", "user's offer")
                put("page", 2)
            }
            store.recordEvent("paywall_viewed", "A", 101L, properties)
            store.readableDatabase.rawQuery(
                "SELECT timestamp_ms, properties FROM events WHERE event_type = ? AND name = ?",
                arrayOf("paywall_viewed", "A"),
            ).use { cursor ->
                assertThat(cursor.moveToFirst()).isTrue()
                assertThat(cursor.getLong(0)).isEqualTo(101L)
                assertThat(Json.parseToJsonElement(cursor.getString(1))).isEqualTo(properties)
            }
            assertThat(store.countDeliveriesInWindow("A", cutoffMillis = 100L, evaluationMillis = 101L)).isEqualTo(1L)
        }
    }
    @Test
    fun `session and ever counts use their scope and evaluation snapshot`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CheckpointRuleDeliveryStore(context, "deliveries-test.db").use { store ->
            store.recordDelivery("A", 100L, "first")
            store.recordDelivery("A", 200L, "second")
            store.recordDelivery("A", 300L, "first")
            store.recordDelivery("B", 200L, "first")

            assertThat(store.countDeliveriesInSession("A", "first", evaluationMillis = 250L)).isEqualTo(1L)
            assertThat(store.countDeliveriesInSession("A", "second", evaluationMillis = 250L)).isEqualTo(1L)
            assertThat(store.countDeliveriesEver("A", evaluationMillis = 250L)).isEqualTo(2L)
        }
    }
}
