package com.example.theotokos;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class TaksActivity extends BaseActivity {

    private static final String KEY_SELECTED_LEVEL = "selected_level";
    private static final String KEY_SELECTED_TERM = "selected_term";
    private static final String KEY_IS_DETAILS_VISIBLE = "is_details_visible";
    private static final String KEY_SELECTED_TAKS_ID = "selected_taks_id";

    private String[] studentLevels = {"حضانة", "أولى و تانية ابتدائى", "ثالثة و رابعة ابتدائى", "خامسة و سادسة ابتدائى", "اعدادى فما فوق"};
    private ProgressBar progressBar;
    private RecyclerView recyclerView;
    private TaksAdapter adapter;
    private AutoCompleteTextView spStudentLevel;
    private TabLayout termTabLayout;
    private String selectedLevel = "";
    private int selectedTerm = 1;
    private List<Taks> fullTaksList = new ArrayList<>();
    private List<Taks> filteredTaksList = new ArrayList<>();

    private View detailsView, filterCard;
    private TextView detailTitle, detailHomework, detailContent, homeworkLabel;
    private AppBarLayout appBarLayout;
    private MaterialToolbar toolbar;
    
    private String restoredTaksId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_taks);
        EdgeToEdge.enable(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        initializeViews();
        setupBackPressed();
        setupTabs();

        if (savedInstanceState != null) {
            selectedLevel = savedInstanceState.getString(KEY_SELECTED_LEVEL, "");
            selectedTerm = savedInstanceState.getInt(KEY_SELECTED_TERM, 1);
            boolean isDetailsVisible = savedInstanceState.getBoolean(KEY_IS_DETAILS_VISIBLE, false);
            restoredTaksId = savedInstanceState.getString(KEY_SELECTED_TAKS_ID, "");

            if (!selectedLevel.isEmpty()) {
                spStudentLevel.setText(selectedLevel, false);
                fetchTaksData(getLevelFromSelection(selectedLevel));
            }
            
            termTabLayout.selectTab(termTabLayout.getTabAt(selectedTerm - 1));
        }
    }

    private void initializeViews() {
        recyclerView = findViewById(R.id.taksRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        
        adapter = new TaksAdapter(filteredTaksList, this);
        recyclerView.setAdapter(adapter);

        progressBar = findViewById(R.id.progressindicator);
        spStudentLevel = findViewById(R.id.spStudentLevel);
        appBarLayout = findViewById(R.id.appBarLayout);
        termTabLayout = findViewById(R.id.termTabLayout);
        filterCard = findViewById(R.id.filterCard);
        toolbar = findViewById(R.id.toolbar);

        detailsView = findViewById(R.id.detailsView);
        detailTitle = findViewById(R.id.detailTitle);
        detailHomework = findViewById(R.id.detailHomework);
        detailContent = findViewById(R.id.detailContent);
        homeworkLabel = findViewById(R.id.homework);

        ArrayAdapter<String> levelsAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, studentLevels);
        spStudentLevel.setAdapter(levelsAdapter);

        spStudentLevel.setOnItemClickListener((adapterView, view, i, l) -> {
            selectedLevel = adapterView.getItemAtPosition(i).toString();
            int level = getLevelFromSelection(selectedLevel);
            fetchTaksData(level);
        });
    }

    private void setupTabs() {
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الأول"));
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الثانى"));
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الثالث"));

        termTabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTerm = tab.getPosition() + 1;
                filterByTerm(selectedTerm);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void filterByTerm(int term) {
        List<Taks> termList = fullTaksList.stream()
                .filter(t -> t.getTerm() == term)
                .collect(Collectors.toList());
        
        filteredTaksList.clear();
        filteredTaksList.addAll(termList);
        adapter.notifyDataSetChanged();
        
        if (!restoredTaksId.isEmpty()) {
            fullTaksList.stream()
                .filter(t -> t.getTitle().equals(restoredTaksId))
                .findFirst()
                .ifPresent(this::showTaksDetails);
            restoredTaksId = "";
        }
    }

    private int getLevelFromSelection(String selection) {
        switch (selection) {
            case "حضانة": return 0;
            case "أولى و تانية ابتدائى": return 1;
            case "ثالثة و رابعة ابتدائى": return 3;
            case "خامسة و سادسة ابتدائى": return 5;
            case "اعدادى فما فوق": return 7;
            default: return 0;
        }
    }

    public void showTaksDetails(Taks taks) {
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        int fontSize = SettingsFragment.getFontSize(sharedPreferences);

        detailTitle.setText(taks.getTitle());
        detailContent.setText(taks.getContent().replace("*", "\n"));
        detailContent.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);

        if (taks.getHomework() == null || taks.getHomework().isBlank()) {
            homeworkLabel.setVisibility(View.GONE);
            detailHomework.setVisibility(View.GONE);
        } else {
            homeworkLabel.setVisibility(View.VISIBLE);
            detailHomework.setVisibility(View.VISIBLE);
            detailHomework.setText(taks.getHomework().replace("*", "\n"));
            detailHomework.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
        }

        recyclerView.setVisibility(View.GONE);
        filterCard.setVisibility(View.GONE);
        termTabLayout.setVisibility(View.GONE);
        if (toolbar != null) {
            toolbar.setTitle(taks.getTitle());
        }
        appBarLayout.setExpanded(false, true);
        detailsView.setVisibility(View.VISIBLE);
    }

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (detailsView.getVisibility() == View.VISIBLE) {
                    detailsView.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                    filterCard.setVisibility(View.VISIBLE);
                    termTabLayout.setVisibility(View.VISIBLE);
                    if (toolbar != null) {
                        toolbar.setTitle(getString(R.string.taks));
                    }
                    appBarLayout.setExpanded(true, true);
                } else {
                    setEnabled(false);
                    onBackPressed();
                }
            }
        });
    }

    private void fetchTaksData(int level) {
        progressBar.setVisibility(View.VISIBLE);
        FirebaseHelper.getTaksDatabase().whereEqualTo("yearNumber", 2)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    fullTaksList.clear();
                    OfflineLessonCache localCache = OfflineLessonCache.getInstance(this);
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        try {
                            localCache.saveDocument("taks", document.getId(), document.getData());
                            Taks taks = document.toObject(Taks.class);
                            if (taks != null && taks.getAgeLevel() != null && taks.getAgeLevel().contains(level)) fullTaksList.add(taks);
                        } catch (Exception e) {
                            Log.e("TaksActivity", "Error parsing/caching Taks: " + e.getMessage());
                        }
                    }
                    Collections.sort(fullTaksList, (s1, s2) -> {
                        try {
                            int num1 = Integer.parseInt(s1.getTitle().split("-")[0].trim());
                            int num2 = Integer.parseInt(s2.getTitle().split("-")[0].trim());
                            return Integer.compare(num1, num2);
                        } catch (Exception e) { return 0; }
                    });
                    filterByTerm(termTabLayout.getSelectedTabPosition() + 1);
                    progressBar.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    Log.w("TaksActivity", "Network fetch failed; loading locally cached Taks", e);
                    fullTaksList.clear();
                    fullTaksList.addAll(OfflineLessonCache.getInstance(this)
                            .getLessons("taks", level, 2, Taks.class));
                    Collections.sort(fullTaksList, (s1, s2) -> {
                        try {
                            int num1 = Integer.parseInt(s1.getTitle().split("-")[0].trim());
                            int num2 = Integer.parseInt(s2.getTitle().split("-")[0].trim());
                            return Integer.compare(num1, num2);
                        } catch (Exception ex) { return 0; }
                    });
                    filterByTerm(termTabLayout.getSelectedTabPosition() + 1);
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, fullTaksList.isEmpty()
                            ? "لا توجد دروس محفوظة لهذا المستوى. اتصل بالإنترنت لتحميلها أولاً."
                            : "يتم عرض الدروس المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
                });
    }
    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SELECTED_LEVEL, selectedLevel);
        outState.putInt(KEY_SELECTED_TERM, termTabLayout.getSelectedTabPosition() + 1);
        outState.putBoolean(KEY_IS_DETAILS_VISIBLE, detailsView.getVisibility() == View.VISIBLE);
        if (detailsView.getVisibility() == View.VISIBLE) {
            outState.putString(KEY_SELECTED_TAKS_ID, detailTitle.getText().toString());
        }
    }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }
}