package com.revenuecat.purchases.common

import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal class CurrentThreadExecutorService(
    private val callerRunsPolicy: CallerRunsPolicy = CallerRunsPolicy()
) : ThreadPoolExecutor(
    0,
    1,
    0L,
    TimeUnit.SECONDS,
    SynchronousQueue(),
    callerRunsPolicy
) {

    var executeCalled = false

    override fun execute(command: Runnable?) {
        executeCalled = true
        callerRunsPolicy.rejectedExecution(command, this)
    }
}
