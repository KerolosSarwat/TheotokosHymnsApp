package com.example.theotokos;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TaksActivity extends BaseActivity {
    private final SupabaseLessonClient client = new SupabaseLessonClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<JSONObject> years = new ArrayList<>(), classes = new ArrayList<>();
    private final List<Taks> allLessons = new ArrayList<>(), visibleLessons = new ArrayList<>();
    private RecyclerView recyclerView;
    private TaksAdapter adapter;
    private AutoCompleteTextView yearPicker, classPicker;
    private TabLayout termTabs;
    private ProgressBar progress;
    private View detailsView, filterCard;
    private TextView detailTitle, detailHomework, detailContent, homeworkLabel;
    private AppBarLayout appBar;
    private MaterialToolbar toolbar;
    private String yearId = "", classId = "";
    private int selectedTerm = 1, requestId = 0;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_taks);
        EdgeToEdge.enable(this);
        if (getSupportActionBar() != null) getSupportActionBar().hide();
        bindViews();
        setupTabs();
        setupBack();
        loadFilters();
    }

    private void bindViews() {
        recyclerView = findViewById(R.id.taksRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TaksAdapter(visibleLessons, this);
        recyclerView.setAdapter(adapter);
        progress = findViewById(R.id.progressindicator);
        yearPicker = findViewById(R.id.spCurriculumYear);
        classPicker = findViewById(R.id.spStudentLevel);
        termTabs = findViewById(R.id.termTabLayout);
        filterCard = findViewById(R.id.filterCard);
        detailsView = findViewById(R.id.detailsView);
        detailTitle = findViewById(R.id.detailTitle);
        detailHomework = findViewById(R.id.detailHomework);
        detailContent = findViewById(R.id.detailContent);
        homeworkLabel = findViewById(R.id.homework);
        appBar = findViewById(R.id.appBarLayout);
        toolbar = findViewById(R.id.toolbar);
        yearPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        classPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        yearPicker.setOnItemClickListener((p,v,pos,id) -> {
            yearId = years.get(pos).optString("id");
            loadLessons();
        });
        classPicker.setOnItemClickListener((p,v,pos,id) -> {
            classId = classes.get(pos).optString("id");
            loadLessons();
        });
    }

    private void setupTabs() {
        termTabs.addTab(termTabs.newTab().setText("الترم الأول"));
        termTabs.addTab(termTabs.newTab().setText("الترم الثاني"));
        termTabs.addTab(termTabs.newTab().setText("الترم الثالث"));
        termTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                selectedTerm = tab.getPosition() + 1;
                loadLessons();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void loadFilters() {
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                JSONArray yearRows = client.loadYears();
                JSONArray classRows = client.loadClasses();
                OfflineLessonCache cache = OfflineLessonCache.getInstance(this);
                cache.save("years|TAKS", yearRows);
                cache.save("classes|TAKS", classRows);
                applyFilters(yearRows, classRows, false);
            } catch (Exception networkError) {
                JSONArray yearRows = OfflineLessonCache.getInstance(this).get("years|TAKS");
                JSONArray classRows = OfflineLessonCache.getInstance(this).get("classes|TAKS");
                if (yearRows != null && classRows != null) applyFilters(yearRows, classRows, true);
                else showError(networkError);
            }
        });
    }

    private void applyFilters(JSONArray yearRows, JSONArray classRows, boolean fromCache) {
        List<JSONObject> loadedYears = new ArrayList<>(), loadedClasses = new ArrayList<>();
        List<String> yearNames = new ArrayList<>(), classNames = new ArrayList<>();
        try {
            for (int i=0;i<yearRows.length();i++) {
                JSONObject row=yearRows.getJSONObject(i); loadedYears.add(row); yearNames.add(row.optString("name"));
            }
            for (int i=0;i<classRows.length();i++) {
                JSONObject row=classRows.getJSONObject(i); loadedClasses.add(row); classNames.add(row.optString("name"));
            }
        } catch (Exception parseError) { showError(parseError); return; }
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            years.clear(); years.addAll(loadedYears);
            classes.clear(); classes.addAll(loadedClasses);
            yearPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, yearNames));
            classPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, classNames));
            if (years.isEmpty() || classes.isEmpty()) {
                progress.setVisibility(View.GONE);
                Toast.makeText(this, "لا توجد سنوات أو فصول متاحة حالياً.", Toast.LENGTH_LONG).show();
                return;
            }
            yearId = years.get(0).optString("id");
            classId = classes.get(0).optString("id");
            yearPicker.setText(yearNames.get(0), false);
            classPicker.setText(classNames.get(0), false);
            if (fromCache) Toast.makeText(this, "يتم استخدام بيانات الفصول المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
            loadLessons();
        });
    }

    private void loadLessons() {
        if (yearId.isEmpty() || classId.isEmpty()) return;
        final int id = ++requestId;
        final int term = selectedTerm;
        final String cacheKey = "lessons|TAKS|" + classId + "|" + yearId + "|" + termCode(term);
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            boolean fromCache = false;
            JSONArray rows;
            try {
                rows = client.loadLessons("TAKS", classId, yearId, termCode(term));
                OfflineLessonCache.getInstance(this).save(cacheKey, rows);
            } catch (Exception networkError) {
                rows = OfflineLessonCache.getInstance(this).get(cacheKey);
                fromCache = true;
                if (rows == null) {
                    if (id == requestId) showError(networkError);
                    return;
                }
            }
            List<Taks> loaded = new ArrayList<>();
            try {
                for (int i=0;i<rows.length();i++) {
                    JSONObject row=rows.getJSONObject(i);
                    Taks item=new Taks();
                    item.setTitle(row.optString("title",""));
                    item.setContent(row.optString("content",""));
                    item.setHomework(row.optString("homework",""));
                    item.setTerm(term);
                    loaded.add(item);
                }
            } catch (Exception parseError) {
                if (id == requestId) showError(parseError);
                return;
            }
            final boolean cached = fromCache;
            runOnUiThread(() -> {
                if (id != requestId || isFinishing() || isDestroyed()) return;
                allLessons.clear(); allLessons.addAll(loaded);
                visibleLessons.clear(); visibleLessons.addAll(loaded);
                adapter.notifyDataSetChanged();
                progress.setVisibility(View.GONE);
                if (cached) Toast.makeText(this, "يتم عرض الدروس المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
                else if (loaded.isEmpty()) Toast.makeText(this, "لا توجد دروس منشورة لهذا الاختيار حالياً.", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private String termCode(int term) { return term == 1 ? "first" : term == 2 ? "second" : "third"; }

    private void showError(Exception e) {
        runOnUiThread(() -> {
            progress.setVisibility(View.GONE);
            Toast.makeText(this, "تعذر تحميل منهج الطقس: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    public void showTaksDetails(Taks item) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        int fontSize = SettingsFragment.getFontSize(prefs);
        detailTitle.setText(item.getTitle());
        detailContent.setText(item.getContent() == null ? "" : item.getContent().replace("*", "\n"));
        detailContent.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
        if (item.getHomework() == null || item.getHomework().isBlank()) {
            homeworkLabel.setVisibility(View.GONE); detailHomework.setVisibility(View.GONE);
        } else {
            homeworkLabel.setText("الموضوع:");
            homeworkLabel.setVisibility(View.VISIBLE); detailHomework.setVisibility(View.VISIBLE);
            detailHomework.setText(item.getHomework());
            detailHomework.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
        }
        recyclerView.setVisibility(View.GONE); filterCard.setVisibility(View.GONE);
        termTabs.setVisibility(View.GONE); appBar.setExpanded(false, true);
        detailsView.setVisibility(View.VISIBLE);
        if (toolbar != null) toolbar.setTitle(item.getTitle());
    }

    private void setupBack() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (detailsView.getVisibility() == View.VISIBLE) {
                    detailsView.setVisibility(View.GONE); recyclerView.setVisibility(View.VISIBLE);
                    filterCard.setVisibility(View.VISIBLE); termTabs.setVisibility(View.VISIBLE);
                    if (toolbar != null) toolbar.setTitle(getString(R.string.taks));
                    appBar.setExpanded(true, true);
                } else { setEnabled(false); TaksActivity.super.onBackPressed(); }
            }
        });
    }

    @Override protected void onDestroy() { requestId++; executor.shutdownNow(); super.onDestroy(); }
    @Override protected int getNavigationMenuItemId() { return R.id.nav_home; }
}
