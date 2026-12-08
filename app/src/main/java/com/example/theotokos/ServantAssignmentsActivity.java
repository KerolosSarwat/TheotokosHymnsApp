package com.example.theotokos;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ServantAssignmentsActivity extends AppCompatActivity {
    private SupabaseAuthClient api;
    private Spinner servantSpinner;
    private LinearLayout stagesContainer;
    private Button saveButton;
    private ProgressBar progressBar;
    private TextView statusText;
    private final List<JSONObject> servants = new ArrayList<>();
    private final List<JSONObject> stages = new ArrayList<>();
    private final Map<String, Boolean> savedAssignments = new HashMap<>();
    private final List<CheckBox> stageChecks = new ArrayList<>();
    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User user = DataCache.getInstance(this).getUser();
        if (user == null || !user.isAdmin()) {
            Toast.makeText(this, "هذه الصفحة للمسؤول العام فقط", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        api = new SupabaseAuthClient(this);
        setTitle("توزيع المراحل على الخدام");
        buildLayout();
        loadData();
    }

    private void buildLayout() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(28));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("إدارة الخدام والمراحل");
        title.setTextSize(22);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView description = new TextView(this);
        description.setText("اختر الخادم ثم حدد مرحلة واحدة أو أكثر. الخادم غير المفعّل لن يستطيع تسجيل الحضور حتى يتم تفعيل حسابه وملف الخادم.");
        description.setTextSize(14);
        description.setPadding(0, dp(8), 0, dp(18));
        root.addView(description);

        TextView servantLabel = new TextView(this);
        servantLabel.setText("الخادم");
        servantLabel.setTypeface(null, Typeface.BOLD);
        root.addView(servantLabel);

        servantSpinner = new Spinner(this);
        root.addView(servantSpinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        TextView stagesLabel = new TextView(this);
        stagesLabel.setText("المراحل المسموح بها");
        stagesLabel.setTextSize(17);
        stagesLabel.setTypeface(null, Typeface.BOLD);
        stagesLabel.setPadding(0, dp(20), 0, dp(8));
        root.addView(stagesLabel);

        stagesContainer = new LinearLayout(this);
        stagesContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(stagesContainer);

        statusText = new TextView(this);
        statusText.setTextSize(13);
        statusText.setPadding(0, dp(12), 0, dp(8));
        root.addView(statusText);

        progressBar = new ProgressBar(this);
        progressBar.setVisibility(ProgressBar.GONE);
        root.addView(progressBar);

        saveButton = new Button(this);
        saveButton.setText("حفظ التوزيع");
        root.addView(saveButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));
        saveButton.setOnClickListener(v -> saveAssignments());

        scroll.addView(root);
        setContentView(scroll);
    }

    private void loadData() {
        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray servantRows = api.loadAdminServants();
                JSONArray stageRows = api.loadAdminStages();
                JSONArray assignmentRows = api.loadAdminAssignments();

                List<JSONObject> loadedServants = new ArrayList<>();
                for (int i = 0; i < servantRows.length(); i++) {
                    JSONObject row = servantRows.getJSONObject(i);
                    loadedServants.add(row);
                }

                List<JSONObject> loadedStages = new ArrayList<>();
                for (int i = 0; i < stageRows.length(); i++) {
                    JSONObject stage = stageRows.optJSONObject(i);
                    if (stage != null && !stage.optString("id", "").isEmpty()) loadedStages.add(stage);
                }

                Map<String, Boolean> assignments = new HashMap<>();
                for (int i = 0; i < assignmentRows.length(); i++) {
                    JSONObject row = assignmentRows.getJSONObject(i);
                    String key = row.optString("servant_id") + "|" + row.optString("stage_id");
                    assignments.put(key, row.optBoolean("is_active", false));
                }

                runOnUiThread(() -> {
                    servants.clear();
                    servants.addAll(loadedServants);
                    stages.clear();
                    stages.addAll(loadedStages);
                    savedAssignments.clear();
                    savedAssignments.putAll(assignments);
                    bindServants();
                    renderStages();
                    setBusy(false);
                    if (servants.isEmpty()) statusText.setText("لا يوجد خدام مفعّلون بملف الخادم.");
                    else if (stages.isEmpty()) statusText.setText("لم يتم العثور على مراحل طلاب في قاعدة البيانات.");
                    else statusText.setText("تم تحميل البيانات. اختر المراحل ثم اضغط حفظ.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    setBusy(false);
                    statusText.setText("تعذر تحميل البيانات: " + error.getMessage());
                    Toast.makeText(this, "فشل تحميل بيانات التوزيع", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void bindServants() {
        List<String> names = new ArrayList<>();
        for (JSONObject servant : servants) {
            String label = servant.optString("full_name", "خادم بدون اسم");
            if (!servant.optBoolean("is_active", false)) {
                label += " (غير مفعّل)";
            }
            names.add(label);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        servantSpinner.setAdapter(adapter);
        servantSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent,
                                                  android.view.View view, int position, long id) {
                renderStages();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
    }

    private void renderStages() {
        stagesContainer.removeAllViews();
        stageChecks.clear();
        if (servants.isEmpty()) return;
        int selectedPosition = servantSpinner.getSelectedItemPosition();
        if (selectedPosition < 0 || selectedPosition >= servants.size()) return;
        String servantId = servants.get(selectedPosition).optString("id");
        for (JSONObject stage : stages) {
            String stageId = stage.optString("id", "");
            CheckBox check = new CheckBox(this);
            check.setText(stage.optString("name", ""));
            check.setTextSize(16);
            check.setPadding(dp(4), dp(6), dp(4), dp(6));
            check.setChecked(savedAssignments.getOrDefault(servantId + "|" + stageId, false));
            stagesContainer.addView(check);
            stageChecks.add(check);
        }
    }

    private void saveAssignments() {
        if (loading) return;
        if (servants.isEmpty() || stages.isEmpty()) {
            Toast.makeText(this, "لا توجد بيانات كافية للحفظ", Toast.LENGTH_SHORT).show();
            return;
        }
        int selectedPosition = servantSpinner.getSelectedItemPosition();
        if (selectedPosition < 0 || selectedPosition >= servants.size()) return;
        String servantId = servants.get(selectedPosition).optString("id");
        Map<String, Boolean> changes = new HashMap<>();
        for (int i = 0; i < stages.size(); i++) {
            changes.put(stages.get(i).optString("id"), stageChecks.get(i).isChecked());
        }

        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray payload = new JSONArray();
                for (JSONObject stage : stages) {
                    String stageId = stage.optString("id");
                    JSONObject assignment = new JSONObject();
                    assignment.put("servant_id", servantId);
                    assignment.put("stage_id", stageId);
                    // Keep the existing text value populated for compatibility; reads use stage_id only.
                    assignment.put("stage", stage.optString("name"));
                    assignment.put("is_active", changes.get(stageId));
                    payload.put(assignment);
                }
                api.saveAdminAssignments(payload);
                runOnUiThread(() -> {
                    for (JSONObject stage : stages) {
                        String stageId = stage.optString("id");
                        savedAssignments.put(servantId + "|" + stageId, changes.get(stageId));
                    }
                    setBusy(false);
                    statusText.setText("تم حفظ توزيع المراحل بنجاح.");
                    Toast.makeText(this, "تم حفظ التوزيع", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    setBusy(false);
                    statusText.setText("لم يكتمل الحفظ: " + error.getMessage());
                    Toast.makeText(this, "تعذر حفظ التوزيع", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void setBusy(boolean busy) {
        loading = busy;
        progressBar.setVisibility(busy ? ProgressBar.VISIBLE : ProgressBar.GONE);
        saveButton.setEnabled(!busy);
        servantSpinner.setEnabled(!busy);
        for (CheckBox check : stageChecks) check.setEnabled(!busy);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
