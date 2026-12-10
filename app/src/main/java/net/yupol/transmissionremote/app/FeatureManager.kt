package net.yupol.transmissionremote.app

import javax.inject.Inject

/**
 * Feature switches. The original app read them from Firebase Remote Config;
 * this fork has no remote configuration, so they are fixed here.
 */
class FeatureManager @Inject constructor() {

    fun useOkHttp(): Boolean = true
}
