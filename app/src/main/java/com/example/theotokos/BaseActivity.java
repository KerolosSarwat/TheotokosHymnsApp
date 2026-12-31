package com.example.theotokos;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Shared base class for screens that participate in the app's main navigation.
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected DataCache dataCache;
    private BottomNavigationView bottomNavigation;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        addBottomNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        selectCurrentItem();
    }

    /** Places the screen content above the shared bottom navigation bar. */
    private void addBottomNavigation() {
        ViewGroup content = findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        View screen = content.getChildAt(0);
        content.removeView(screen);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(getColor(R.color.coptic_ivory));

        FrameLayout host = new FrameLayout(this);
        host.addView(screen);
        // Keep content below the status bar; the bar below covers the navigation inset.
        ViewCompat.setOnApplyWindowInsetsListener(host, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, bars.top, 0, 0);
            return new WindowInsetsCompat.Builder(insets)
                    .setInsets(WindowInsetsCompat.Type.systemBars(),
                            Insets.of(bars.left, 0, bars.right, 0))
                    .build();
        });
        shell.addView(host, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomNavigation = (BottomNavigationView) getLayoutInflater()
                .inflate(R.layout.view_bottom_nav, shell, false);
        shell.addView(bottomNavigation);
        content.addView(shell);
        ViewCompat.requestApplyInsets(host);

        selectCurrentItem();
        bottomNavigation.setOnItemSelectedListener(item -> {
            openSection(item.getItemId());
            return false; // Each screen highlights its own section.
        });
    }

    private void selectCurrentItem() {
        if (bottomNavigation == null) return;
        bottomNavigation.getMenu().findItem(getNavigationMenuItemId()).setChecked(true);
    }

    private void openSection(int itemId) {
        if (itemId == getNavigationMenuItemId()) return;
        Class<?> target;
        if (itemId == R.id.nav_home) target = MainActivity.class;
        else if (itemId == R.id.nav_hymns) target = HymnsActivity.class;
        else if (itemId == R.id.nav_coptic) target = CopticActivity.class;
        else if (itemId == R.id.nav_agbya) target = AgbyaActivity.class;
        else target = DataCache.getInstance(this).getUser() != null
                    ? ProfileActivity.class : LoginActivity.class;

        Intent intent = new Intent(this, target);
        if (target == MainActivity.class) {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        startActivity(intent);
        if (!(this instanceof MainActivity) && target != LoginActivity.class) finish();
    }

    protected abstract int getNavigationMenuItemId();
}
