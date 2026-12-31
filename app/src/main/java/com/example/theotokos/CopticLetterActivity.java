package com.example.theotokos;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.res.ResourcesCompat;
import androidx.preference.PreferenceManager;

import com.bumptech.glide.Glide;
import com.example.theotokos.ui.CopticTracingView;

import java.util.List;
import java.util.Locale;

public class CopticLetterActivity extends BaseActivity implements TextToSpeech.OnInitListener {
    private TableLayout tableLayout;
    private Typeface typeface;
    private int fontSize;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private CopticTracingView tracingView;
    private TextView feedback;
    private Button btnClear;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coptic_letter);
        if (getSupportActionBar() != null) getSupportActionBar().hide();

        tableLayout = findViewById(R.id.tableLayout);
        tracingView = findViewById(R.id.tracingView);
        btnClear = findViewById(R.id.btnClear);
        Button btnCheck = findViewById(R.id.btnCheck);
        feedback = findViewById(R.id.feedback);

        typeface = ResourcesCompat.getFont(this, R.font.avva_shenouda);
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        fontSize = SettingsFragment.getFontSize(sharedPreferences);
        tts = new TextToSpeech(this, this);

        btnClear.setOnClickListener(v -> {
            tracingView.clear();
            feedback.setText("اتبع شكل الحرف داخل الإطار ثم اضغط تحقق");
        });
        btnCheck.setOnClickListener(v -> checkDrawing());

        displayCopticData();
    }

    private void checkDrawing() {
        if (!tracingView.hasDrawing()) {
            feedback.setText("ارسم الحرف أولاً ثم اضغط تحقق.");
            return;
        }
        if (tracingView.isDrawingCloseToTemplate()) {
            feedback.setText("أحسنت! رسمك قريب من شكل الحرف. يمكنك الانتقال للحرف التالي.");
            feedback.setTextColor(getColor(android.R.color.holo_green_dark));
            Toast.makeText(this, "إجابة صحيحة", Toast.LENGTH_SHORT).show();
        } else {
            feedback.setText("حاول مرة أخرى. اتبع الخطوط الرمادية وارسم ببطء.");
            feedback.setTextColor(getColor(android.R.color.holo_red_dark));
        }
    }

    private void displayCopticData() {
        Coptic coptic = (Coptic) getIntent().getSerializableExtra("coptic");
        if (coptic == null) return;

        String bigLetter = coptic.getBigLetter();
        String smallLetter = coptic.getSmallLetter();
        String letterName = coptic.getLetterName();
        List<String> images = coptic.getImages();
        List<String> letterRole = coptic.getLetterRole();
        List<String> copticWords = coptic.getCopticWords();
        List<String> arabicCoptic = coptic.getArabicCoptic();
        List<String> arabicWords = coptic.getArabicWords();

        tracingView.setLetter(bigLetter);
        addLetterRow(bigLetter, smallLetter, letterName);
        if (images != null) addImageRow(images);
        if (letterRole != null && !letterRole.isEmpty()) addRoleRow(letterRole.get(0));
        if (copticWords != null) addWordsRow("القبطى:", copticWords);
        if (arabicCoptic != null) addWordsRow("القبطى المعرب:", arabicCoptic);
        if (arabicWords != null) addWordsRow("العربى:", arabicWords);
    }

    private TextView createTextView(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setPadding(16, 8, 16, 8);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        return tv;
    }

    private void addLetterRow(String big, String small, String name) {
        TableRow row = new TableRow(this);
        TextView tvBig = createTextView(big);
        TextView tvSmall = createTextView(small);
        TextView tvName = createTextView(name);
        tvBig.setTypeface(typeface);
        tvSmall.setTypeface(typeface);
        tvBig.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize * 1.5f);
        tvSmall.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize * 1.5f);
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize * 1.25f);
        row.addView(tvBig);
        row.addView(tvSmall);
        row.addView(tvName);
        tableLayout.addView(row);
    }

    private void addImageRow(List<String> imageUrls) {
        TableRow row = new TableRow(this);
        for (int i = 0; i < 3; i++) {
            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new TableRow.LayoutParams(0, 400, 1f));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (i < imageUrls.size()) Glide.with(this).load(imageUrls.get(i)).into(iv);
            row.addView(iv);
        }
        tableLayout.addView(row);
    }

    private void addRoleRow(String role) {
        TableRow row = new TableRow(this);
        TextView tv = createTextView(role);
        TableRow.LayoutParams params = new TableRow.LayoutParams(
                TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT);
        params.span = 3;
        tv.setLayoutParams(params);
        row.addView(tv);
        tableLayout.addView(row);
    }

    private void addWordsRow(String title, List<String> words) {
        TableRow titleRow = new TableRow(this);
        TextView titleView = createTextView(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize * 1.1f);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setGravity(Gravity.START);
        TableRow.LayoutParams titleParams = new TableRow.LayoutParams(
                TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT);
        titleParams.span = 3;
        titleView.setLayoutParams(titleParams);
        titleRow.addView(titleView);
        tableLayout.addView(titleRow);

        TableRow wordsRow = new TableRow(this);
        for (int i = 0; i < 3; i++) {
            String word = i < words.size() ? words.get(i) : "";
            TextView textView = createTextView(word);
            textView.setTypeface(typeface);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
            textView.setOnClickListener(v -> {
                if (ttsReady && !word.isEmpty()) tts.speak(word, TextToSpeech.QUEUE_FLUSH, null, null);
            });
            wordsRow.addView(textView);
        }
        tableLayout.addView(wordsRow);
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true;
            tts.setLanguage(Locale.US);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_coptic;
    }
}
