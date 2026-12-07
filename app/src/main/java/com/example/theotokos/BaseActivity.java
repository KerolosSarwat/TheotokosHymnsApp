package com.example.theotokos;

import android.content.Context;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Shared base class for screens that participate in the app's main navigation.
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected DataCache dataCache;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    protected abstract int getNavigationMenuItemId();
}
