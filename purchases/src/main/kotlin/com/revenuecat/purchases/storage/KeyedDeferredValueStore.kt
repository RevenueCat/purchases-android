package com.revenuecat.purchases.storage

import com.revenuecat.purchases.InternalRevenueCatAPI
import kotlinx.coroutines.Deferred

@InternalRevenueCatAPI
public class KeyedDeferredValueStore<H, T>(
    private val lock: Any = object {},
) {
    public val deferred: MutableMap<H, Deferred<T>> = mutableMapOf()

    public fun getOrPut(key: H, task: () -> Deferred<T>): Deferred<T> = synchronized(lock) {
        // Stored before the failure handler is added: a task that has already failed runs the handler right away,
        // and it must find the task to remove it.
        deferred.get(key) ?: task().also {
            deferred.put(key, it)
            forgetOnFailure(key, it)
        }
    }

    private fun forgetOnFailure(key: H, task: Deferred<T>) {
        task.invokeOnCompletion { exception ->
            exception?.run {
                synchronized(lock) {
                    deferred.remove(key)
                }
            }
        }
    }
}
