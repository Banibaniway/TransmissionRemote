package net.yupol.transmissionremote.app.webdav

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.preference.PreferenceDataStore
import net.yupol.transmissionremote.app.server.Server
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Settings of the "play with an external player" feature.
 *
 * Doubles as the [PreferenceDataStore] of the settings screen so that the password is never stored
 * in clear text: it is encrypted with an AES key that lives in the Android Keystore.
 */
class WebDavSettings(context: Context) : PreferenceDataStore() {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** WebDAV address of the account root, e.g. https://host/files/remote.php/dav/files/login */
    val baseUrl: String get() = read(KEY_BASE_URL)

    val username: String get() = read(KEY_USERNAME)

    val password: String get() = read(KEY_PASSWORD)

    /** Folder as seen by Transmission, e.g. /home/login (removed from the torrent path). */
    val serverRoot: String get() = read(KEY_SERVER_ROOT)

    /** Folder of the same place as seen over WebDAV, e.g. /Seedbox (put instead of serverRoot). */
    val webDavRoot: String get() = read(KEY_WEBDAV_ROOT)

    val isConfigured: Boolean get() = baseUrl.isNotBlank()

    /** Values really used: what the user typed, otherwise defaults taken from the Transmission server. */
    class Resolved(
        val baseUrl: String,
        val username: String,
        val password: String,
        val serverRoot: String,
        val webDavRoot: String
    ) {
        val isConfigured: Boolean get() = baseUrl.isNotBlank()
    }

    /**
     * Empty fields fall back on the active Transmission server: same login and password, WebDAV
     * address built from its host (Seedbox.fr layout) and the usual folders of such an account.
     */
    fun resolve(server: Server?): Resolved {
        val serverUser = if (server != null && server.isAuthenticationEnabled) server.userName.orEmpty() else ""
        val serverPassword = if (server != null && server.isAuthenticationEnabled) server.password.orEmpty() else ""
        val user = username.ifEmpty { serverUser }
        val pass = if (username.isEmpty()) password.ifEmpty { serverPassword } else password

        val host = server?.host.orEmpty().trim()
        val canGuess = baseUrl.isBlank() && host.isNotEmpty() && user.isNotEmpty()
        val base = baseUrl.ifBlank {
            if (canGuess) "https://$host/files/remote.php/dav/files/$user" else ""
        }
        val root = serverRoot.ifEmpty { if (canGuess) "/home/$user" else "" }
        val davRoot = webDavRoot.ifEmpty { if (canGuess) "/Seedbox" else "" }
        return Resolved(base, user, pass, root, davRoot)
    }

    private fun read(key: String): String = getString(key, "").orEmpty().trim()

    override fun putString(key: String, value: String?) {
        val stored = if (key == KEY_PASSWORD && !value.isNullOrEmpty()) encrypt(value) else value
        prefs.edit().putString(key, stored).apply()
    }

    override fun getString(key: String, defValue: String?): String? {
        val stored = prefs.getString(key, null) ?: return defValue
        return if (key == KEY_PASSWORD) decrypt(stored) ?: defValue else stored
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String? {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    private fun decrypt(stored: String): String? {
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, GCM_IV_LENGTH)
            val encrypted = bytes.copyOfRange(GCM_IV_LENGTH, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (e: Exception) {
            // Key lost (backup restored on another device, for instance): ask for the password again
            null
        }
    }

    companion object {
        const val KEY_BASE_URL = "webdav_base_url"
        const val KEY_USERNAME = "webdav_username"
        const val KEY_PASSWORD = "webdav_password"
        const val KEY_SERVER_ROOT = "webdav_server_root"
        const val KEY_WEBDAV_ROOT = "webdav_webdav_root"

        private const val PREFS_NAME = "webdav_settings"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "webdav_password_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
    }
}
