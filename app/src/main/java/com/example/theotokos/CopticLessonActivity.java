package com.example.theotokos;

import android.media.MediaPlayer;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class CopticLessonActivity extends BaseActivity {
    private final List<MediaPlayer> players = new ArrayList<>();
    private LinearLayout itemsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coptic_lesson);
        if (getSupportActionBar() != null) getSupportActionBar().hide();

        TextView title = findViewById(R.id.tvCopticLessonTitle);
        TextView description = findViewById(R.id.tvCopticLessonDescription);
        itemsContainer = findViewById(R.id.llCopticLessonItems);

        Coptic lesson = (Coptic) getIntent().getSerializableExtra("coptic_lesson");
        if (lesson == null) {
            finish();
            return;
        }

        title.setText(lesson.getTitle());
        if (lesson.getDescription() == null || lesson.getDescription().trim().isEmpty()) {
            description.setVisibility(View.GONE);
        } else {
            description.setText(lesson.getDescription());
        }

        List<CopticLessonItem> items = lesson.getItems();
        if (items == null || items.isEmpty()) {
            TextView empty = makeText("سيتم إضافة محتوى هذا الدرس قريباً.", 16, false);
            empty.setGravity(Gravity.CENTER);
            itemsContainer.addView(empty);
            return;
        }
        for (CopticLessonItem item : items) addLessonItem(item);
    }

    private void addLessonItem(CopticLessonItem item) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(14);
        card.setLayoutParams(cardParams);
        card.setRadius(dp(16));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.coptic_gold));
        card.setCardBackgroundColor(ContextCompat.getColor(this, android.R.color.white));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(body);

        String coptic = safe(item.getCopticText());
        String arabic = safe(item.getArabicText());
        if (!coptic.isEmpty()) {
            TextView copticView = makeText(coptic, 30, true);
            copticView.setTypeface(ResourcesCompat.getFont(this, R.font.avva_shenouda));
            copticView.setTextDirection(View.TEXT_DIRECTION_LTR);
            copticView.setGravity(Gravity.CENTER);
            body.addView(copticView);
        }
        if (!arabic.isEmpty()) body.addView(makeText(arabic, 19, true));
        if (!safe(item.getTransliteration()).isEmpty()) {
            body.addView(makeText("النطق: " + item.getTransliteration(), 15, false));
        }
        if (!safe(item.getPronunciation()).isEmpty()) {
            body.addView(makeText("طريقة النطق: " + item.getPronunciation(), 15, false));
        }
        if (!safe(item.getDescription()).isEmpty()) {
            body.addView(makeText(item.getDescription(), 15, false));
        }

        if ("letter".equals(item.getItemType()) && !coptic.isEmpty()) {
            Button traceButton = new Button(this);
            traceButton.setText("تدرّب على كتابة الحرف");
            traceButton.setOnClickListener(v -> {
                Coptic traceData = new Coptic();
                String[] letterPair = splitLetterPair(coptic);
                traceData.setBigLetter(letterPair[0]);
                traceData.setSmallLetter(letterPair[1]);
                traceData.setLetterName(arabic);
                startActivity(new android.content.Intent(this, CopticLetterActivity.class)
                        .putExtra("coptic", traceData));
            });
            body.addView(traceButton);
        }

        for (CopticLessonItem.CopticMedia media : item.getMedia()) {
            if (media == null || safe(media.getUrl()).isEmpty()) continue;
            if ("image".equals(media.getMediaType())) {
                ImageView image = new ImageView(this);
                LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(190));
                imageParams.topMargin = dp(10);
                image.setLayoutParams(imageParams);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                Glide.with(this).load(media.getUrl()).into(image);
                body.addView(image);
            } else if ("audio".equals(media.getMediaType())) {
                Button audioButton = new Button(this);
                audioButton.setText("استمع إلى النطق");
                audioButton.setOnClickListener(v -> playAudio(media.getUrl()));
                body.addView(audioButton);
            }
        }
        itemsContainer.addView(card);
    }

    /**
     * Curriculum letter items store uppercase and lowercase glyphs together.
     * Split them so tracing focuses on one character at a time.
     */
    private String[] splitLetterPair(String value) {
        String normalized = safe(value).replaceAll("\\s+", " ").trim();
        if (normalized.isEmpty()) return new String[]{"", ""};
        String[] parts = normalized.split(" ");
        return parts.length >= 2
                ? new String[]{parts[0], parts[1]}
                : new String[]{parts[0], ""};
    }

    private void playAudio(String url) {
        try {
            MediaPlayer player = new MediaPlayer();
            players.add(player);
            player.setDataSource(url);
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnCompletionListener(done -> {
                done.release();
                players.remove(done);
            });
            player.setOnErrorListener((failed, what, extra) -> {
                failed.release();
                players.remove(failed);
                Toast.makeText(this, "تعذر تشغيل التسجيل الصوتي.", Toast.LENGTH_SHORT).show();
                return true;
            });
            player.prepareAsync();
        } catch (Exception error) {
            Toast.makeText(this, "تعذر تشغيل التسجيل الصوتي.", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView makeText(String value, int size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(ContextCompat.getColor(this, R.color.coptic_navy));
        text.setPadding(0, dp(5), 0, dp(5));
        if (bold) text.setTypeface(text.getTypeface(), android.graphics.Typeface.BOLD);
        return text;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String safe(String value) { return value == null ? "" : value.trim(); }

    @Override
    protected void onDestroy() {
        for (MediaPlayer player : new ArrayList<>(players)) {
            try { player.release(); } catch (Exception ignored) {}
        }
        players.clear();
        super.onDestroy();
    }

    @Override
    protected int getNavigationMenuItemId() { return R.id.nav_coptic; }
}
