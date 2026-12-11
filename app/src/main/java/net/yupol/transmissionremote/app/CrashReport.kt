package net.yupol.transmissionremote.app

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Temporary diagnostic for this fork: remembers the last crash and shows its stack trace
 * the next time a screen is displayed, so that it can be copied and reported.
 */
object CrashReport {

    private const val FILE_NAME = "last_crash.txt"

    fun install(application: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val writer = StringWriter()
                throwable.printStackTrace(PrintWriter(writer))
                File(application.filesDir, FILE_NAME).writeText(writer.toString())
            } catch (ignored: Throwable) {
            }
            previous?.uncaughtException(thread, throwable)
        }

        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                showIfAny(activity)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    private fun showIfAny(activity: Activity) {
        if (activity !is androidx.appcompat.app.AppCompatActivity) return
        val file = File(activity.filesDir, FILE_NAME)
        if (!file.exists()) return
        val report = try {
            file.readText()
        } catch (e: Exception) {
            return
        }
        file.delete()

        val shown = report.take(3500)
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Plantage détecté")
            .setMessage(shown)
            .setPositiveButton("Copier") { _, _ ->
                val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("crash", report))
                Toast.makeText(activity, "Copié", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Fermer", null)
            .create()
        dialog.show()
        dialog.findViewById<TextView>(android.R.id.message)?.apply {
            setTextIsSelectable(true)
            textSize = 11f
        }
    }
}
