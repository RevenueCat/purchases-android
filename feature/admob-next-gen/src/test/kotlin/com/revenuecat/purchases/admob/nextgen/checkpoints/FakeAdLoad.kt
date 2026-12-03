package com.revenuecat.purchases.admob.nextgen.checkpoints

/** Records one load request and lets a test answer it and drive the full-screen events afterwards. */
internal class FakeAdLoad<AdT> {

    var adUnitId: String? = null
    var placement: String? = null
    lateinit var events: FullScreenEvents
    private lateinit var onLoaded: (AdT) -> Unit
    private lateinit var onFailedToLoad: (String) -> Unit

    val requested: Boolean get() = adUnitId != null

    val load: LoadAd<AdT> = { adUnitId, placement, events, onLoaded, onFailedToLoad ->
        this.adUnitId = adUnitId
        this.placement = placement
        this.events = events
        this.onLoaded = onLoaded
        this.onFailedToLoad = onFailedToLoad
    }

    fun succeed(ad: AdT) = onLoaded(ad)

    fun fail(message: String) = onFailedToLoad(message)
}
