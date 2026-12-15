package com.revenuecat.purchases.utils

import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.CurrentThreadExecutorService
import java.util.concurrent.RejectedExecutionException

internal class SyncDispatcher : Dispatcher(CurrentThreadExecutorService(), MockHandlerFactory.createMockHandler()) {

    private var closed = false

    var calledDelay: Delay? = null

    override fun enqueue(command: Runnable, delay: Delay) {
        calledDelay = delay
        if (closed) {
            throw RejectedExecutionException()
        }
        command.run()
    }

    override fun close() {
        closed = true
    }

    override fun isClosed(): Boolean {
        return closed
    }
}
