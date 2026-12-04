package com.rewardrail.offerwall

/**
 * What happens on the offerwall, on the main thread. Every method is optional.
 *
 * Rewards are not reported here: Rewardrail sends them to your server (the app's reward callback), which is the
 * only place a user's coins should be added. Refresh the user's balance from your server in [onOfferwallClosed].
 */
public interface OfferwallListener {
    /** The offers are on screen. */
    public fun onOfferwallShowed() {}

    /** The user closed the offerwall (close button or back). */
    public fun onOfferwallClosed() {}

    /** The user started an offer; the advertiser's app or store page opens next. */
    public fun onOfferStarted(offerId: String) {}

    /** The offerwall could not open. [RewardrailError.message] says why, in words you can log. */
    public fun onFailed(error: RewardrailError) {}
}

/** Init result: [Rewardrail.init] checks the setup at once and never blocks. */
public interface InitListener {
    public fun onInitSuccess() {}
    public fun onInitFailed(error: RewardrailError) {}
}
