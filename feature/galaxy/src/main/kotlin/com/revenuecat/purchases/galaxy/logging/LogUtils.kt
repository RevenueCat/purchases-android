package com.revenuecat.purchases.galaxy.logging

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.common.Config
import com.revenuecat.purchases.isStoreError

/**
 * Whether debug logs are enabled
 */
internal val LogLevel.debugLogsEnabled: Boolean
    get() = this <= LogLevel.DEBUG

@JvmSynthetic
internal fun LogLevel.Companion.debugLogsEnabled(enabled: Boolean): LogLevel {
    return if (enabled) {
        LogLevel.DEBUG
    } else {
        LogLevel.INFO
    }
}

@JvmSynthetic
internal inline fun verboseLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.VERBOSE, currentLogHandler::v, messageBuilder)
}

@JvmSynthetic
internal inline fun debugLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.DEBUG, currentLogHandler::d, messageBuilder)
}

@JvmSynthetic
internal inline fun infoLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.INFO, currentLogHandler::i, messageBuilder)
}

@JvmSynthetic
internal inline fun warnLog(messageBuilder: () -> String) {
    logIfEnabled(LogLevel.WARN, currentLogHandler::w, messageBuilder)
}

@JvmSynthetic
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
@JvmSynthetic
internal fun errorLog(error: PurchasesError) {
    log(if (error.code.isStoreError) LogIntent.GOOGLE_ERROR else LogIntent.RC_ERROR) { error.toString() }
}
