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
import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AgbyaActivity extends BaseActivity {
    private final SupabaseLessonClient client = new SupabaseLessonClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<JSONObject> years = new ArrayList<>(), classes = new ArrayList<>();
    private final List<Agbya> visibleLessons = new ArrayList<>();
    private RecyclerView recyclerView;
    private AgbyaAdapter adapter;
    private AutoCompleteTextView yearPicker, classPicker;
    private TabLayout termTabs;
    private ProgressBar progress;
    private View detailsView, filterCard;
    private TextView detailTitle, detailDescription, detailContent, prayLabel;
    private AppBarLayout appBar;
    private AgbyaPrayerReader reader;
    private String yearId = "", classId = "";
    private int selectedTerm = 1, requestId = 0;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_agbya);
        EdgeToEdge.enable(this);
        if (getSupportActionBar() != null) getSupportActionBar().hide();
        bindViews();
        setupTabs();
        setupModes();
        setupBack();
        loadFilters();
    }

    private void bindViews() {
        recyclerView = findViewById(R.id.agbyaRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AgbyaAdapter(visibleLessons, this);
        recyclerView.setAdapter(adapter);
        progress = findViewById(R.id.progressBar2);
        yearPicker = findViewById(R.id.spCurriculumYear);
        classPicker = findViewById(R.id.spStudentLevel);
        termTabs = findViewById(R.id.termTabLayout);
        filterCard = findViewById(R.id.filterCard);
        detailsView = findViewById(R.id.detailsView);
        detailTitle = findViewById(R.id.detailTitle);
        detailDescription = findViewById(R.id.detailDescription);
        detailContent = findViewById(R.id.detailContent);
        prayLabel = findViewById(R.id.pray);
        appBar = findViewById(R.id.appBarLayout);
        yearPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        classPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        yearPicker.setOnItemClickListener((p,v,pos,id) -> { yearId=years.get(pos).optString("id"); loadLessons(); });
        classPicker.setOnItemClickListener((p,v,pos,id) -> { classId=classes.get(pos).optString("id"); loadLessons(); });
    }

    private void setupTabs() {
        termTabs.addTab(termTabs.newTab().setText("الترم الأول"));
        termTabs.addTab(termTabs.newTab().setText("الترم الثاني"));
        termTabs.addTab(termTabs.newTab().setText("الترم الثالث"));
        termTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { selectedTerm=tab.getPosition()+1; loadLessons(); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    /** Switches between the class curriculum (default) and the prayer reader. */
    private void setupModes() {
        reader = new AgbyaPrayerReader(findViewById(R.id.prayerReader));
        TabLayout modes = findViewById(R.id.modeTabLayout);
        modes.addTab(modes.newTab().setText("المنهج"), true);
        modes.addTab(modes.newTab().setText("الصلوات"));
        modes.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { showPrayers(tab.getPosition() == 1); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void showPrayers(boolean prayers) {
        int curriculum = prayers ? View.GONE : View.VISIBLE;
        detailsView.setVisibility(View.GONE);
        filterCard.setVisibility(curriculum);
        termTabs.setVisibility(curriculum);
        recyclerView.setVisibility(curriculum);
        reader.setVisible(prayers);
    }

    private void loadFilters() {
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                JSONArray yearRows = client.loadYears();
                JSONArray classRows = client.loadClasses();
                OfflineLessonCache cache = OfflineLessonCache.getInstance(this);
                cache.save("years|AGBYA", yearRows);
                cache.save("classes|AGBYA", classRows);
                applyFilters(yearRows, classRows, false);
            } catch (Exception networkError) {
                JSONArray yearRows = OfflineLessonCache.getInstance(this).get("years|AGBYA");
                JSONArray classRows = OfflineLessonCache.getInstance(this).get("classes|AGBYA");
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
        if(yearId.isEmpty()||classId.isEmpty()) return;
        final int id=++requestId;
        final String cacheKey="lessons|AGBYA|"+classId+"|"+yearId+"|"+termCode(selectedTerm);
        final int term=selectedTerm;
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            boolean fromCache=false;
            JSONArray rows;
            try {
                rows=client.loadLessons("AGBYA",classId,yearId,termCode(term));
                OfflineLessonCache.getInstance(this).save(cacheKey,rows);
            } catch(Exception networkError) {
                rows=OfflineLessonCache.getInstance(this).get(cacheKey);
                fromCache=true;
                if(rows==null) {
                    if(id==requestId) showError(networkError);
                    return;
                }
            }
            List<Agbya> loaded=new ArrayList<>();
            try {
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i);Agbya item=new Agbya();
                    item.setTitle(row.optString("title",""));item.setContent(row.optString("content",""));
                    item.setDescription(row.optString("description",""));item.setTerm(term);loaded.add(item);
                }
            } catch(Exception parseError) {
                if(id==requestId) showError(parseError);
                return;
            }
            final boolean cached=fromCache;
            runOnUiThread(() -> {
                if(id!=requestId||isFinishing()||isDestroyed())return;
                visibleLessons.clear();visibleLessons.addAll(loaded);adapter.notifyDataSetChanged();progress.setVisibility(View.GONE);
                if(cached) Toast.makeText(this,"يتم عرض الصلوات المحفوظة بدون إنترنت",Toast.LENGTH_LONG).show();
                else if(loaded.isEmpty())Toast.makeText(this,"لا توجد صلوات منشورة لهذا الاختيار حالياً.",Toast.LENGTH_SHORT).show();
            });
        });
    }

    private String termCode(int term){return term==1?"first":term==2?"second":"third";}
    private void showError(Exception e){runOnUiThread(()->{progress.setVisibility(View.GONE);Toast.makeText(this,"تعذر تحميل الأجبية: "+e.getMessage(),Toast.LENGTH_LONG).show();});}

    public void showAgbyaDetails(Agbya item) {
        SharedPreferences prefs=PreferenceManager.getDefaultSharedPreferences(this);
        int fontSize=SettingsFragment.getFontSize(prefs);
        detailTitle.setText(item.getTitle());
        detailContent.setText(item.getContent()==null?"":item.getContent().replace("*","\n"));
        detailContent.setTextSize(TypedValue.COMPLEX_UNIT_SP,fontSize);
        if(item.getDescription()==null||item.getDescription().isBlank()){
            prayLabel.setVisibility(View.GONE);detailDescription.setVisibility(View.GONE);
        }else{
            prayLabel.setText("المرجع:");
            prayLabel.setVisibility(View.VISIBLE);detailDescription.setVisibility(View.VISIBLE);
            detailDescription.setText(item.getDescription());detailDescription.setTextSize(TypedValue.COMPLEX_UNIT_SP,fontSize);
        }
        recyclerView.setVisibility(View.GONE);filterCard.setVisibility(View.GONE);termTabs.setVisibility(View.GONE);findViewById(R.id.modeTabLayout).setVisibility(View.GONE);
        appBar.setExpanded(false,true);detailsView.setVisibility(View.VISIBLE);
    }

    private void setupBack(){
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){
                if(detailsView.getVisibility()==View.VISIBLE){
                    detailsView.setVisibility(View.GONE);recyclerView.setVisibility(View.VISIBLE);
                    filterCard.setVisibility(View.VISIBLE);termTabs.setVisibility(View.VISIBLE);findViewById(R.id.modeTabLayout).setVisibility(View.VISIBLE);appBar.setExpanded(true,true);
                }else{setEnabled(false);AgbyaActivity.super.onBackPressed();}
            }
        });
    }
    @Override protected void onDestroy(){requestId++;executor.shutdownNow();super.onDestroy();}
    @Override protected int getNavigationMenuItemId(){return R.id.nav_agbya;}
}
