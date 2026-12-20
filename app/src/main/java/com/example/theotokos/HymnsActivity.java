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
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HymnsActivity extends BaseActivity implements AdapterView.OnItemClickListener {

    private static final String KEY_SELECTED_LEVEL = "selected_level";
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
    private DataCache dataCache;
    private ExoPlayer exoPlayer;
    private TabLayout termTabLayout;
    private String[] studentLevels = {"حضانة", "أولى و تانية ابتدائى", "ثالثة و رابعة ابتدائى", "خامسة و سادسة ابتدائى", "اعدادى فما فوق"};
    private AutoCompleteTextView spStudentLevel, hymn;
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

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, studentLevels);
        spStudentLevel.setAdapter(adapter);
        
        if (savedInstanceState != null) {
            selectedLevel = savedInstanceState.getString(KEY_SELECTED_LEVEL, "");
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
                filterByTerm(tab.getPosition() + 1);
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
        if (selectedLevel.isEmpty()) {
            fetchHymnData(0);
        } else {
            switch (selectedLevel) {
                case "حضانة": fetchHymnData(0); break;
                case "أولى و تانية ابتدائى": fetchHymnData(1); break;
                case "ثالثة و رابعة ابتدائى": fetchHymnData(3); break;
                case "خامسة و سادسة ابتدائى": fetchHymnData(5); break;
                case "اعدادى فما فوق": fetchHymnData(7); break;
                default: fetchHymnData(0); break;
            }
        }

        spStudentLevel.setOnItemClickListener((adapterView, view1, i, l) -> {
            selectedLevel = adapterView.getItemAtPosition(i).toString();
            switch (selectedLevel) {
                case "حضانة": fetchHymnData(0); break;
                case "أولى و تانية ابتدائى": fetchHymnData(1); break;
                case "ثالثة و رابعة ابتدائى": fetchHymnData(3); break;
                case "خامسة و سادسة ابتدائى": fetchHymnData(5); break;
                case "اعدادى فما فوق": fetchHymnData(7); break;
            }
        });

        listener = new OnDataFetchedListener() {
            @Override
            public void onDataFetched(List<Hymn> hymns) {
                if (!restoredHymnTitle.isEmpty()) {
                    restoreHymnSelection(restoredHymnTitle);
                    restoredHymnTitle = "";
                }
            }
            @Override public void onDataFetchFailed(Exception e) {}
        };
        try {
            hymn.setOnItemClickListener(this);
            fab.setOnClickListener(v -> togglePlayPause());
        } catch (Exception e) {
            Log.e("onResume: ", e.getMessage());
        }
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
            }
        }
    }

    private void displayHymnContent(Hymn hymnObj) {
        String[] arabicArr = hymnObj.getArabicContent().split("continue");
        String[] copticArr = hymnObj.getCopticContent().split("continue");
        String[] copticArabicArr = hymnObj.getCopticArabicContent().split("continue");

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        boolean showArabic = prefs.getBoolean(PREF_SHOW_ARABIC, true);
        boolean showCoptic = prefs.getBoolean(PREF_SHOW_COPTIC, true);
        boolean showCopticArabic = prefs.getBoolean(PREF_SHOW_COPTIC_ARABIC, true);

        TableLayout tableLayout = TableLayoutHelper.createTableLayout(this, arabicArr, copticArr, copticArabicArr, showArabic, showCoptic, showCopticArabic);
        contentContainer.removeAllViews();
        contentContainer.addView(tableLayout);
    }

    @Override
    public void onItemClick(AdapterView<?> adapterView, View view, int i, long l) {
        String selectedItem = adapterView.getItemAtPosition(i).toString();
        Hymn hymnObj = hymnList.stream().filter(hy -> hy.getTitle().equals(selectedItem)).findFirst().orElse(null);

        try {
            if (hymnObj != null) {
                currentHymnObj = hymnObj;
                displayHymnContent(hymnObj);
                playerControlCard.setVisibility(View.VISIBLE);
                currentHymnUrl = hymnObj.getAudio();
                playbackPosition = 0;
                isPlaying = true;
                playAudio(currentHymnUrl);
            }
        } catch (Exception ex) {
            Log.e("onItemClick: ", ex.getMessage());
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
        if (exoPlayer != null) exoPlayer.release();
        if (cache != null) cache.release();
    }

    interface OnDataFetchedListener {
        void onDataFetched(List<Hymn> hymns);
        void onDataFetchFailed(Exception e);
    }

    private void fetchHymnData(int level) {
        FirebaseHelper.getHymnsDatabase().whereEqualTo("yearNumber", 1)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    fullHymnList.clear();
                    OfflineLessonCache localCache = OfflineLessonCache.getInstance(this);
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        try {
                            localCache.saveDocument("hymns", document.getId(), document.getData());
                            Hymn hymn = document.toObject(Hymn.class);
                            if (hymn.getAgeLevel() != null && hymn.getAgeLevel().contains(level)) fullHymnList.add(hymn);
                        } catch (Exception e) {
                            Log.e("HymnsActivity", "Error parsing/caching hymn: " + e.getMessage());
                        }
                    }
                    filterByTerm(termTabLayout.getSelectedTabPosition() + 1);
                    if (listener != null) listener.onDataFetched(fullHymnList);
                })
                .addOnFailureListener(e -> {
                    Log.w("HymnsActivity", "Network fetch failed; loading locally cached hymns", e);
                    fullHymnList.clear();
                    fullHymnList.addAll(OfflineLessonCache.getInstance(this)
                            .getLessons("hymns", level, 1, Hymn.class));
                    filterByTerm(termTabLayout.getSelectedTabPosition() + 1);
                    if (listener != null) listener.onDataFetched(fullHymnList);
                    if (fullHymnList.isEmpty()) {
                        Toast.makeText(this, "لا توجد دروس محفوظة لهذا المستوى. اتصل بالإنترنت لتحميلها أولاً.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "يتم عرض الدروس المحفوظة بدون إنترنت", Toast.LENGTH_SHORT).show();
                    }
                });
    }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }
}
