package net.yupol.transmissionremote.app.logging

import android.util.Log
import javax.inject.Inject

class Logger @Inject constructor() {
    fun log(message: String) {
        Log.d(TAG, message)
    }

    fun log(throwable: Throwable) {
        Log.e(TAG, null, throwable)
    }

    companion object {
        private const val TAG = "Logger"
    }
}
