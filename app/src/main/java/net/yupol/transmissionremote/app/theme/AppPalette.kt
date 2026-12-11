package net.yupol.transmissionremote.app.theme

import android.app.Activity
import android.app.Application
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import androidx.preference.PreferenceManager
import net.yupol.transmissionremote.app.R
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * Colour palettes (blue, green, orange, red) offered on top of the original look of the app.
 * A palette is a theme overlay applied to every activity; the day/night variant is picked by the
 * resource folders (values / values-night), so the night mode setting keeps working.
 */
object AppPalette {

    private const val KEY = "app_theme"
    private const val ORIGINAL = "original"

    private val applied = WeakHashMap<Activity, String>()
    private var current: WeakReference<Activity>? = null
    private lateinit var prefs: SharedPreferences

    // Kept in a field: SharedPreferences only holds listeners weakly
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY) current?.get()?.let { activity ->
            if (!activity.isFinishing) activity.recreate()
        }
    }

    private fun overlay(value: String): Int = when (value) {
        "blue" -> R.style.ThemeOverlay_Palette_Blue
        "green" -> R.style.ThemeOverlay_Palette_Green
        "orange" -> R.style.ThemeOverlay_Palette_Orange
        "red" -> R.style.ThemeOverlay_Palette_Red
        else -> 0
    }

    private fun selected(): String = prefs.getString(KEY, ORIGINAL) ?: ORIGINAL

    private fun apply(activity: Activity) {
        val value = selected()
        applied[activity] = value
        val style = overlay(value)
        if (style != 0) activity.theme.applyStyle(style, true)
    }

    fun install(application: Application) {
        prefs = PreferenceManager.getDefaultSharedPreferences(application)
        prefs.registerOnSharedPreferenceChangeListener(listener)

        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
                apply(activity)
            }

            // Applied again once the activity has set its own theme (splash screen replaces it)
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || overlay(selected()) != 0) apply(activity)
            }

            override fun onActivityResumed(activity: Activity) {
                current = WeakReference(activity)
                val appliedValue = applied[activity]
                if (appliedValue != null && appliedValue != selected() && !activity.isFinishing) {
                    activity.recreate()
                }
            }

            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                applied.remove(activity)
            }
        })
    }
}
