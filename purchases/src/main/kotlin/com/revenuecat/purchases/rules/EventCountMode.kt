package com.revenuecat.purchases.rules

internal sealed class EventCountMode {
    data class Period(val windowSeconds: Long) : EventCountMode()

    data object Session : EventCountMode()

    data object Ever : EventCountMode()
}
