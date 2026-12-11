package net.yupol.transmissionremote.app.webdav

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import net.yupol.transmissionremote.app.R
import net.yupol.transmissionremote.app.TransmissionRemote
import net.yupol.transmissionremote.app.preferences.WebDavPreferencesActivity

/**
 * Opens a finished file of a torrent in an external video player, through the WebDAV address
 * of the server that holds the file.
 */
object WebDavPlayer {

    /**
     * @param downloadDir download folder of the torrent, as reported by Transmission
     * @param filePath path of the file relative to [downloadDir], as reported by Transmission
     */
    @JvmStatic
    fun play(context: Context, downloadDir: String?, filePath: String, fileName: String) {
        val server = TransmissionRemote.getApplication(context).getActiveServer()
        val settings = WebDavSettings(context).resolve(server)
        if (!settings.isConfigured) {
            Toast.makeText(context, R.string.webdav_not_configured, Toast.LENGTH_LONG).show()
            context.startActivity(Intent(context, WebDavPreferencesActivity::class.java))
            return
        }

        val uri = buildUri(settings, downloadDir.orEmpty(), filePath)
        if (uri == null) {
            Toast.makeText(context, R.string.webdav_invalid_address, Toast.LENGTH_LONG).show()
            return
        }

        launchPlayer(context, uri, fileName)
    }

    /** Plays a file picked in the WebDAV browser (full address, credentials added here). */
    @JvmStatic
    fun playUrl(context: Context, url: String, fileName: String) {
        val settings = WebDavSettings(context).resolve(TransmissionRemote.getApplication(context).getActiveServer())
        val base = Uri.parse(url)
        val scheme = base.scheme
        val authority = base.encodedAuthority?.substringAfterLast('@')
        if (scheme == null || authority.isNullOrBlank()) {
            Toast.makeText(context, R.string.webdav_invalid_address, Toast.LENGTH_LONG).show()
            return
        }
        val uri = Uri.parse("$scheme://${userInfo(settings)}$authority${base.encodedPath.orEmpty()}")
        launchPlayer(context, uri, fileName)
    }

    private fun launchPlayer(context: Context, uri: Uri, fileName: String) {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeTypeOf(fileName))
        try {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.webdav_play_with)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.webdav_no_player, Toast.LENGTH_LONG).show()
        }
    }

    private fun userInfo(settings: WebDavSettings.Resolved): String =
        settings.username.takeIf { it.isNotEmpty() }?.let { user ->
            val password = settings.password
            Uri.encode(user) + if (password.isNotEmpty()) ":" + Uri.encode(password) + "@" else "@"
        }.orEmpty()

    /**
     * Builds https://[user:password@]host/base/<webDavRoot>/<torrent folder>/<file>.
     * The part of the Transmission path that equals the server root is replaced by the WebDAV root.
     */
    internal fun buildUri(settings: WebDavSettings.Resolved, downloadDir: String, filePath: String): Uri? {
        val base = Uri.parse(settings.baseUrl.trimEnd('/'))
        val scheme = base.scheme ?: return null
        val host = base.encodedAuthority?.substringAfterLast('@') ?: return null
        if (host.isBlank()) return null

        val serverRoot = settings.serverRoot.trimEnd('/')
        val relativeDir = if (serverRoot.isNotEmpty() && downloadDir.startsWith(serverRoot)) {
            downloadDir.removePrefix(serverRoot)
        } else {
            downloadDir
        }

        val segments = (settings.webDavRoot + "/" + relativeDir + "/" + filePath)
            .split('/')
            .filter { it.isNotBlank() }
            .joinToString("/") { Uri.encode(it) }

        val basePath = base.encodedPath.orEmpty().trimEnd('/')
        return Uri.parse("$scheme://${userInfo(settings)}$host$basePath/$segments")
    }

    private fun mimeTypeOf(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "video/*"
    }
}
