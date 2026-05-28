package com.example.theotokos;

import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

public class SettingsFragment extends PreferenceFragmentCompat
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    public static final String PREF_FONT_SIZE = "font_size";
    private static final String PREF_LANGUAGE = "language";

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.setting, rootKey);

        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if (sharedPreferences != null) {
            sharedPreferences.registerOnSharedPreferenceChangeListener(this);
        }

        updateFontSizeSummary();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if (sharedPreferences != null) {
            sharedPreferences.registerOnSharedPreferenceChangeListener(this);
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (PREF_FONT_SIZE.equals(key)) {
            updateFontSizeSummary();
        } else if (PREF_LANGUAGE.equals(key)) {
            String lang = sharedPreferences.getString(key, "ar");
            LocaleHelper.setLocale(requireContext(), lang);
            if (getActivity() != null) {
                getActivity().recreate();
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if (sharedPreferences != null) {
            sharedPreferences.registerOnSharedPreferenceChangeListener(this);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if (sharedPreferences != null) {
            sharedPreferences.unregisterOnSharedPreferenceChangeListener(this);
        }
    }

    private void updateFontSizeSummary() {
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if (sharedPreferences != null) {
            int fontSize = getFontSize(sharedPreferences);
            Preference fontSizePreference = findPreference(PREF_FONT_SIZE);
            if (fontSizePreference != null) {
                fontSizePreference.setSummary(String.valueOf(fontSize));
            }
        }
    }

    public static int getFontSize(SharedPreferences sharedPreferences) {
        return sharedPreferences.getInt(PREF_FONT_SIZE, 23);
    }
}
