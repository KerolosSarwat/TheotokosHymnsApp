package com.example.theotokos;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.TextView;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.navigation.NavigationView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public class MainActivity extends BaseActivity implements ViewPagerAdapter.OnAllImagesLoadedListener {

    private ActionBarDrawerToggle actionBarDrawerToggle;
    private ViewPager2 viewPager;
    private LinearLayout indicatorLayout;
    private List<String> imageUrls;
    private Timer timer;
    private View hymnsCard, agbyaCard, copticCard, taksCard, formCard, classesCard, servantAssignmentsCard;
    private View searchButton, notificationButton, viewAllLink, attendanceCard;
    private View bannerContainer;
    private BottomNavigationView bottomNavigationView;
    private DrawerLayout drawerLayout;
    private NavigationView sideNavigationView;
    private TextView drawerUserName, drawerUserSubtitle;
    private ImageView drawerAvatar, menuButton, welcomeAvatar;
    private TextView welcomeTitle, welcomeSubtitle;
    private ViewPagerAdapter adapter;
    private ViewPager2.OnPageChangeCallback pageChangeCallback;
    private static final String TAG = "MainActivity";
    private boolean refreshingStaffAccess;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);
            
            com.google.android.material.appbar.MaterialToolbar homeToolbar =
                    findViewById(R.id.homeToolbar);
            setSupportActionBar(homeToolbar);
            if (getSupportActionBar() != null) {
                // The MaterialToolbar is the visible ActionBar; its title is rendered
                // by the custom greeting views inside the toolbar.
                getSupportActionBar().setDisplayShowTitleEnabled(false);
                getSupportActionBar().setDisplayHomeAsUpEnabled(false);
            }

            initializeViews();

        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "حدث خطأ أثناء تشغيل التطبيق", Toast.LENGTH_SHORT).show();
        }
    }

    private void initializeViews() {
        hymnsCard = findViewById(R.id.hymns_card);
        agbyaCard = findViewById(R.id.agbya_card);
        copticCard = findViewById(R.id.coptic_card);
        taksCard = findViewById(R.id.taks_card);
        formCard = findViewById(R.id.form_card);
        classesCard = findViewById(R.id.classes_card);
        servantAssignmentsCard = findViewById(R.id.servant_assignments_card);
        
        bannerContainer = findViewById(R.id.banner_container);
        if (bannerContainer != null) bannerContainer.setVisibility(View.GONE);
        viewPager = findViewById(R.id.viewPager);
        indicatorLayout = findViewById(R.id.indicatorLayout);
        
        searchButton = findViewById(R.id.searchButton);
        notificationButton = findViewById(R.id.notificationButton);
        viewAllLink = findViewById(R.id.viewAllLink);
        attendanceCard = findViewById(R.id.attendanceCard);
        bottomNavigationView = findViewById(R.id.bottomNavigationView);
        drawerLayout = findViewById(R.id.main);
        sideNavigationView = findViewById(R.id.side_navigation);
        welcomeTitle = findViewById(R.id.welcome_title);
        welcomeSubtitle = findViewById(R.id.welcome_subtitle);
        welcomeAvatar = findViewById(R.id.welcome_avatar);
        menuButton = findViewById(R.id.menuButton);
        if (menuButton != null) menuButton.setOnClickListener(v -> { if (drawerLayout != null) drawerLayout.openDrawer(android.view.Gravity.END); });
        setupSideNavigation();
        setupBottomNavigation();
        
        if (viewPager != null) {
            viewPager.setUserInputEnabled(false);
        }
    }

    /** Staggered, low-motion entrance for the main dashboard cards. */
    private void animateHomeEntrance() {
        View[] entranceViews = new View[] {
                findViewById(R.id.welcomeCard),
                findViewById(R.id.hymns_card),
                findViewById(R.id.taks_card),
                findViewById(R.id.agbya_card),
                findViewById(R.id.coptic_card),
                findViewById(R.id.attendanceCard),
                findViewById(R.id.classes_card),
                findViewById(R.id.servant_assignments_card),
                findViewById(R.id.form_card)
        };
        long delay = 45L;
        for (View view : entranceViews) {
            if (view == null || view.getVisibility() != View.VISIBLE) continue;
            view.setAlpha(0f);
            view.setTranslationY(18f);
            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(delay)
                    .setDuration(360L)
                    .start();
            delay += 55L;
        }
    }

    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (viewPager != null) viewPager.setVisibility(View.GONE);
            if (indicatorLayout != null) indicatorLayout.setVisibility(View.GONE);
            handleUserLoginStatus();
            animateHomeEntrance();
            CopticReadingsClient.refresh(this);
            CopticReadingsClient.schedule(this);
            refreshStaffAccessOnResume();
            setupClickListeners();
        } catch (Exception e) {
            Log.e(TAG, "Error in onResume", e);
        }
    }

    /**
     * Re-fetch staff permissions whenever the app returns to the foreground.
     * Supabase RLS remains the final authorization boundary for every data request.
     */
    private void refreshStaffAccessOnResume() {
        if (refreshingStaffAccess || dataCache == null) return;
        User currentUser = dataCache.getUser();
        if (currentUser == null || (!currentUser.isServant() && !currentUser.isAdmin()
                && !"teacher".equalsIgnoreCase(currentUser.getAccountRole())
                && !"admin".equalsIgnoreCase(currentUser.getAccountRole()))) return;

        refreshingStaffAccess = true;
        new Thread(() -> {
            try {
                new SupabaseAuthClient(this).refreshStaffAccess(currentUser);
                dataCache.saveUser(currentUser);
                runOnUiThread(() -> {
                    refreshingStaffAccess = false;
                    if (!isFinishing() && !isDestroyed()) handleUserLoginStatus();
                });
            } catch (Exception error) {
                Log.w(TAG, "Staff permissions could not be refreshed on app resume.", error);
                runOnUiThread(() -> refreshingStaffAccess = false);
            }
        }).start();
    }

    private void handleUserLoginStatus() {
        try {
            dataCache = DataCache.getInstance(this);
            boolean isLoggedIn = dataCache != null && dataCache.getUser() != null;
            User currentUser = isLoggedIn ? dataCache.getUser() : null;
            boolean isAdmin = currentUser != null && (currentUser.isAdmin()
                    || "admin".equalsIgnoreCase(currentUser.getAccountRole()));
            boolean isServant = currentUser != null && (currentUser.isServant()
                    || "teacher".equalsIgnoreCase(currentUser.getAccountRole()));
            boolean canManageAttendance = isAdmin || (currentUser != null && currentUser.canManageAttendance());
            if (welcomeTitle != null) welcomeTitle.setText(isLoggedIn ? safeName(currentUser.getFullName()) : "زائر");
            if (welcomeSubtitle != null) welcomeSubtitle.setText(isLoggedIn
                    ? (isAdmin ? "مدير النظام" : (isServant ? "خادم" : "طالب"))
                    : "سلام ونعمة،");
            if (welcomeAvatar != null) welcomeAvatar.setVisibility(isLoggedIn ? View.VISIBLE : View.GONE);
            if (sideNavigationView != null) {
                View header = sideNavigationView.getHeaderView(0);
                if (header != null) {
                    TextView name = header.findViewById(R.id.drawer_user_name);
                    TextView subtitle = header.findViewById(R.id.drawer_user_subtitle);
                    ImageView avatar = header.findViewById(R.id.drawer_avatar);
                    if (name != null) name.setText(isLoggedIn ? safeName(currentUser.getFullName()) : "مرحباً بك");
                    if (subtitle != null) subtitle.setText(!isLoggedIn ? "زائر" : (isAdmin ? "مدير النظام" : (isServant ? "خادم" : "طالب")));
                    if (avatar != null) avatar.setImageResource(R.drawable.baseline_person_24);
                }
                android.view.Menu drawerMenu = sideNavigationView.getMenu();
                drawerMenu.findItem(R.id.drawer_profile).setVisible(isLoggedIn);
                drawerMenu.findItem(R.id.drawer_signout).setVisible(isLoggedIn);
                drawerMenu.findItem(R.id.drawer_attendance).setVisible(canManageAttendance);
                drawerMenu.findItem(R.id.drawer_students).setVisible(isAdmin || (currentUser != null && currentUser.canViewStudents()));
                drawerMenu.findItem(R.id.drawer_assignments).setVisible(isAdmin);
                drawerMenu.findItem(R.id.drawer_class_management).setVisible(isAdmin);
            }
            if (bottomNavigationView != null) {
                android.view.Menu menu = bottomNavigationView.getMenu();
                menu.findItem(R.id.nav_login).setTitle(isLoggedIn ? R.string.profile : R.string.nav_login);
                menu.findItem(R.id.nav_signout).setVisible(isLoggedIn);
            }
            TextView serviceTitle = findViewById(R.id.service_section_title);
            TextView serviceSubtitle = findViewById(R.id.service_section_subtitle);
            if (serviceTitle != null) {
                serviceTitle.setText(isServant && !isAdmin
                        ? R.string.service_section_servant_title
                        : R.string.service_section_title);
            }
            if (serviceSubtitle != null) {
                serviceSubtitle.setText(isServant && !isAdmin
                        ? R.string.service_section_servant_subtitle
                        : R.string.service_section_subtitle);
            }
            if (classesCard != null) {
                boolean canViewAssignedClasses = isAdmin || (currentUser != null && currentUser.canViewStudents());
                classesCard.setVisibility(canViewAssignedClasses ? View.VISIBLE : View.GONE);
                TextView classesTitle = findViewById(R.id.classes_card_title);
                TextView classesSubtitle = findViewById(R.id.classes_card_subtitle);
                if (classesTitle != null) {
                    classesTitle.setText(isAdmin
                            ? R.string.classes_card_admin_title
                            : R.string.classes_card_servant_title);
                }
                if (classesSubtitle != null) {
                    classesSubtitle.setText(isAdmin
                            ? R.string.classes_card_admin_subtitle
                            : R.string.classes_card_servant_subtitle);
                }
            }
            if (attendanceCard != null) {
                attendanceCard.setVisibility(canManageAttendance ? View.VISIBLE : View.GONE);
                TextView attendanceTitle = findViewById(R.id.attendance_card_title);
                TextView attendanceSubtitle = findViewById(R.id.attendance_card_subtitle);
                if (attendanceTitle != null) {
                    attendanceTitle.setText(isServant && !isAdmin
                            ? R.string.attendance_servant_title
                            : R.string.attendance_card_title);
                }
                if (attendanceSubtitle != null) {
                    attendanceSubtitle.setText(isServant && !isAdmin
                            ? R.string.attendance_servant_subtitle
                            : R.string.attendance_card_subtitle);
                }
            }
            if (servantAssignmentsCard != null) {
                servantAssignmentsCard.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling user login status", e);
        }
    }

    public void renderDailyReadings(String date, String title) {
        TextView dateView = findViewById(R.id.home_coptic_date);
        TextView titleView = findViewById(R.id.home_readings_title);
        if (dateView != null && date != null && !date.isEmpty()) dateView.setText(date);
        if (titleView != null && title != null && !title.isEmpty()) titleView.setText(title);
    }

    private String safeName(String name) { return name == null || name.trim().isEmpty() ? "صديقنا" : name.trim(); }

    private void setupSideNavigation() {
        if (sideNavigationView == null) return;
        sideNavigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.drawer_profile) safeStartActivity(ProfileActivity.class);
            else if (id == R.id.drawer_hymns) safeStartActivity(HymnsActivity.class);
            else if (id == R.id.drawer_taks) safeStartActivity(TaksActivity.class);
            else if (id == R.id.drawer_agbya) safeStartActivity(AgbyaActivity.class);
            else if (id == R.id.drawer_coptic) safeStartActivity(CopticActivity.class);
            else if (id == R.id.drawer_settings) safeStartActivity(SettingActivity.class);
            else if (id == R.id.drawer_attendance) safeStartActivity(QrCodeScannerActivity.class);
            else if (id == R.id.drawer_students) safeStartActivity(ClassesActivity.class);
            else if (id == R.id.drawer_assignments) safeStartActivity(ServantAssignmentsActivity.class);
            else if (id == R.id.drawer_class_management) safeStartActivity(ClassManagementActivity.class);
            else if (id == R.id.drawer_signout) {
                new androidx.appcompat.app.AlertDialog.Builder(this).setMessage(R.string.logout_confirmation)
                    .setNegativeButton(R.string.no, (d,w) -> d.dismiss())
                    .setPositiveButton(R.string.yes, (d,w) -> { new SupabaseAuthClient(this).clearSession(); if (dataCache != null) dataCache.clearUser(); handleUserLoginStatus(); drawerLayout.closeDrawer(android.view.Gravity.END); })
                    .show();
            }
            if (drawerLayout != null) drawerLayout.closeDrawer(android.view.Gravity.END);
            return true;
        });
    }

    private void setupBottomNavigation() {
        if (bottomNavigationView == null) return;

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.nav_home) {
                return true;
            } else if (itemId == R.id.nav_login) {
                boolean isLoggedIn = dataCache != null && dataCache.getUser() != null;
                safeStartActivity(isLoggedIn ? ProfileActivity.class : LoginActivity.class);
                return true;
            } else if (itemId == R.id.nav_settings) {
                safeStartActivity(SettingActivity.class);
                return true;
            } else if (itemId == R.id.nav_signout) {
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setMessage(R.string.logout_confirmation)
                        .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                        .setPositiveButton(R.string.yes, (dialog, which) -> {
                            new SupabaseAuthClient(this).clearSession();
                            if (dataCache != null) dataCache.clearUser();
                            Toast.makeText(this, R.string.logout, Toast.LENGTH_SHORT).show();
                            handleUserLoginStatus();
                            bottomNavigationView.setSelectedItemId(R.id.nav_home);
                        })
                        .show();
                return true;
            }
            return false;
        });
    }

    private void setupClickListeners() {
        if (hymnsCard != null) hymnsCard.setOnClickListener(v -> safeStartActivity(HymnsActivity.class));
        if (agbyaCard != null) agbyaCard.setOnClickListener(v -> safeStartActivity(AgbyaActivity.class));
        if (taksCard != null) taksCard.setOnClickListener(v -> safeStartActivity(TaksActivity.class));
        if (copticCard != null) copticCard.setOnClickListener(v -> safeStartActivity(CopticActivity.class));
        
        if (attendanceCard != null) attendanceCard.setOnClickListener(v -> safeStartActivity(QrCodeScannerActivity.class));
        if (classesCard != null) classesCard.setOnClickListener(v -> safeStartActivity(ClassesActivity.class));
        if (servantAssignmentsCard != null) servantAssignmentsCard.setOnClickListener(v -> safeStartActivity(ServantAssignmentsActivity.class));
        if (formCard != null) formCard.setOnClickListener(v -> safeStartActivity(SignupActivity.class));
        
        if (searchButton != null) searchButton.setOnClickListener(v -> handleSearchClick());
        if (notificationButton != null) notificationButton.setOnClickListener(v -> handleNotificationClick());
        if (viewAllLink != null) viewAllLink.setOnClickListener(v -> handleViewAllClick());
        View daily = findViewById(R.id.daily_readings_card);
        if (daily != null) daily.setOnClickListener(v -> safeStartActivity(DailyReadingsActivity.class));
    }

    private void safeStartActivity(Class<?> cls) {
        try {
            startActivity(new Intent(this, cls));
        } catch (Exception e) {
            Log.e(TAG, "Error starting activity: " + cls.getSimpleName(), e);
            Toast.makeText(this, "تعذر فتح الصفحة المطلوبة", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleSearchClick() {
        try {
            Toast.makeText(this, "البحث قريباً", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error in handleSearchClick", e);
        }
    }

    private void handleNotificationClick() {
        try {
            Toast.makeText(this, "خدمة الإشعارات لم تُفعّل بعد", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error in handleNotificationClick", e);
        }
    }

    private void handleViewAllClick() {
        try {
            Toast.makeText(this, "عرض جميع الأقسام", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error in handleViewAllClick", e);
        }
    }

    private void autoSlideImages() {
        try {
            if (adapter == null || adapter.getItemCount() == 0) {
                return;
            }

            final Handler handler = new Handler(Looper.getMainLooper());
            final Runnable update = () -> {
                try {
                    if (viewPager == null || adapter == null) return;
                    int currentItem = viewPager.getCurrentItem();
                    int itemCount = adapter.getItemCount();
                    if (itemCount <= 1) return;
                    int nextItem = (currentItem == itemCount - 1) ? 0 : currentItem + 1;
                    viewPager.setCurrentItem(nextItem, true);
                } catch (Exception e) {
                    Log.e(TAG, "Error in autoSlide update runnable", e);
                }
            };

            if (timer != null) {
                timer.cancel();
                timer = null;
            }

            timer = new Timer();
            timer.schedule(new TimerTask() {
                @Override
                public void run() {
                    handler.post(update);
                }
            }, 7000, 10000);
        } catch (Exception e) {
            Log.e(TAG, "Error starting autoSlideImages", e);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        try {
            if (actionBarDrawerToggle != null && actionBarDrawerToggle.onOptionsItemSelected(item)) {
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onOptionsItemSelected", e);
        }
        return super.onOptionsItemSelected(item);
    }

    private void setupIndicators(int count) {
        if (indicatorLayout == null) return;
        indicatorLayout.removeAllViews();
        
        if (count <= 1) {
            indicatorLayout.setVisibility(View.GONE);
            return;
        }
        
        indicatorLayout.setVisibility(View.VISIBLE);
        
        float density = getResources().getDisplayMetrics().density;
        int size = (int) (12 * density);
        int margin = (int) (5 * density);
        
        for (int i = 0; i < count; i++) {
            ImageView imageView = new ImageView(this);
            imageView.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.indicator_inactive));
            
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(margin, 0, margin, 0);
            
            imageView.setLayoutParams(params);
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                imageView.setElevation(8 * density);
            }
            
            indicatorLayout.addView(imageView);
        }
    }

    private void setCurrentIndicator(int position) {
        if (indicatorLayout == null || indicatorLayout.getChildCount() == 0) return;
        int childCount = indicatorLayout.getChildCount();
        for (int i = 0; i < childCount; i++) {
            ImageView imageView = (ImageView) indicatorLayout.getChildAt(i);
            if (i == position) {
                imageView.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.indicator_active));
            } else {
                imageView.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.indicator_inactive));
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
        }
        if (viewPager != null && pageChangeCallback != null) {
            viewPager.unregisterOnPageChangeCallback(pageChangeCallback);
        }
    }

    @Override
    public void onAllImagesLoaded() {
        runOnUiThread(() -> {
            try {
                if (viewPager != null) {
                    viewPager.setUserInputEnabled(true);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error in onAllImagesLoaded", e);
            }
        });
    }

    @Override
    public void onImageLoaded(int position) {
    }

    @Override
    public void onImageLoadFailed(int position) {
        runOnUiThread(() -> {
            if (viewPager != null) viewPager.setUserInputEnabled(true);
        });
    }

}
