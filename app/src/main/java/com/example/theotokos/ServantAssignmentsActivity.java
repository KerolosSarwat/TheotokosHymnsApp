package com.example.theotokos;

import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ServantAssignmentsActivity extends AppCompatActivity {
    private static final int MAROON = Color.rgb(111, 3, 3);
    private static final int PAGE = Color.rgb(247, 247, 249);
    private static final int INK = Color.rgb(42, 43, 48);
    private static final int MUTED = Color.rgb(116, 119, 128);
    private SupabaseAuthClient api;
    private Spinner servantSpinner;
    private LinearLayout stagesContainer;
    private Button saveButton;
    private ProgressBar progressBar;
    private TextView statusText, selectedCount, servantSummary, stageSummary;
    private final List<JSONObject> servants = new ArrayList<>();
    private final List<JSONObject> stages = new ArrayList<>();
    private final Map<String, Boolean> savedAssignments = new HashMap<>();
    private final List<CheckBox> stageChecks = new ArrayList<>();
    private boolean loading = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User user = DataCache.getInstance(this).getUser();
        if (user == null || !user.isAdmin()) {
            Toast.makeText(this, "هذه الصفحة للمسؤول العام فقط", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        api = new SupabaseAuthClient(this);
        setTitle("إسناد المراحل للخدام");
        buildLayout();
        loadData();
    }

    private void buildLayout() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(PAGE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(28));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout hero = card(MAROON, 20);
        TextView eyebrow = text("إدارة فريق الخدمة", 12, Color.rgb(255, 220, 220), false);
        hero.addView(eyebrow);
        TextView title = text("إسناد المراحل للخدام", 23, Color.WHITE, true);
        title.setPadding(0, dp(5), 0, dp(5));
        hero.addView(title);
        TextView description = text("حدد المراحل التي يتولى كل خادم خدمتها، وراجع التوزيع قبل الحفظ.", 13, Color.rgb(255, 235, 235), false);
        hero.addView(description);
        root.addView(hero, params(-1, -2, 0, 0, 0, 14));

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        servantSummary = text("الخدام\n—", 14, INK, true);
        stageSummary = text("المراحل\n—", 14, INK, true);
        stats.addView(statCard(servantSummary), new LinearLayout.LayoutParams(0, dp(76), 1));
        stats.addView(statCard(stageSummary), new LinearLayout.LayoutParams(0, dp(76), 1));
        root.addView(stats, params(-1, -2, 0, 0, 0, 14));

        LinearLayout chooseCard = card(Color.WHITE, 16);
        sectionTitle(chooseCard, "١. اختر الخادم", "اختر اسم الخادم لعرض المراحل المسندة إليه.");
        servantSpinner = new Spinner(this);
        chooseCard.addView(servantSpinner, params(-1, dp(52), 0, 8, 0, 0));
        root.addView(chooseCard, params(-1, -2, 0, 0, 0, 12));

        LinearLayout stagesCard = card(Color.WHITE, 16);
        sectionTitle(stagesCard, "٢. المراحل المسندة", "يمكن اختيار أكثر من مرحلة للخادم نفسه.");
        selectedCount = text("المراحل المختارة: 0", 13, MAROON, true);
        selectedCount.setPadding(0, 0, 0, dp(8));
        stagesCard.addView(selectedCount);
        stagesContainer = new LinearLayout(this);
        stagesContainer.setOrientation(LinearLayout.VERTICAL);
        stagesCard.addView(stagesContainer);
        root.addView(stagesCard, params(-1, -2, 0, 0, 0, 12));

        LinearLayout footer = card(Color.WHITE, 16);
        statusText = text("جاري تحميل البيانات...", 13, MUTED, false);
        footer.addView(statusText);
        progressBar = new ProgressBar(this);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = params(-2, dp(4), 0, 10, 0, 0);
        footer.addView(progressBar, progressParams);
        saveButton = new Button(this);
        saveButton.setText("حفظ توزيع المراحل");
        saveButton.setTextColor(Color.WHITE);
        saveButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MAROON));
        saveButton.setTypeface(null, Typeface.BOLD);
        footer.addView(saveButton, params(-1, dp(52), 0, 14, 0, 0));
        saveButton.setOnClickListener(v -> saveAssignments());
        root.addView(footer, params(-1, -2, 0, 0, 0, 0));

        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout card(int color, int radius) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        box.setBackground(bg);
        box.setElevation(dp(2));
        return box;
    }

    private View statCard(TextView value) {
        LinearLayout box = card(Color.WHITE, 14);
        box.addView(value);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(76), 1);
        p.setMargins(dp(3), 0, dp(3), 0);
        box.setLayoutParams(p);
        return box;
    }

    private void sectionTitle(LinearLayout parent, String title, String subtitle) {
        TextView t = text(title, 17, INK, true);
        parent.addView(t);
        TextView s = text(subtitle, 12, MUTED, false);
        s.setPadding(0, dp(3), 0, dp(12));
        parent.addView(s);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(GravityCompat.END);
        t.setFontFeatureSettings("kern");
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private LinearLayout.LayoutParams params(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void loadData() {
        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray servantRows = api.loadAdminServants();
                JSONArray stageRows = api.loadAdminStages();
                JSONArray assignmentRows = api.loadAdminAssignments();
                List<JSONObject> loadedServants = new ArrayList<>();
                List<JSONObject> loadedStages = new ArrayList<>();
                for (int i = 0; i < servantRows.length(); i++) loadedServants.add(servantRows.getJSONObject(i));
                for (int i = 0; i < stageRows.length(); i++) {
                    JSONObject stage = stageRows.optJSONObject(i);
                    if (stage != null && !stage.optString("id", "").isEmpty()) loadedStages.add(stage);
                }
                Map<String, Boolean> assignments = new HashMap<>();
                for (int i = 0; i < assignmentRows.length(); i++) {
                    JSONObject row = assignmentRows.getJSONObject(i);
                    assignments.put(row.optString("servant_id") + "|" + row.optString("stage_id"),
                            row.optBoolean("is_active", false));
                }
                runOnUiThread(() -> {
                    servants.clear(); servants.addAll(loadedServants);
                    stages.clear(); stages.addAll(loadedStages);
                    savedAssignments.clear(); savedAssignments.putAll(assignments);
                    bindServants();
                    renderStages();
                    servantSummary.setText("الخدام\n" + servants.size());
                    stageSummary.setText("المراحل\n" + stages.size());
                    setBusy(false);
                    if (servants.isEmpty()) statusText.setText("لا يوجد خدام بملف الخادم.");
                    else if (stages.isEmpty()) statusText.setText("لم يتم العثور على مراحل نشطة.");
                    else statusText.setText("تم تحميل البيانات. اختر الخادم ثم حدّد مراحله.");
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
            if (!servant.optBoolean("is_active", false)) label += " • غير مفعّل";
            names.add(label);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        servantSpinner.setAdapter(adapter);
        servantSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) { renderStages(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
    }

    private void renderStages() {
        if (stagesContainer == null) return;
        stagesContainer.removeAllViews();
        stageChecks.clear();
        if (servants.isEmpty()) return;
        int position = servantSpinner.getSelectedItemPosition();
        if (position < 0 || position >= servants.size()) return;
        String servantId = servants.get(position).optString("id");
        for (JSONObject stage : stages) {
            String stageId = stage.optString("id", "");
            CheckBox check = new CheckBox(this);
            check.setText(stage.optString("name", "مرحلة"));
            check.setTextSize(15);
            check.setTextColor(INK);
            check.setPadding(dp(8), dp(9), dp(8), dp(9));
            check.setButtonTintList(android.content.res.ColorStateList.valueOf(MAROON));
            check.setChecked(savedAssignments.getOrDefault(servantId + "|" + stageId, false));
            check.setOnCheckedChangeListener((button, checked) -> updateSelectedCount());
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(Color.rgb(250, 249, 250));
            rowBg.setCornerRadius(dp(10));
            check.setBackground(rowBg);
            LinearLayout.LayoutParams rowParams = params(-1, -2, 0, 3, 0, 3);
            stagesContainer.addView(check, rowParams);
            stageChecks.add(check);
        }
        updateSelectedCount();
    }

    private void updateSelectedCount() {
        int count = 0;
        for (CheckBox check : stageChecks) if (check.isChecked()) count++;
        if (selectedCount != null) selectedCount.setText("المراحل المختارة: " + count);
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
        for (int i = 0; i < stages.size(); i++) changes.put(stages.get(i).optString("id"), stageChecks.get(i).isChecked());
        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray payload = new JSONArray();
                for (JSONObject stage : stages) {
                    String stageId = stage.optString("id");
                    JSONObject assignment = new JSONObject();
                    assignment.put("servant_id", servantId);
                    assignment.put("stage_id", stageId);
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
        if (progressBar != null) progressBar.setVisibility(busy ? ProgressBar.VISIBLE : ProgressBar.GONE);
        if (saveButton != null) saveButton.setEnabled(!busy);
        if (servantSpinner != null) servantSpinner.setEnabled(!busy);
        for (CheckBox check : stageChecks) check.setEnabled(!busy);
    }

    private static class GravityCompat {
        static final int END = android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL;
    }
}
