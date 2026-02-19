package com.sara.voiceassistant.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import com.sara.voiceassistant.R
import com.sara.voiceassistant.databinding.ActivitySettingsBinding

/**
 * Settings screen for configuring Sara's behavior.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Sara Settings"

        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.settings_container, SettingsFragment())
                .commit()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    /**
     * Settings preferences fragment.
     */
    class SettingsFragment : PreferenceFragmentCompat() {

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            // Speech rate - update label dynamically
            findPreference<SeekBarPreference>("speech_rate")?.apply {
                summary = "Current: ${value / 10.0f}x speed"
                setOnPreferenceChangeListener { _, newValue ->
                    val rate = (newValue as Int) / 10.0f
                    summary = "Current: ${rate}x speed"
                    true
                }
            }

            // Speech pitch - update label dynamically
            findPreference<SeekBarPreference>("speech_pitch")?.apply {
                summary = "Current: ${value / 10.0f}"
                setOnPreferenceChangeListener { _, newValue ->
                    val pitch = (newValue as Int) / 10.0f
                    summary = "Current: $pitch"
                    true
                }
            }

            // Wake word info
            findPreference<EditTextPreference>("wake_word")?.apply {
                summary = text ?: "hey sara"
                setOnPreferenceChangeListener { _, newValue ->
                    summary = newValue as String
                    true
                }
            }

            // Weather city
            findPreference<EditTextPreference>("weather_city")?.apply {
                summary = text ?: "Delhi"
                setOnPreferenceChangeListener { _, newValue ->
                    summary = newValue as String
                    true
                }
            }
        }
    }
}
