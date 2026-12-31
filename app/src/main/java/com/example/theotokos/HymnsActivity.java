package com.example.theotokos;

import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TableLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.upstream.DataSource;
import com.google.android.exoplayer2.upstream.DefaultDataSource;
import com.google.android.exoplayer2.upstream.cache.Cache;
import com.google.android.exoplayer2.upstream.cache.CacheDataSource;
import com.google.android.exoplayer2.upstream.cache.NoOpCacheEvictor;
import com.google.android.exoplayer2.upstream.cache.SimpleCache;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

public class HymnsActivity extends BaseActivity implements AdapterView.OnItemClickListener {

    private static final String KEY_SELECTED_LEVEL = "selected_level";
    private static final String KEY_SELECTED_YEAR_ID = "selected_year_id";
    private static final String KEY_SELECTED_TERM = "selected_term";
    private static final String KEY_PLAYBACK_POSITION = "playback_position";
    private static final String KEY_IS_PLAYING = "is_playing";
    private static final String KEY_CURRENT_HYMN_URL = "current_hymn_url";
    private static final String KEY_SELECTED_HYMN_TITLE = "selected_hymn_title";
    private static final String PREF_SHOW_ARABIC = "show_arabic";
    private static final String PREF_SHOW_COPTIC = "show_coptic";
    private static final String PREF_SHOW_COPTIC_ARABIC = "show_coptic_arabic";

