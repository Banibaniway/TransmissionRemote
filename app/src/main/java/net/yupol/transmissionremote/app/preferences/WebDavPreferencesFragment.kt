package net.yupol.transmissionremote.app.preferences

import android.os.Bundle
import android.text.InputType
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import net.yupol.transmissionremote.app.R
import net.yupol.transmissionremote.app.TransmissionRemote
import net.yupol.transmissionremote.app.webdav.WebDavSettings

class WebDavPreferencesFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val settings = WebDavSettings(requireContext())
        preferenceManager.preferenceDataStore = settings
        setPreferencesFromResource(R.xml.webdav_preferences, rootKey)

        val server = TransmissionRemote.getApplication(requireContext()).getActiveServer()
        val defaults = settings.resolve(server)

        // Empty field: show the value that will be used instead
        fun showDefault(key: String, default: String) {
            findPreference<EditTextPreference>(key)?.summaryProvider =
                Preference.SummaryProvider<EditTextPreference> { preference ->
                    when {
                        !preference.text.isNullOrEmpty() -> preference.text
                        default.isNotEmpty() -> getString(R.string.webdav_default_value, default)
                        else -> getString(R.string.webdav_not_set)
                    }
                }
        }
        showDefault(WebDavSettings.KEY_BASE_URL, defaults.baseUrl)
        showDefault(WebDavSettings.KEY_USERNAME, defaults.username)
        showDefault(WebDavSettings.KEY_SERVER_ROOT, defaults.serverRoot)
        showDefault(WebDavSettings.KEY_WEBDAV_ROOT, defaults.webDavRoot)

        findPreference<EditTextPreference>(WebDavSettings.KEY_PASSWORD)?.apply {
            setOnBindEditTextListener { editText ->
                editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            summaryProvider = Preference.SummaryProvider<EditTextPreference> { preference ->
                when {
                    !preference.text.isNullOrEmpty() -> "••••••••"
                    defaults.password.isNotEmpty() -> getString(R.string.webdav_same_as_server)
                    else -> getString(R.string.webdav_not_set)
                }
            }
        }
    }
}
