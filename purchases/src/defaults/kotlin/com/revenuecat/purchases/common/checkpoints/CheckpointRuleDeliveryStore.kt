package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.IOException

private object DeliverySql {
    val addAppSessionId by lazy { load("add_app_session_id") }
    val createTable by lazy { load("create_events") }
    val createIndex by lazy { load("create_events_index") }
    val createSessionIndex by lazy { load("create_events_session_index") }
    val recordDelivery by lazy { load("record_rule_delivery") }
    val recordEvent by lazy { load("record_event") }
    val countInWindow by lazy { load("count_rule_deliveries") }
    val countInSession by lazy { load("count_rule_deliveries_in_session") }
    val countEver by lazy { load("count_rule_deliveries_ever") }

    private fun load(name: String): String {
        val path = "/checkpoints/sql/$name.sql"
        val stream = javaClass.getResourceAsStream(path)
            ?: throw SQLiteException("Missing checkpoint SQL resource $path")
        return try {
            stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            throw SQLiteException("Could not read checkpoint SQL resource $path", e)
        }
    }
}

internal class CheckpointRuleDeliveryStore(context: Context, databaseName: String) :
    SQLiteOpenHelper(context.applicationContext, File(directory(context), databaseName).absolutePath, null, 2) {

    internal companion object {
        fun directory(context: Context) = File(context.applicationContext.noBackupFilesDir, "RevenueCat")
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(DeliverySql.createTable)
        db.execSQL(DeliverySql.createIndex)
        db.execSQL(DeliverySql.createSessionIndex)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 1 && newVersion == 2) {
            db.execSQL(DeliverySql.addAppSessionId)
            db.execSQL(DeliverySql.createSessionIndex)
        } else {
            error("Missing checkpoint delivery database migration from $oldVersion to $newVersion")
        }
    }

    fun recordDelivery(ruleId: String, timestampMillis: Long, appSessionId: String) {
        writableDatabase.execSQL(DeliverySql.recordDelivery, arrayOf<Any>(ruleId, timestampMillis, appSessionId))
    }

    fun recordEvent(eventType: String, name: String, timestampMillis: Long, properties: JsonObject?) {
        writableDatabase.execSQL(
            DeliverySql.recordEvent,
            arrayOf<Any?>(eventType, name, timestampMillis, properties?.toString()),
        )
    }

    fun countDeliveriesInWindow(ruleId: String, cutoffMillis: Long, evaluationMillis: Long): Long =
        DatabaseUtils.longForQuery(
            readableDatabase,
            DeliverySql.countInWindow,
            arrayOf(ruleId, cutoffMillis.toString(), evaluationMillis.toString()),
        )

    fun countDeliveriesInSession(ruleId: String, appSessionId: String, evaluationMillis: Long): Long =
        DatabaseUtils.longForQuery(
            readableDatabase,
            DeliverySql.countInSession,
            arrayOf(ruleId, appSessionId, evaluationMillis.toString()),
        )

    fun countDeliveriesEver(ruleId: String, evaluationMillis: Long): Long =
        DatabaseUtils.longForQuery(
            readableDatabase,
            DeliverySql.countEver,
            arrayOf(ruleId, evaluationMillis.toString()),
        )
}
