package com.revenuecat.paywallstester.ui.screens.checkpoints

import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ErrorPresenter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Parks each error the SDK asks this app to present in [request] so the screen can draw its own dialog; the dialog
 * reports how the flow goes on through [Request.finish].
 */
@OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)
class AppErrorPresenter : ErrorPresenter {

    inner class Request(
        val params: ErrorPresenter.Params,
        private val completion: ErrorPresenter.Completion,
    ) {
        fun finish() {
            _request.value = null
            completion.complete()
        }
    }

    private val _request = MutableStateFlow<Request?>(null)
    val request: StateFlow<Request?> = _request.asStateFlow()

    override fun present(params: ErrorPresenter.Params, completion: ErrorPresenter.Completion) {
        _request.value = Request(params, completion)
    }
}
