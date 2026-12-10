package net.yupol.transmissionremote.app.preferences

import android.os.Bundle
import android.text.InputType
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import net.yupol.transmissionremote.app.R
import net.yupol.transmissionremote.app.webdav.WebDavSettings

class WebDavPreferencesFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = WebDavSettings(requireContext())
        setPreferencesFromResource(R.xml.webdav_preferences, rootKey)

        findPreference<EditTextPreference>(WebDavSettings.KEY_PASSWORD)?.apply {
            setOnBindEditTextListener { editText ->
                editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            summaryProvider = Preference.SummaryProvider<EditTextPreference> { preference ->
                if (preference.text.isNullOrEmpty()) {
                    getString(R.string.webdav_not_set)
                } else {
                    "••••••••"
                }
            }
        }
    }
}
