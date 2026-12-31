package com.example.theotokos;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;
import androidx.preference.PreferenceManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Hour-by-hour prayer reader. Texts come from assets/agbya_hours.json. */
final class AgbyaPrayerReader {
    private static final int MIN_SP = 12, MAX_SP = 34, STEP_SP = 2;

    private final NestedScrollView root;
    private final TextView hourTitle, sectionTitle, sectionText, counter;
    private final MaterialButton next;
    private JSONArray sections = new JSONArray();
    private int section = 0;
    private int fontSize;

    AgbyaPrayerReader(NestedScrollView root) {
        this.root = root;
        Context context = root.getContext();
        hourTitle = root.findViewById(R.id.hourTitle);
        sectionTitle = root.findViewById(R.id.sectionTitle);
        sectionText = root.findViewById(R.id.sectionText);
        counter = root.findViewById(R.id.sectionCounter);
        next = root.findViewById(R.id.nextSection);
        fontSize = SettingsFragment.getFontSize(
                PreferenceManager.getDefaultSharedPreferences(context));

        root.findViewById(R.id.fontSmaller).setOnClickListener(v -> resize(-STEP_SP));
        root.findViewById(R.id.fontLarger).setOnClickListener(v -> resize(STEP_SP));
        root.findViewById(R.id.shortcutPsalms).setOnClickListener(v -> open("المزامير"));
        root.findViewById(R.id.shortcutGospel).setOnClickListener(v -> open("الإنجيل"));
        root.findViewById(R.id.shortcutAbsolution).setOnClickListener(v -> open("التحليل"));
        next.setOnClickListener(v -> show(section + 1));
        resize(0);
        loadHours(context);
    }

    void setVisible(boolean visible) {
        root.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void loadHours(Context context) {
        ChipGroup chips = root.findViewById(R.id.hourChips);
        try (InputStream in = context.getAssets().open("agbya_hours.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            JSONArray hours = new JSONObject(
                    new String(out.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("hours");
            for (int i = 0; i < hours.length(); i++) {
                JSONObject hour = hours.getJSONObject(i);
                Chip chip = (Chip) android.view.LayoutInflater.from(context)
                        .inflate(R.layout.view_agbya_hour_chip, chips, false);
                chip.setId(View.generateViewId());
                chip.setText(hour.optString("title"));
                chip.setOnClickListener(v -> select(hour));
                chips.addView(chip);
                if (i == 0) {
                    chip.setChecked(true);
                    select(hour);
                }
            }
        } catch (IOException | org.json.JSONException error) {
            sectionText.setText("تعذر تحميل الصلوات.");
            next.setVisibility(View.GONE);
        }
    }

    private void select(JSONObject hour) {
        hourTitle.setText(hour.optString("title"));
        JSONArray loaded = hour.optJSONArray("sections");
        sections = loaded == null ? new JSONArray() : loaded;
        show(0);
    }

    private void open(String title) {
        for (int i = 0; i < sections.length(); i++) {
            if (title.equals(sections.optJSONObject(i).optString("title"))) {
                show(i);
                return;
            }
        }
    }

    private void show(int index) {
        if (index < 0 || index >= sections.length()) return;
        section = index;
        JSONObject current = sections.optJSONObject(index);
        String text = current.optString("text");
        sectionTitle.setText(current.optString("title"));
        sectionText.setText(text.isEmpty() ? "لم يُضف نص هذا القسم بعد." : text);
        counter.setText("القسم " + (index + 1) + " من " + sections.length());
        boolean hasNext = index + 1 < sections.length();
        next.setVisibility(hasNext ? View.VISIBLE : View.GONE);
        if (hasNext) next.setText(sections.optJSONObject(index + 1).optString("title"));
    }

    private void resize(int delta) {
        fontSize = Math.max(MIN_SP, Math.min(MAX_SP, fontSize + delta));
        sectionText.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
    }
}
