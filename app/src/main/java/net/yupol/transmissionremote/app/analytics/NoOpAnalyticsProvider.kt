package net.yupol.transmissionremote.app.analytics

import javax.inject.Inject

/**
 * Analytics are disabled in this fork: nothing is collected or sent anywhere.
 */
class NoOpAnalyticsProvider @Inject constructor() : AnalyticsProvider {
    override fun logEvent(name: String, vararg params: Pair<String, Any?>) {}

    override fun setUserProperty(name: String, value: String?) {}
}
