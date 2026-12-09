package com.revenuecat.purchases.common

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.isStoreError

/**
 * Whether debug logs are enabled
 */
internal val LogLevel.debugLogsEnabled: Boolean
    get() = this <= LogLevel.DEBUG

internal fun LogLevel.Companion.debugLogsEnabled(enabled: Boolean): LogLevel {
    return if (enabled) {
        LogLevel.DEBUG
    } else {
        LogLevel.INFO
    }
}

internal inline fun verboseLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.VERBOSE, currentLogHandler::v, messageBuilder)
}

internal inline fun debugLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.DEBUG, currentLogHandler::d, messageBuilder)
}

internal inline fun infoLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.INFO, currentLogHandler::i, messageBuilder)
}

internal inline fun warnLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.WARN, currentLogHandler::w, messageBuilder)
}

internal inline fun errorLog(throwable: Throwable? = null, messageBuilder: () -> String) {
    currentLogHandler.e("$PURCHASES_LOG_TAG - ${LogLevel.ERROR.name}", messageBuilder(), throwable)
}

@OptIn(InternalRevenueCatAPI::class)
private inline fun logIfEnabled(
    level: LogLevel,
    logger: (tag: String, message: String) -> Unit,
    messageBuilder: () -> String,
) {
    if (Config.logLevel <= level) {
        logger("$PURCHASES_LOG_TAG - ${level.name}", messageBuilder())
    }
}

private const val PURCHASES_LOG_TAG: String = "[Purchases]"

@OptIn(InternalRevenueCatAPI::class)
internal fun errorLog(error: PurchasesError) {
    log(if (error.code.isStoreError) LogIntent.GOOGLE_ERROR else LogIntent.RC_ERROR) { error.toString() }
}
