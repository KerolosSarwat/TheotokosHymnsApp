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

public class AgbyaActivity extends BaseActivity {

    private String[] studentLevels = {"حضانة", "أولى و تانية ابتدائى", "ثالثة و رابعة ابتدائى", "خامسة و سادسة ابتدائى", "اعدادى فما فوق"};
    private ProgressBar progressBar;
    private RecyclerView recyclerView;
    private AgbyaAdapter adapter;
    private AutoCompleteTextView spStudentLevel;
    private TabLayout termTabLayout;
    private String selectedLevel = "";
    private List<Agbya> fullAgbyaList = new ArrayList<>();
    private List<Agbya> filteredAgbyaList = new ArrayList<>();

    private View detailsView, filterCard;
    private TextView detailTitle, detailDescription, detailContent, prayLabel;
    private AppBarLayout appBarLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agbya);
        EdgeToEdge.enable(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        initializeViews();
        setupBackPressed();
        setupTabs();
    }

    private void initializeViews() {
        recyclerView = findViewById(R.id.agbyaRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        
        adapter = new AgbyaAdapter(filteredAgbyaList, this);
        recyclerView.setAdapter(adapter);

        progressBar = findViewById(R.id.progressBar2);
        spStudentLevel = findViewById(R.id.spStudentLevel);
        appBarLayout = findViewById(R.id.appBarLayout);
        termTabLayout = findViewById(R.id.termTabLayout);
        filterCard = findViewById(R.id.filterCard);

        detailsView = findViewById(R.id.detailsView);
        detailTitle = findViewById(R.id.detailTitle);
        detailDescription = findViewById(R.id.detailDescription);
        detailContent = findViewById(R.id.detailContent);
        prayLabel = findViewById(R.id.pray);

        ArrayAdapter<String> levelsAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, studentLevels);
        spStudentLevel.setAdapter(levelsAdapter);

        spStudentLevel.setOnItemClickListener((adapterView, view, i, l) -> {
            selectedLevel = adapterView.getItemAtPosition(i).toString();
            int level = getLevelFromSelection(selectedLevel);
            fetchAgbyaData(level, 2);
        });
    }

    private void setupTabs() {
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الأول"));
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الثانى"));
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الثالث"));

        termTabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                filterByTerm(tab.getPosition() + 1);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void filterByTerm(int term) {
        List<Agbya> termList = fullAgbyaList.stream()
                .filter(agb -> agb.getTerm() == term)
                .collect(Collectors.toList());
        
        filteredAgbyaList.clear();
        filteredAgbyaList.addAll(termList);
        adapter.notifyDataSetChanged();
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

    public void showAgbyaDetails(Agbya agbya) {
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        int fontSize = SettingsFragment.getFontSize(sharedPreferences);

        detailTitle.setText(agbya.getTitle());
        detailContent.setText(agbya.getContent().replace("*", "\n"));
        detailContent.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);

        if (agbya.getDescription() == null || agbya.getDescription().isBlank()) {
            prayLabel.setVisibility(View.GONE);
            detailDescription.setVisibility(View.GONE);
        } else {
            prayLabel.setVisibility(View.VISIBLE);
            detailDescription.setVisibility(View.VISIBLE);
            detailDescription.setText(agbya.getDescription());
            detailDescription.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
        }

        // UX: Lock the UI to Focus Mode
        recyclerView.setVisibility(View.GONE);
        filterCard.setVisibility(View.GONE);
        termTabLayout.setVisibility(View.GONE);
//        toolbar.setTitle(agbya.getTitle());
        appBarLayout.setExpanded(false, true);
        detailsView.setVisibility(View.VISIBLE);
    }

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (detailsView.getVisibility() == View.VISIBLE) {
                    // UX: Restore the UI state
                    detailsView.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                    filterCard.setVisibility(View.VISIBLE);
                    termTabLayout.setVisibility(View.VISIBLE);
//                    toolbar.setTitle(getString(R.string.agbya_title));
                    appBarLayout.setExpanded(true, true);
                } else {
                    setEnabled(false);
                    onBackPressed();
                }
            }
        });
    }

    private void fetchAgbyaData(int level, int yearNumber) {
        progressBar.setVisibility(View.VISIBLE);
        FirebaseHelper.getAgbyaDatabase().whereEqualTo("yearNumber", yearNumber)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    fullAgbyaList.clear();
                    OfflineLessonCache localCache = OfflineLessonCache.getInstance(this);
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        try {
                            localCache.saveDocument("agbya", document.getId(), document.getData());
                            Agbya agbya = document.toObject(Agbya.class);
                            if (agbya != null && agbya.getAgeLevel() != null && agbya.getAgeLevel().contains(level)) fullAgbyaList.add(agbya);
                        } catch (Exception e) {
                            Log.e("AgbyaActivity", "Error parsing/caching Agbya: " + e.getMessage());
                        }
                    }
                    Collections.sort(fullAgbyaList, (s1, s2) -> {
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
                    Log.w("AgbyaActivity", "Network fetch failed; loading locally cached Agbya", e);
                    fullAgbyaList.clear();
                    fullAgbyaList.addAll(OfflineLessonCache.getInstance(this)
                            .getLessons("agbya", level, yearNumber, Agbya.class));
                    Collections.sort(fullAgbyaList, (s1, s2) -> {
                        try {
                            int num1 = Integer.parseInt(s1.getTitle().split("-")[0].trim());
                            int num2 = Integer.parseInt(s2.getTitle().split("-")[0].trim());
                            return Integer.compare(num1, num2);
                        } catch (Exception ex) { return 0; }
                    });
                    filterByTerm(termTabLayout.getSelectedTabPosition() + 1);
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, fullAgbyaList.isEmpty()
                            ? "لا توجد دروس محفوظة لهذا المستوى. اتصل بالإنترنت لتحميلها أولاً."
                            : "يتم عرض الدروس المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
                });
    }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }
}