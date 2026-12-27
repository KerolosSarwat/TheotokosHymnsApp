package com.example.theotokos;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.text.Html;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONArray;
import org.json.JSONObject;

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
    private View dailyReadingsCard;
    private TextView dailyReadingsDate, dailyReadingsGregorianDate, dailyReadingsTitle, dailyReadingsPeriod, dailyReadingsSummary, dailyReadingsStatus;
    private View dailyReadingsOpenButton;
    private BottomNavigationView bottomNavigationView;
    private ViewPagerAdapter adapter;
    private ViewPager2.OnPageChangeCallback pageChangeCallback;
    private static final int NOTIFICATION_PERMISSION_CODE = 101;
    private static final String TAG = "MainActivity";

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);
            
            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }

            initializeViews();
            requestNotificationPermission();
            
            findViewById(android.R.id.content).post(this::adjustBannerAspectRatio);

        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "حدث خطأ أثناء تشغيل التطبيق", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestNotificationPermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_CODE);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error requesting notification permission", e);
        }
    }

    private void showSampleHeadsUpNotification() {
        try {
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager == null) return;
            
            String channelId = "heads_up_channel";

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(
                        channelId,
                        "Heads Up Notifications",
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Shows pop-up notifications");
                notificationManager.createNotificationChannel(channel);
            }

            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                    .setSmallIcon(R.drawable.oip)
                    .setContentTitle(getString(R.string.app_name))
                    .setContentText("تم تفعيل التنبيهات بنجاح!")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(Notification.DEFAULT_ALL)
                    .setAutoCancel(true);

            notificationManager.notify(1, builder.build());
        } catch (Exception e) {
            Log.e(TAG, "Error showing notification", e);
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
        
        viewPager = findViewById(R.id.viewPager);
        indicatorLayout = findViewById(R.id.indicatorLayout);
        
        searchButton = findViewById(R.id.searchButton);
        notificationButton = findViewById(R.id.notificationButton);
        viewAllLink = findViewById(R.id.viewAllLink);
        attendanceCard = findViewById(R.id.attendanceCard);
        dailyReadingsCard = findViewById(R.id.dailyReadingsCard);
        dailyReadingsDate = findViewById(R.id.dailyReadingsDate);
        dailyReadingsGregorianDate = findViewById(R.id.dailyReadingsGregorianDate);
        dailyReadingsTitle = findViewById(R.id.dailyReadingsTitle);
        dailyReadingsPeriod = findViewById(R.id.dailyReadingsPeriod);
        dailyReadingsSummary = findViewById(R.id.dailyReadingsSummary);
        dailyReadingsStatus = findViewById(R.id.dailyReadingsStatus);
        dailyReadingsOpenButton = findViewById(R.id.dailyReadingsOpenButton);
        bottomNavigationView = findViewById(R.id.bottomNavigationView);
        setupBottomNavigation();
        
        if (viewPager != null) {
            viewPager.setUserInputEnabled(false);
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
            fetchBannerImages();
            loadDailyReadingsPreview();
            handleUserLoginStatus();
            setupClickListeners();
        } catch (Exception e) {
            Log.e(TAG, "Error in onResume", e);
        }
    }

    private void handleUserLoginStatus() {
        try {
            dataCache = DataCache.getInstance(this);
            boolean isLoggedIn = dataCache != null && dataCache.getUser() != null;
            boolean isAdmin = isLoggedIn && dataCache.getUser().isAdmin();
            boolean canManageAttendance = isLoggedIn && dataCache.getUser().canManageAttendance();
            if (bottomNavigationView != null) {
                android.view.Menu menu = bottomNavigationView.getMenu();
                menu.findItem(R.id.nav_login).setTitle(isLoggedIn ? R.string.profile : R.string.nav_login);
                menu.findItem(R.id.nav_signout).setVisible(isLoggedIn);
            }
            if (classesCard != null) {
                classesCard.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
            }
            if (attendanceCard != null) {
                attendanceCard.setVisibility(canManageAttendance ? View.VISIBLE : View.GONE);
            }
            if (servantAssignmentsCard != null) {
                servantAssignmentsCard.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling user login status", e);
        }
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

    private void loadDailyReadingsPreview() {
        if (dailyReadingsStatus != null) {
            dailyReadingsStatus.setVisibility(View.VISIBLE);
            dailyReadingsStatus.setText("جارٍ تحميل قراءات اليوم...");
        }
        DailyReadingsClient.fetchToday(this, new DailyReadingsClient.Callback() {
            @Override
            public void onSuccess(JSONObject readings, String gregorianDate) {
                if (isFinishing() || isDestroyed()) return;
                if (dailyReadingsDate != null) {
                    dailyReadingsDate.setText(DailyReadingsClient.getCopticDateText(readings));
                }
                if (dailyReadingsGregorianDate != null) {
                    dailyReadingsGregorianDate.setText(DailyReadingsClient.getTodayGregorianDisplay());
                }
                String title = readings.optString("title", "").trim();
                if (dailyReadingsTitle != null) {
                    dailyReadingsTitle.setText(title.isEmpty() || "null".equals(title) ? "قراءات اليوم" : title);
                }
                String period = readings.optString("periodInfo", "").trim();
                if (dailyReadingsPeriod != null) {
                    if (period.isEmpty() || "null".equals(period)) {
                        dailyReadingsPeriod.setVisibility(View.GONE);
                    } else {
                        dailyReadingsPeriod.setText(period);
                        dailyReadingsPeriod.setVisibility(View.VISIBLE);
                    }
                }
                if (dailyReadingsSummary != null) {
                    dailyReadingsSummary.setText(buildDailyReadingsPreview(readings));
                    dailyReadingsSummary.setVisibility(View.VISIBLE);
                }
                if (dailyReadingsStatus != null) dailyReadingsStatus.setVisibility(View.GONE);
                if (dailyReadingsOpenButton != null) dailyReadingsOpenButton.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                if (dailyReadingsStatus != null) {
                    dailyReadingsStatus.setText("تعذر تحميل القراءات الآن. اضغط لإعادة المحاولة.");
                    dailyReadingsStatus.setVisibility(View.VISIBLE);
                }
                if (dailyReadingsDate != null) {
                    dailyReadingsDate.setText(DailyReadingsClient.getCopticDateText(null));
                }
                if (dailyReadingsGregorianDate != null) {
                    dailyReadingsGregorianDate.setText(DailyReadingsClient.getTodayGregorianDisplay());
                }
                if (dailyReadingsOpenButton != null) dailyReadingsOpenButton.setVisibility(View.GONE);
            }
        });
    }

    private String buildDailyReadingsPreview(JSONObject data) {
        StringBuilder preview = new StringBuilder();
        JSONArray sections = data.optJSONArray("sections");
        if (sections == null) return "اضغط لعرض قراءات الكنيسة لهذا اليوم.";

        for (int i = 0; i < sections.length() && preview.length() < 850; i++) {
            JSONObject section = sections.optJSONObject(i);
            if (section == null) continue;
            JSONArray subsections = section.optJSONArray("subSections");
            if (subsections == null) continue;

            for (int j = 0; j < subsections.length() && preview.length() < 850; j++) {
                JSONObject subsection = subsections.optJSONObject(j);
                if (subsection == null) continue;
                JSONArray readings = subsection.optJSONArray("readings");
                if (readings == null) continue;

                for (int k = 0; k < readings.length() && preview.length() < 850; k++) {
                    JSONObject reading = readings.optJSONObject(k);
                    if (reading == null) continue;
                    String heading = reading.optString("title", "").trim();
                    if (!heading.isEmpty() && !"null".equals(heading)) {
                        if (preview.length() > 0) preview.append("\n");
                        preview.append(heading);
                    }

                    JSONArray passages = reading.optJSONArray("passages");
                    if (passages != null && passages.length() > 0) {
                        JSONObject passage = passages.optJSONObject(0);
                        if (passage != null) {
                            String reference = (passage.optString("bookTranslation", "") + " "
                                    + passage.optString("ref", "")).trim();
                            if (!reference.isEmpty()) preview.append("\n").append(reference);
                            JSONArray verses = passage.optJSONArray("verses");
                            if (verses != null && verses.length() > 0) {
                                JSONObject verse = verses.optJSONObject(0);
                                if (verse != null) {
                                    String verseText = verse.optString("text", "").trim();
                                    if (!verseText.isEmpty()) preview.append("\n").append(verseText);
                                }
                            }
                        }
                    } else {
                        String html = reading.optString("html", "").trim();
                        if (!html.isEmpty() && !"null".equals(html)) {
                            String plain = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString().trim();
                            if (!plain.isEmpty()) preview.append("\n").append(plain);
                        }
                    }
                    if (preview.length() > 0) return preview.toString();
                }
            }
        }
        return preview.length() == 0 ? "اضغط لعرض قراءات الكنيسة لهذا اليوم." : preview.toString();
    }

    private void openDailyReadings() {
        safeStartActivity(DailyReadingsActivity.class);
    }

    private void setupClickListeners() {
        if (hymnsCard != null) hymnsCard.setOnClickListener(v -> safeStartActivity(HymnsActivity.class));
        if (agbyaCard != null) agbyaCard.setOnClickListener(v -> safeStartActivity(AgbyaActivity.class));
        if (taksCard != null) taksCard.setOnClickListener(v -> safeStartActivity(TaksActivity.class));
        if (copticCard != null) copticCard.setOnClickListener(v -> Toast.makeText(v.getContext(),"قريباً", Toast.LENGTH_SHORT).show());
        
        if (attendanceCard != null) attendanceCard.setOnClickListener(v -> safeStartActivity(QrCodeScannerActivity.class));
        if (classesCard != null) classesCard.setOnClickListener(v -> safeStartActivity(ClassesActivity.class));
        if (servantAssignmentsCard != null) servantAssignmentsCard.setOnClickListener(v -> safeStartActivity(ServantAssignmentsActivity.class));
        if (formCard != null) formCard.setOnClickListener(v -> safeStartActivity(SignupActivity.class));
        
        if (searchButton != null) searchButton.setOnClickListener(v -> handleSearchClick());
        if (notificationButton != null) notificationButton.setOnClickListener(v -> handleNotificationClick());
        if (viewAllLink != null) viewAllLink.setOnClickListener(v -> handleViewAllClick());
        if (dailyReadingsCard != null) dailyReadingsCard.setOnClickListener(v -> openDailyReadings());
        if (dailyReadingsOpenButton != null) dailyReadingsOpenButton.setOnClickListener(v -> openDailyReadings());
        if (dailyReadingsStatus != null) dailyReadingsStatus.setOnClickListener(v -> loadDailyReadingsPreview());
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
            Toast.makeText(this, "لا توجد إشعارات جديدة", Toast.LENGTH_SHORT).show();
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

    private void fetchBannerImages() {
        try {
            FirebaseHelper.getBannerDatabase().get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        try {
                            imageUrls = new ArrayList<>();
                            for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                                Banner banner = document.toObject(Banner.class);
                                if (banner != null && banner.getImageURL() != null) {
                                    imageUrls.add(banner.getImageURL());
                                }
                            }
                            
                            if (!imageUrls.isEmpty()) {
                                adapter = new ViewPagerAdapter(imageUrls, MainActivity.this);
                                if (viewPager != null) {
                                    viewPager.setAdapter(adapter);
                                    setupIndicators(adapter.getItemCount());
                                    setCurrentIndicator(0);
                                    
                                    if (pageChangeCallback != null) {
                                        viewPager.unregisterOnPageChangeCallback(pageChangeCallback);
                                    }
                                    pageChangeCallback = new ViewPager2.OnPageChangeCallback() {
                                        @Override
                                        public void onPageSelected(int position) {
                                            super.onPageSelected(position);
                                            setCurrentIndicator(position);
                                        }
                                    };
                                    viewPager.registerOnPageChangeCallback(pageChangeCallback);
                                    autoSlideImages();
                                }
                            } else {
                                if (indicatorLayout != null) indicatorLayout.setVisibility(View.GONE);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error processing banner images data", e);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error fetching banner images from Firebase", e);
                        if (indicatorLayout != null) indicatorLayout.setVisibility(View.GONE);
                    });
        } catch (Exception e) {
            Log.e(TAG, "Error in fetchBannerImages", e);
        }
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

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        try {
            if (requestCode == NOTIFICATION_PERMISSION_CODE) {
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    showSampleHeadsUpNotification();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onRequestPermissionsResult", e);
        }
    }

    private void adjustBannerAspectRatio() {
        try {
            View bannerCard = findViewById(R.id.banner_card);
            if (bannerCard != null) {
                int width = bannerCard.getWidth();
                if (width > 0) {
                    ViewGroup.LayoutParams params = bannerCard.getLayoutParams();
                    params.height = (int) (width * 9f / 16f);
                    bannerCard.setLayoutParams(params);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error adjusting banner aspect ratio", e);
        }
    }
}
