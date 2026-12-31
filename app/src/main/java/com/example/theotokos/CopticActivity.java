package com.example.theotokos;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ExpandableListView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CopticActivity extends BaseActivity {
    private ProgressBar progressBar;
    private ExpandableListView expandableListView;
    private AutoCompleteTextView spStudentLevel;
    private AutoCompleteTextView spCurriculumYear;
    private CustomExpandableListAdapter<Coptic> adapter;

    private final SupabaseCopticClient client = new SupabaseCopticClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<JSONObject> curriculumYears = new ArrayList<>();
    private final List<JSONObject> curriculumClasses = new ArrayList<>();
    private List<String> groupList;
    private Map<String, List<Coptic>> childMap;

    private String selectedYearId = "";
    private String selectedClassId = "";
    private String selectedClassName = "";
    private int requestId = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coptic);

        if (getSupportActionBar() != null) getSupportActionBar().hide();

        expandableListView = findViewById(R.id.expandableListView);
        progressBar = findViewById(R.id.progressBar2);
        spStudentLevel = findViewById(R.id.spStudentLevel);
        spCurriculumYear = findViewById(R.id.spCurriculumYear);

        spStudentLevel.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        spCurriculumYear.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));

        expandableListView.setOnChildClickListener((parent, view, groupPosition, childPosition, id) -> {
            Coptic lesson = adapter.getChild(groupPosition, childPosition);
            startActivity(new Intent(this, CopticLessonActivity.class)
                    .putExtra("coptic_lesson", lesson));
            return true;
        });

        setupTabs();
        loadCurriculumYears();
    }

    private void setupTabs() {
        CopticAlphabet.fill(findViewById(R.id.alphabetGrid));
        com.google.android.material.tabs.TabLayout tabs = findViewById(R.id.copticTabs);
        tabs.addTab(tabs.newTab().setText("الأبجدية (٣٢ حرفاً)"), true);
        tabs.addTab(tabs.newTab().setText("المفردات والدروس"));
        tabs.addOnTabSelectedListener(new com.google.android.material.tabs.TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(com.google.android.material.tabs.TabLayout.Tab tab) { showTab(tab.getPosition()); }
            @Override public void onTabUnselected(com.google.android.material.tabs.TabLayout.Tab tab) {}
            @Override public void onTabReselected(com.google.android.material.tabs.TabLayout.Tab tab) {}
        });
        showTab(0);
    }

    private void showTab(int position) {
        int lessons = position == 1 ? View.VISIBLE : View.GONE;
        findViewById(R.id.levelFilterCard).setVisibility(lessons);
        expandableListView.setVisibility(lessons);
        findViewById(R.id.alphabetPanel).setVisibility(position == 0 ? View.VISIBLE : View.GONE);
    }

    private void loadCurriculumYears() {
        executor.execute(() -> {
            try {
                JSONArray rows = client.loadYears();
                OfflineLessonCache.getInstance(this).save("years|COPTIC", rows);
                applyCurriculumYears(rows, false);
            } catch (Exception error) {
                JSONArray cached = OfflineLessonCache.getInstance(this).get("years|COPTIC");
                if (cached != null) applyCurriculumYears(cached, true);
                else showError(error);
            }
        });
    }

    private void applyCurriculumYears(JSONArray rows, boolean fromCache) {
        List<JSONObject> loaded = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                loaded.add(row);
                names.add(row.optString("name", ""));
            }
        } catch (Exception error) {
            showError(error);
            return;
        }

        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            curriculumYears.clear();
            curriculumYears.addAll(loaded);
            spCurriculumYear.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_dropdown_item, names));
            if (loaded.isEmpty()) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "لا توجد سنوات منهج قبطية متاحة حالياً.", Toast.LENGTH_LONG).show();
                return;
            }

            int selected = 0;
            for (int i = 0; i < loaded.size(); i++) {
                if (loaded.get(i).optString("id").equals(selectedYearId)) selected = i;
            }
            selectedYearId = loaded.get(selected).optString("id");
            spCurriculumYear.setText(names.get(selected), false);
            spCurriculumYear.setOnItemClickListener((parent, view, position, id) -> {
                selectedYearId = curriculumYears.get(position).optString("id");
                selectedClassId = "";
                loadCurriculumClasses();
            });
            if (fromCache) {
                Toast.makeText(this, "يتم استخدام سنوات المنهج المحفوظة بدون إنترنت.", Toast.LENGTH_SHORT).show();
            }
            loadCurriculumClasses();
        });
    }

    private void loadCurriculumClasses() {
        final String yearId = selectedYearId;
        executor.execute(() -> {
            try {
                JSONArray rows = client.loadClasses(yearId);
                OfflineLessonCache.getInstance(this).save("classes|COPTIC|" + yearId, rows);
                applyCurriculumClasses(rows, yearId, false);
            } catch (Exception error) {
                JSONArray cached = OfflineLessonCache.getInstance(this)
                        .get("classes|COPTIC|" + yearId);
                if (cached != null) applyCurriculumClasses(cached, yearId, true);
                else showError(error);
            }
        });
    }

    private void applyCurriculumClasses(JSONArray rows, String yearId, boolean fromCache) {
        List<JSONObject> loaded = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String id = row.optString("id");
                String name = row.optString("name");
                if (!id.isEmpty() && !name.isEmpty()) {
                    loaded.add(row);
                    names.add(name);
                }
            }
        } catch (Exception error) {
            showError(error);
            return;
        }

        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || !yearId.equals(selectedYearId)) return;
            curriculumClasses.clear();
            curriculumClasses.addAll(loaded);
            spStudentLevel.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_dropdown_item, names));
            if (loaded.isEmpty()) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "لا توجد فصول دراسية متاحة حالياً.", Toast.LENGTH_LONG).show();
                return;
            }

            int selected = 0;
            for (int i = 0; i < loaded.size(); i++) {
                if (loaded.get(i).optString("id").equals(selectedClassId)) selected = i;
            }
            selectedClassId = loaded.get(selected).optString("id");
            selectedClassName = names.get(selected);
            spStudentLevel.setText(selectedClassName, false);
            spStudentLevel.setOnItemClickListener((parent, view, position, id) -> {
                selectedClassId = curriculumClasses.get(position).optString("id");
                selectedClassName = curriculumClasses.get(position).optString("name");
                loadCopticLessons();
            });

            if (fromCache) {
                Toast.makeText(this, "يتم استخدام الفصول المحفوظة بدون إنترنت.", Toast.LENGTH_SHORT).show();
            }
            loadCopticLessons();
        });
    }

    private void loadCopticLessons() {
        if (selectedClassId.isEmpty() || selectedYearId.isEmpty()) return;
        final String classId = selectedClassId;
        final String yearId = selectedYearId;
        final int currentRequest = ++requestId;
        progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            String[] termCodes = {"first", "second", "third"};
            List<Coptic> allLessons = new ArrayList<>();
            List<String> unavailableTerms = new ArrayList<>();

            for (int term = 1; term <= 3; term++) {
                String cacheKey = "lessons|COPTIC|" + classId + "|" + yearId + "|" + termCodes[term - 1];
                JSONArray rows;
                try {
                    rows = client.loadLessons(classId, yearId, termCodes[term - 1]);
                    OfflineLessonCache.getInstance(this).save(cacheKey, rows);
                } catch (Exception error) {
                    rows = OfflineLessonCache.getInstance(this).get(cacheKey);
                    if (rows == null) {
                        unavailableTerms.add(termCodes[term - 1]);
                        continue;
                    }
                    unavailableTerms.add(termCodes[term - 1] + " (نسخة محفوظة)");
                }

                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row == null) continue;
                    Coptic lesson = parseLesson(row, term);
                    if (lesson != null) allLessons.add(lesson);
                }
            }

            final List<String> termsWithIssues = new ArrayList<>(unavailableTerms);
            runOnUiThread(() -> {
                if (currentRequest != requestId || isFinishing() || isDestroyed()
                        || !classId.equals(selectedClassId) || !yearId.equals(selectedYearId)) return;
                progressBar.setVisibility(View.GONE);
                prepareData(allLessons);
                adapter = new CustomExpandableListAdapter<>(this, groupList, childMap);
                expandableListView.setAdapter(adapter);
                for (int i = 0; i < groupList.size(); i++) {
                    if (!childMap.get(groupList.get(i)).isEmpty()) expandableListView.expandGroup(i);
                }
                if (allLessons.isEmpty()) {
                    Toast.makeText(this, termsWithIssues.isEmpty()
                                    ? "لا توجد دروس قبطية منشورة لهذا الفصل والسنة حتى الآن."
                                    : "تعذر تحميل محتوى المنهج. تعذر الوصول إلى: " + termsWithIssues,
                            Toast.LENGTH_LONG).show();
                } else if (!termsWithIssues.isEmpty()) {
                    Toast.makeText(this, "تم عرض المحتوى المتاح، لكن توجد مشكلة في: "
                            + termsWithIssues, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private Coptic parseLesson(JSONObject row, int term) {
        try {
            Coptic lesson = new Coptic();
            lesson.setId(row.optString("id"));
            lesson.setTitle(row.optString("title", ""));
            lesson.setDescription(row.optString("description", ""));
            lesson.setSortOrder(row.optInt("display_order", row.optInt("lesson_order", 0)));
            lesson.setTerm(term);

            List<CopticLessonItem> items = new ArrayList<>();
            JSONArray itemRows = row.optJSONArray("coptic_lesson_items");
            if (itemRows != null) {
                for (int i = 0; i < itemRows.length(); i++) {
                    JSONObject itemRow = itemRows.optJSONObject(i);
                    if (itemRow == null) continue;
                    JSONObject vocabulary = itemRow.optJSONObject("vocabulary");

                    CopticLessonItem item = new CopticLessonItem();
                    item.setId(itemRow.optString("id"));
                    item.setItemType(itemRow.optString("item_type", "text"));
                    item.setCopticText(firstNonEmpty(itemRow.optString("coptic_text", ""),
                            vocabulary == null ? "" : vocabulary.optString("coptic_text", "")));
                    item.setArabicText(firstNonEmpty(itemRow.optString("arabic_text", ""),
                            vocabulary == null ? "" : vocabulary.optString("arabic_meaning", "")));
                    item.setTransliteration(firstNonEmpty(itemRow.optString("transliteration", ""),
                            vocabulary == null ? "" : vocabulary.optString("transliteration", "")));
                    item.setPronunciation(firstNonEmpty(itemRow.optString("pronunciation", ""),
                            vocabulary == null ? "" : vocabulary.optString("pronunciation", "")));
                    item.setDescription(itemRow.optString("description", ""));

                    addMedia(item, itemRow.optJSONArray("item_media"));
                    if (vocabulary != null) {
                        addMedia(item, vocabulary.optJSONArray("vocabulary_media"));
                    }
                    items.add(item);
                }
            }
            lesson.setItems(items);
            return lesson;
        } catch (Exception error) {
            return null;
        }
    }

    private void addMedia(CopticLessonItem item, JSONArray rows) {
        if (rows == null) return;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            try {
                String url = client.publicMediaUrl(row.optString("storage_path", ""));
                if (!url.isEmpty()) {
                    item.addMedia(new CopticLessonItem.CopticMedia(
                            row.optString("media_type", ""),
                            url,
                            row.optString("alt_text", "")
                    ));
                }
            } catch (Exception ignored) {}
        }
    }

    private String firstNonEmpty(String first, String fallback) {
        return first == null || first.trim().isEmpty() ? fallback : first;
    }

    private void prepareData(List<Coptic> lessons) {
        groupList = new ArrayList<>();
        childMap = new HashMap<>();
        groupList.add("الترم الأول");
        groupList.add("الترم الثاني");
        groupList.add("الترم الثالث");
        for (int term = 1; term <= 3; term++) {
            List<Coptic> termLessons = new ArrayList<>();
            for (Coptic lesson : lessons) {
                if (lesson.getTerm() == term) termLessons.add(lesson);
            }
            childMap.put(groupList.get(term - 1), termLessons);
        }
    }

    private void showError(Exception error) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "تعذر تحميل منهج اللغة القبطية: "
                        + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        requestId++;
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected int getNavigationMenuItemId() { return R.id.nav_coptic; }
}
