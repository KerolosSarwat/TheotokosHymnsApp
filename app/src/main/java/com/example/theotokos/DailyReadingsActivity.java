package com.example.theotokos;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Html;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

public class DailyReadingsActivity extends AppCompatActivity {
    private TextView copticDateView;
    private TextView gregorianDateView;
    private TextView titleView;
    private TextView periodView;
    private TextView statusView;
    private LinearLayout contentLayout;
    private Button retryButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_daily_readings);

        copticDateView = findViewById(R.id.dailyReadingsCopticDate);
        gregorianDateView = findViewById(R.id.dailyReadingsGregorianDate);
        titleView = findViewById(R.id.dailyReadingsTitle);
        periodView = findViewById(R.id.dailyReadingsPeriod);
        statusView = findViewById(R.id.dailyReadingsStatus);
        contentLayout = findViewById(R.id.dailyReadingsContent);
        retryButton = findViewById(R.id.dailyReadingsRetry);

        ImageButton back = findViewById(R.id.dailyReadingsBack);
        back.setOnClickListener(v -> finish());
        retryButton.setOnClickListener(v -> loadReadings());

        loadReadings();
    }

    private void loadReadings() {
        statusView.setVisibility(View.VISIBLE);
        statusView.setText("جارٍ تحميل قراءات اليوم...");
        retryButton.setVisibility(View.GONE);
        contentLayout.removeAllViews();

        DailyReadingsClient.fetchToday(this, new DailyReadingsClient.Callback() {
            @Override
            public void onSuccess(JSONObject readings, String gregorianDate) {
                renderReadings(readings);
            }

            @Override
            public void onError(String message) {
                statusView.setText(message);
                retryButton.setVisibility(View.VISIBLE);
            }
        });
    }

    private void renderReadings(JSONObject data) {
        copticDateView.setText(DailyReadingsClient.getCopticDateText(data));
        gregorianDateView.setText(DailyReadingsClient.getTodayGregorianDisplay());

        String title = data.optString("title", "").trim();
        titleView.setText(title.isEmpty() || "null".equals(title) ? "قراءات اليوم" : title);

        String period = data.optString("periodInfo", "").trim();
        if (!period.isEmpty() && !"null".equals(period)) {
            periodView.setText(period);
            periodView.setVisibility(View.VISIBLE);
        } else {
            periodView.setVisibility(View.GONE);
        }

        contentLayout.removeAllViews();
        JSONArray sections = data.optJSONArray("sections");
        if (sections == null || sections.length() == 0) {
            statusView.setText("لا توجد قراءات مسجلة لهذا اليوم.");
            statusView.setVisibility(View.VISIBLE);
            return;
        }

        statusView.setVisibility(View.GONE);
        for (int i = 0; i < sections.length(); i++) {
            JSONObject section = sections.optJSONObject(i);
            if (section != null) renderSection(section);
        }
    }

    private void renderSection(JSONObject section) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(14);
        card.setLayoutParams(cardParams);
        card.setRadius(dp(16));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(Color.rgb(232, 225, 220));
        card.setCardBackgroundColor(Color.WHITE);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(16));
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        String sectionTitle = section.optString("title", "").trim();
        if (!sectionTitle.isEmpty()) {
            TextView heading = makeText(sectionTitle, 19, Color.rgb(139, 21, 56), true);
            heading.setPadding(0, 0, 0, dp(10));
            body.addView(heading);
        }

        JSONArray subsections = section.optJSONArray("subSections");
        if (subsections != null) {
            for (int i = 0; i < subsections.length(); i++) {
                JSONObject subsection = subsections.optJSONObject(i);
                if (subsection != null) renderSubsection(body, subsection);
            }
        }

        card.addView(body);
        contentLayout.addView(card);
    }

    private void renderSubsection(LinearLayout parent, JSONObject subsection) {
        String subsectionTitle = subsection.optString("title", "").trim();
        String introduction = subsection.optString("introduction", "").trim();

        if (!subsectionTitle.isEmpty() && !"null".equals(subsectionTitle)) {
            TextView heading = makeText(subsectionTitle, 16, Color.rgb(60, 55, 52), true);
            heading.setPadding(0, dp(8), 0, dp(5));
            parent.addView(heading);
        }
        if (!introduction.isEmpty() && !"null".equals(introduction)) {
            parent.addView(makeText(introduction, 14, Color.rgb(100, 94, 90), false));
        }

        JSONArray readings = subsection.optJSONArray("readings");
        if (readings == null) return;
        for (int i = 0; i < readings.length(); i++) {
            JSONObject reading = readings.optJSONObject(i);
            if (reading != null) renderReading(parent, reading);
        }
    }

    private void renderReading(LinearLayout parent, JSONObject reading) {
        String readingTitle = reading.optString("title", "").trim();
        if (!readingTitle.isEmpty() && !"null".equals(readingTitle)) {
            TextView heading = makeText(readingTitle, 15, Color.rgb(139, 21, 56), true);
            heading.setPadding(0, dp(8), 0, dp(5));
            parent.addView(heading);
        }

        String introduction = reading.optString("introduction", "").trim();
        if (!introduction.isEmpty() && !"null".equals(introduction)) {
            parent.addView(makeText(introduction, 14, Color.rgb(70, 66, 63), false));
        }

        String html = reading.optString("html", "").trim();
        if (!html.isEmpty() && !"null".equals(html)) {
            TextView story = makeText("", 15, Color.rgb(45, 43, 41), false);
            story.setText(Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT));
            parent.addView(story);
        }

        JSONArray passages = reading.optJSONArray("passages");
        if (passages != null) {
            for (int i = 0; i < passages.length(); i++) {
                JSONObject passage = passages.optJSONObject(i);
                if (passage != null) renderPassage(parent, passage);
            }
        }

        String conclusion = reading.optString("conclusion", "").trim();
        if (!conclusion.isEmpty() && !"null".equals(conclusion)) {
            TextView end = makeText(conclusion, 14, Color.rgb(70, 66, 63), false);
            end.setPadding(0, dp(5), 0, dp(4));
            parent.addView(end);
        }

        View divider = new View(this);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dividerParams.topMargin = dp(9);
        dividerParams.bottomMargin = dp(6);
        divider.setLayoutParams(dividerParams);
        divider.setBackgroundColor(Color.rgb(239, 235, 231));
        parent.addView(divider);
    }

    private void renderPassage(LinearLayout parent, JSONObject passage) {
        String book = passage.optString("bookTranslation", "").trim();
        String reference = passage.optString("ref", "").trim();
        String headingText = (book + " " + reference).trim();
        if (!headingText.isEmpty()) {
            TextView referenceView = makeText(headingText, 13, Color.rgb(139, 21, 56), true);
            referenceView.setPadding(0, dp(4), 0, dp(4));
            parent.addView(referenceView);
        }

        JSONArray verses = passage.optJSONArray("verses");
        if (verses == null) return;
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < verses.length(); i++) {
            JSONObject verse = verses.optJSONObject(i);
            if (verse == null) continue;
            String verseText = verse.optString("text", "").trim();
            if (verseText.isEmpty()) continue;
            if (text.length() > 0) text.append("\n");
            text.append(verseText);
        }
        if (text.length() > 0) {
            TextView versesView = makeText(text.toString(), 15, Color.rgb(40, 39, 37), false);
            versesView.setLineSpacing(dp(5), 1f);
            parent.addView(versesView);
        }
    }

    private TextView makeText(String text, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setGravity(Gravity.END);
        view.setTextDirection(View.TEXT_DIRECTION_RTL);
        view.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        view.setLineSpacing(dp(3), 1f);
        view.setTextIsSelectable(true);
        return view;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