    private final List<Hymn> hymnList = new ArrayList<>();
    private final List<Hymn> fullHymnList = new ArrayList<>();
    private OnDataFetchedListener listener;
    private FloatingActionButton fab;
    private ImageButton btnReplay, btnBack, btnForward, btnSettings;
    private SeekBar audioSeekBar;
    private TextView tvCurrentTime, tvTotalTime;
    private MaterialCardView playerControlCard;
    private ExoPlayer exoPlayer;
    private TabLayout termTabLayout;
    private String[] studentLevels = {"حضانة", "أولى و تانية ابتدائى", "ثالثة و رابعة ابتدائى", "خامسة و سادسة ابتدائى", "اعدادى فما فوق"};
    private AutoCompleteTextView spStudentLevel, spCurriculumYear, hymn;
    private final SupabaseHymnClient supabaseHymnClient = new SupabaseHymnClient();
    private final ExecutorService hymnExecutor = Executors.newSingleThreadExecutor();
    private final List<JSONObject> curriculumYears = new ArrayList<>();
    private final List<JSONObject> curriculumClasses = new ArrayList<>();
    private String selectedYearId = "";
    private String selectedClassId = "";
    String selectedLevel = "";
    private int selectedTerm = 1;
    private Cache cache;
    private User user;
    private boolean isPlaying = false;
    private long playbackPosition = 0;
    private String currentHymnUrl = "";
    private String restoredHymnTitle = "";
    private LinearLayout contentContainer;
    private Handler handler = new Handler();
    private Hymn currentHymnObj;
    // Prevent a slow response for an old class/term from replacing newer results.
    private int hymnLoadRequestId = 0;
    private int yearsLoadRequestId = 0;
    private int classesLoadRequestId = 0;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_hymns);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        EdgeToEdge.enable(this);
        initializeViews();
        dataCache = DataCache.getInstance(this);
        user = dataCache.getUser();

        spStudentLevel.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        spCurriculumYear.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        
        if (savedInstanceState != null) {
            selectedLevel = savedInstanceState.getString(KEY_SELECTED_LEVEL, "");
            selectedYearId = savedInstanceState.getString(KEY_SELECTED_YEAR_ID, "");
            selectedTerm = savedInstanceState.getInt(KEY_SELECTED_TERM, 1);
            playbackPosition = savedInstanceState.getLong(KEY_PLAYBACK_POSITION, 0);
            isPlaying = savedInstanceState.getBoolean(KEY_IS_PLAYING, false);
            currentHymnUrl = savedInstanceState.getString(KEY_CURRENT_HYMN_URL, "");
            restoredHymnTitle = savedInstanceState.getString(KEY_SELECTED_HYMN_TITLE, "");
            
            if (!selectedLevel.isEmpty()) {
                spStudentLevel.setText(selectedLevel, false);
            }
            termTabLayout.selectTab(termTabLayout.getTabAt(selectedTerm - 1));
        }

        initializeExoPlayerWithCache();
        setupPlayerListeners();
    }

    private void initializeViews() {
        hymn = findViewById(R.id.titlesSpinner);
        fab = findViewById(R.id.play_pause_btn);
        btnReplay = findViewById(R.id.btnReplay);
        btnBack = findViewById(R.id.btnBack);
        btnForward = findViewById(R.id.btnForward);
        btnSettings = findViewById(R.id.btn_settings);
        audioSeekBar = findViewById(R.id.audioSeekBar);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        playerControlCard = findViewById(R.id.playerControlCard);
        contentContainer = findViewById(R.id.content_container);
        spStudentLevel = findViewById(R.id.spStudentLevel);
        spCurriculumYear = findViewById(R.id.spCurriculumYear);
        termTabLayout = findViewById(R.id.termTabLayout);

        setupTabs();

        btnReplay.setOnClickListener(v -> {
            if (exoPlayer != null) {
                exoPlayer.seekTo(0);
                exoPlayer.play();
                isPlaying = true;
                fab.setImageResource(R.drawable.baseline_pause_24);
            }
        });

        btnBack.setOnClickListener(v -> {
            if (exoPlayer != null) {
                exoPlayer.seekTo(Math.max(0, exoPlayer.getCurrentPosition() - 10000));
            }
        });

        btnForward.setOnClickListener(v -> {
            if (exoPlayer != null) {
                exoPlayer.seekTo(Math.min(exoPlayer.getDuration(), exoPlayer.getCurrentPosition() + 10000));
            }
        });

        btnSettings.setOnClickListener(v -> showDisplaySettingsDialog());

        audioSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && exoPlayer != null) {
                    exoPlayer.seekTo(progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void showDisplaySettingsDialog() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        boolean showArabic = prefs.getBoolean(PREF_SHOW_ARABIC, true);
        boolean showCoptic = prefs.getBoolean(PREF_SHOW_COPTIC, true);
        boolean showCopticArabic = prefs.getBoolean(PREF_SHOW_COPTIC_ARABIC, true);

        String[] options = {"عربي", "قبطي", "قبطى معرب"};
        boolean[] checkedItems = {showArabic, showCoptic, showCopticArabic};

        new AlertDialog.Builder(this)
                .setTitle("عرض الأعمدة")
                .setMultiChoiceItems(options, checkedItems, (dialog, which, isChecked) -> {
                    checkedItems[which] = isChecked;
                })
                .setPositiveButton("حفظ", (dialog, which) -> {
                    prefs.edit()
                            .putBoolean(PREF_SHOW_ARABIC, checkedItems[0])
                            .putBoolean(PREF_SHOW_COPTIC, checkedItems[1])
                            .putBoolean(PREF_SHOW_COPTIC_ARABIC, checkedItems[2])
                            .apply();
                    if (currentHymnObj != null) {
                        displayHymnContent(currentHymnObj);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void setupTabs() {
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الأول"));
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الثانى"));
        termTabLayout.addTab(termTabLayout.newTab().setText("الترم الثالث"));

        termTabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (!selectedClassId.isEmpty()) loadHymnsFromSupabase();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void filterByTerm(int term) {
        hymnList.clear();
        List<String> hymnTitles = new ArrayList<>();
        for (Hymn h : fullHymnList) {
            if (h.getTerm() == term) {
                hymnList.add(h);
                hymnTitles.add(h.getTitle());
            }
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, hymnTitles);
        hymn.setAdapter(adapter);
        hymn.setText("", false); // Clear current selection when term changes
        contentContainer.removeAllViews(); // Clear content
        playerControlCard.setVisibility(View.GONE); // Hide player
    }

    private void setupPlayerListeners() {
        exoPlayer.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) {
                    audioSeekBar.setMax((int) exoPlayer.getDuration());
                    tvTotalTime.setText(formatTime(exoPlayer.getDuration()));
                    updateProgress();
                }
            }

            @Override
            public void onIsPlayingChanged(boolean isPlayingNow) {
                isPlaying = isPlayingNow;
                fab.setImageResource(isPlayingNow ? R.drawable.baseline_pause_24 : R.drawable.baseline_play_arrow_24);
            }
        });
    }

    private void updateProgress() {
        if (exoPlayer != null && isPlaying) {
            long currentPos = exoPlayer.getCurrentPosition();
            audioSeekBar.setProgress((int) currentPos);
            tvCurrentTime.setText(formatTime(currentPos));
            handler.postDelayed(this::updateProgress, 1000);
        }
    }

    private String formatTime(long millis) {
        int seconds = (int) (millis / 1000) % 60;
        int minutes = (int) (millis / (1000 * 60)) % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCurriculumYears();
        hymn.setOnItemClickListener(this);
        fab.setOnClickListener(v -> togglePlayPause());
    }

    private void loadCurriculumYears() {
        final int requestId = ++yearsLoadRequestId;
        hymnExecutor.execute(() -> {
            try {
                JSONArray rows = supabaseHymnClient.loadYears();
                OfflineLessonCache.getInstance(this).save("years|HYMNS", rows);
                applyCurriculumYears(rows, requestId, false);
            } catch (Exception error) {
                JSONArray cached = OfflineLessonCache.getInstance(this).get("years|HYMNS");
                if (cached != null) applyCurriculumYears(cached, requestId, true);
                else runOnUiThread(() -> {
                    if (requestId == yearsLoadRequestId && !isFinishing() && !isDestroyed()) showCurriculumError(error);
                });
            }
        });
    }

    private void applyCurriculumYears(JSONArray rows, int requestId, boolean fromCache) {
        List<JSONObject> loaded = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                loaded.add(row);
                names.add(row.optString("name", ""));
            }
        } catch (Exception error) { showCurriculumError(error); return; }
        runOnUiThread(() -> {
            if (requestId != yearsLoadRequestId || isFinishing() || isDestroyed()) return;
            curriculumYears.clear();
            curriculumYears.addAll(loaded);
            spCurriculumYear.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
            if (loaded.isEmpty()) { showNoCurriculum("لا توجد سنوات منهج ألحان متاحة حالياً."); return; }
            int selected = 0;
            for (int i = 0; i < loaded.size(); i++) if (loaded.get(i).optString("id").equals(selectedYearId)) selected = i;
            selectedYearId = loaded.get(selected).optString("id");
            spCurriculumYear.setText(names.get(selected), false);
            spCurriculumYear.setOnItemClickListener((parent, view, position, id) -> {
                selectedYearId = curriculumYears.get(position).optString("id");
                selectedClassId = "";
                selectedLevel = "";
                loadCurriculumClasses();
            });
            if (fromCache) Toast.makeText(this, "يتم استخدام سنوات المنهج المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
            loadCurriculumClasses();
        });
    }

    private void loadCurriculumClasses() {
        final String yearId = selectedYearId;
        final int requestId = ++classesLoadRequestId;
        hymnExecutor.execute(() -> {
            try {
                JSONArray rows = supabaseHymnClient.loadClasses(yearId);
                OfflineLessonCache.getInstance(this).save("classes|HYMNS|" + yearId, rows);
                applyCurriculumClasses(rows, yearId, requestId, false);
            } catch (Exception error) {
                JSONArray cached = OfflineLessonCache.getInstance(this).get("classes|HYMNS|" + yearId);
                if (cached != null) applyCurriculumClasses(cached, yearId, requestId, true);
                else runOnUiThread(() -> {
                    if (requestId == classesLoadRequestId && yearId.equals(selectedYearId)
                            && !isFinishing() && !isDestroyed()) showCurriculumError(error);
                });
            }
        });
    }

    private void applyCurriculumClasses(JSONArray rows, String yearId, int requestId, boolean fromCache) {
        List<JSONObject> loaded = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String classId = row.optString("id", row.optString("class_id", ""));
                String className = row.optString("name", row.optString("class_name", ""));
                boolean exists = false;
                for (JSONObject item : loaded) if (classId.equals(item.optString("class_id"))) exists = true;
                if (!classId.isEmpty() && !className.isEmpty() && !exists) {
                    loaded.add(row);
                    names.add(className);
                }
            }
        } catch (Exception error) { showCurriculumError(error); return; }
        runOnUiThread(() -> {
            if (requestId != classesLoadRequestId || !yearId.equals(selectedYearId) || isFinishing() || isDestroyed()) return;
            curriculumClasses.clear();
            curriculumClasses.addAll(loaded);
            spStudentLevel.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
            if (loaded.isEmpty()) {
                selectedClassId = "";
                showNoCurriculum("لا يوجد منهج منشور لهذا العام حتى الآن.");
                return;
            }
            int selected = 0;
            for (int i = 0; i < loaded.size(); i++) {
                if (loaded.get(i).optString("id", loaded.get(i).optString("class_id")).equals(selectedClassId)
                        || (!selectedLevel.isEmpty() && names.get(i).equals(selectedLevel))) {
                    selected = i;
                    break;
                }
            }
            selectedClassId = loaded.get(selected).optString("id", loaded.get(selected).optString("class_id"));
            selectedLevel = names.get(selected);
            spStudentLevel.setText(selectedLevel, false);
            spStudentLevel.setOnItemClickListener((parent, view, position, id) -> {
                selectedClassId = curriculumClasses.get(position).optString("id", curriculumClasses.get(position).optString("class_id"));
                selectedLevel = curriculumClasses.get(position).optString("class_name");
                loadHymnsFromSupabase();
            });
            if (fromCache) Toast.makeText(this, "يتم استخدام الفصول المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
            loadHymnsFromSupabase();
        });
    }

    private void loadHymnsFromSupabase() {
        final String classId = selectedClassId;
        final String yearId = selectedYearId;
        final int term = termTabLayout.getSelectedTabPosition() + 1;
        final String termCode = term == 1 ? "first" : term == 2 ? "second" : "third";
        if (classId.isEmpty() || yearId.isEmpty()) return;
        final int requestId = ++hymnLoadRequestId;
        final String cacheKey = "lessons|HYMNS|" + classId + "|" + yearId + "|" + termCode;
        hymnExecutor.execute(() -> {
            boolean fromCache = false;
            JSONArray rows;
            try {
                rows = supabaseHymnClient.loadLessons(classId, yearId, termCode);
                OfflineLessonCache.getInstance(this).save(cacheKey, rows);
            } catch (Exception networkError) {
                Log.w("HymnsActivity", "Supabase hymns load failed; trying local cache", networkError);
                rows = OfflineLessonCache.getInstance(this).get(cacheKey);
                fromCache = true;
                if (rows == null) {
                    runOnUiThread(() -> {
                        if (requestId == hymnLoadRequestId && classId.equals(selectedClassId)
                                && yearId.equals(selectedYearId)
                                && term == termTabLayout.getSelectedTabPosition() + 1
                                && !isFinishing() && !isDestroyed()) showCurriculumError(networkError);
                    });
                    return;
                }
            }

            List<Hymn> loaded = new ArrayList<>();
            try {
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.getJSONObject(i);
                    loaded.add(new Hymn(row.optString("arabized_coptic_text", ""),
                            row.optString("arabic_text", ""), row.optString("coptic_text", ""),
                            row.optString("title", ""), new ArrayList<>(),
                            row.optString("audio_url", ""), term));
                }
            } catch (Exception parseError) {
                runOnUiThread(() -> {
                    if (requestId == hymnLoadRequestId && !isFinishing() && !isDestroyed()) showCurriculumError(parseError);
                });
                return;
            }
            final boolean cached = fromCache;
            runOnUiThread(() -> {
                if (requestId != hymnLoadRequestId
                        || !classId.equals(selectedClassId)
                        || !yearId.equals(selectedYearId)
                        || term != termTabLayout.getSelectedTabPosition() + 1
                        || isFinishing() || isDestroyed()) return;
                fullHymnList.clear();
                fullHymnList.addAll(loaded);
                filterByTerm(term);
                if (cached) {
                    Toast.makeText(this, loaded.isEmpty()
                            ? "لا توجد ألحان محفوظة لهذا الاختيار."
                            : "يتم عرض الألحان المحفوظة بدون إنترنت", Toast.LENGTH_LONG).show();
                } else if (loaded.isEmpty()) {
                    showNoCurriculum("لا توجد ألحان منشورة لهذا الفصل والترم حتى الآن.");
                } else if (!restoredHymnTitle.isEmpty()) {
                    restoreHymnSelection(restoredHymnTitle);
                    restoredHymnTitle = "";
                }
                if (listener != null) listener.onDataFetched(fullHymnList);
            });
        });
    }

    private void showNoCurriculum(String message) {
        hymnList.clear();
        fullHymnList.clear();
        hymn.setText("", false);
        hymn.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        contentContainer.removeAllViews();
        playerControlCard.setVisibility(View.GONE);

        MaterialCardView emptyCard = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 24, 0, 16);
        emptyCard.setLayoutParams(cardParams);
        emptyCard.setRadius(24);
        emptyCard.setCardElevation(1);
        emptyCard.setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.white));
        emptyCard.setStrokeWidth(1);
        emptyCard.setStrokeColor(androidx.core.content.ContextCompat.getColor(this, R.color.nav_indicator_color));

        TextView emptyMessage = new TextView(this);
        emptyMessage.setText(message);
        emptyMessage.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.coptic_ink));
        emptyMessage.setTextSize(16);
        emptyMessage.setGravity(android.view.Gravity.CENTER);
        emptyMessage.setPadding(24, 28, 24, 28);
        emptyCard.addView(emptyMessage);
        contentContainer.addView(emptyCard);
    }

    private void showCurriculumError(Exception error) {
        Toast.makeText(this, "تعذر تحميل الألحان من Supabase: "
                + (error.getMessage() == null ? "خطأ غير معروف" : error.getMessage()), Toast.LENGTH_LONG).show();
    }

    private void restoreHymnSelection(String title) {
        Hymn hymnObj = hymnList.stream().filter(hy -> hy.getTitle().equals(title)).findFirst().orElse(null);
        if (hymnObj != null) {
            hymn.setText(title, false);
            currentHymnObj = hymnObj;
            displayHymnContent(hymnObj);
            if (!currentHymnUrl.isEmpty()) {
                playerControlCard.setVisibility(View.VISIBLE);
                playAudio(currentHymnUrl);
            } else {
                playerControlCard.setVisibility(View.GONE);
            }
        }
    }

    private void displayHymnContent(Hymn hymnObj) {
        // Some imported hymns may have one or more language columns empty.
        // Keep the available columns visible instead of crashing the screen.
        String[] arabicArr = splitHymnText(hymnObj.getArabicContent());
        String[] copticArr = splitHymnText(hymnObj.getCopticContent());
        String[] copticArabicArr = splitHymnText(hymnObj.getCopticArabicContent());

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        boolean showArabic = prefs.getBoolean(PREF_SHOW_ARABIC, true);
        boolean showCoptic = prefs.getBoolean(PREF_SHOW_COPTIC, true);
        boolean showCopticArabic = prefs.getBoolean(PREF_SHOW_COPTIC_ARABIC, true);

        TableLayout tableLayout = TableLayoutHelper.createTableLayout(this, arabicArr, copticArr, copticArabicArr, showArabic, showCoptic, showCopticArabic);
        contentContainer.removeAllViews();
        contentContainer.addView(tableLayout);
    }

    private String[] splitHymnText(String value) {
        return (value == null ? "" : value).split("continue", -1);
    }

    @Override
    public void onItemClick(AdapterView<?> adapterView, View view, int i, long l) {
        String selectedItem = adapterView.getItemAtPosition(i).toString();
        Hymn hymnObj = hymnList.stream().filter(hy -> hy.getTitle().equals(selectedItem)).findFirst().orElse(null);

        try {
            if (hymnObj != null) {
                currentHymnObj = hymnObj;
                displayHymnContent(hymnObj);

                // Audio is optional for a hymn. Stop any previous track when
                // the newly selected hymn does not have an uploaded recording.
                currentHymnUrl = hymnObj.getAudio() == null ? "" : hymnObj.getAudio().trim();
                playbackPosition = 0;

                if (currentHymnUrl.isEmpty()) {
                    if (exoPlayer != null) {
                        exoPlayer.stop();
                        exoPlayer.clearMediaItems();
                    }
                    isPlaying = false;
                    tvCurrentTime.setText("00:00");
                    tvTotalTime.setText("00:00");
                    audioSeekBar.setProgress(0);
                    fab.setImageResource(R.drawable.baseline_play_arrow_24);
                    playerControlCard.setVisibility(View.GONE);
                } else {
                    playerControlCard.setVisibility(View.VISIBLE);
                    isPlaying = true;
                    playAudio(currentHymnUrl);
                }
            }
        } catch (Exception ex) {
            Log.e("HymnsActivity", "Failed to select hymn", ex);
            Toast.makeText(this, "تعذر فتح اللحن المحدد.", Toast.LENGTH_SHORT).show();
        }
    }

    private void initializeExoPlayerWithCache() {
        File cacheDir = new File(getCacheDir(), "media");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        cache = new SimpleCache(cacheDir, new NoOpCacheEvictor());
        exoPlayer = new ExoPlayer.Builder(this).build();
    }

    private void playAudio(String audioUrl) {
        DataSource.Factory cacheDataSourceFactory = new CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(new DefaultDataSource.Factory(this));
        MediaSource mediaSource = new ProgressiveMediaSource.Factory(cacheDataSourceFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)));
        exoPlayer.setMediaSource(mediaSource);
        exoPlayer.prepare();
        if (playbackPosition > 0) {
            exoPlayer.seekTo(playbackPosition);
        }
        if (isPlaying) {
            exoPlayer.play();
        } else {
            exoPlayer.pause();
        }
    }

    private void togglePlayPause() {
        if (exoPlayer != null) {
            if (isPlaying) {
                exoPlayer.pause();
            } else {
                exoPlayer.play();
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SELECTED_LEVEL, selectedLevel);
        outState.putString(KEY_SELECTED_YEAR_ID, selectedYearId);
        outState.putInt(KEY_SELECTED_TERM, termTabLayout.getSelectedTabPosition() + 1);
        if (exoPlayer != null) {
            outState.putLong(KEY_PLAYBACK_POSITION, exoPlayer.getCurrentPosition());
            outState.putBoolean(KEY_IS_PLAYING, isPlaying);
        }
        outState.putString(KEY_CURRENT_HYMN_URL, currentHymnUrl);
        outState.putString(KEY_SELECTED_HYMN_TITLE, hymn.getText().toString());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        hymnExecutor.shutdownNow();
        if (exoPlayer != null) exoPlayer.release();
        if (cache != null) cache.release();
    }

    interface OnDataFetchedListener {
        void onDataFetched(List<Hymn> hymns);
        void onDataFetchFailed(Exception e);
    }

    private void fetchHymnData(int level) { loadHymnsFromSupabase(); }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_hymns;
    }
}
