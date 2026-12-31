package com.example.theotokos;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProfileActivity extends BaseActivity {

    private static final String KEY_USER_DATA = "user_data";
    private User user;
    private TextView fullName, phone, code, address, church, birthdate, schoolLevel;
    private String studentCode;
    private String supabaseStudentId;
    private AppConfig appConfig;
    private boolean academicCalendarLoading;
    private ImageView profilePicture;
    private ActivityResultLauncher<String> avatarPicker;
    private String displayedAvatarPath;
    private boolean uploadingAvatar;

    private TextView tvTerm1, tvTerm2, tvTerm3;
    private TextView tvHymnsPercent, tvTaksPercent, tvCopticPercent, tvAgbyaPercent, tvAttendancePercent, tvTotalPercent;
    private ProgressBar pbHymns, pbTaks, pbCoptic, pbAgbya;

    private List<Attendance> attendanceTerm1 = new ArrayList<>();
    private List<Attendance> attendanceTerm2 = new ArrayList<>();
    private List<Attendance> attendanceTerm3 = new ArrayList<>();
    private int selectedTerm = 1;
    private TextView tvPresentCount, tvAbsentCount, tvAttendanceRecordsCount;
    private android.widget.LinearLayout attendanceHistoryContainer;

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        avatarPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null && studentCode == null && user != null && !user.isServant() && !user.isAdmin()) uploadProfilePicture(uri);
        });
        setContentView(R.layout.activity_profile);

        dataCache = DataCache.getInstance(this);
        appConfig = dataCache.getConfig();
        if (appConfig != null) {
            selectedTerm = appConfig.getCurrentTermValue();
        }
        studentCode = getIntent().getStringExtra("student_code");

        initializeViews();
        Button showQrButton = findViewById(R.id.btnShowStudentQr);
        if (showQrButton != null) {
            showQrButton.setVisibility(studentCode == null ? View.GONE : View.VISIBLE);
            showQrButton.setOnClickListener(v -> {
                String qrValue = user == null ? "" : user.getCode();
                if (qrValue == null || qrValue.trim().isEmpty()) {
                    Toast.makeText(this, "كود الطالب غير متاح حاليًا.", Toast.LENGTH_SHORT).show();
                } else {
                    showQRCodeDialog(qrValue);
                }
            });
        }
        profilePicture.setOnClickListener(v -> {
            if (studentCode == null && !uploadingAvatar) avatarPicker.launch("image/*");
        });
        setupTermTabs();
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        if (savedInstanceState != null) {
            user = (User) savedInstanceState.getSerializable(KEY_USER_DATA);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAcademicCalendar();
        if (studentCode != null) {
            // Staff viewing another student: load the normalized Supabase student record.
            fetchStudentData(studentCode);
        } else {
            user = dataCache.getUser();
            if (user != null) {
                updateUserUI(user);
                setStudentAcademicSectionsVisible(!user.isServant() && !user.isAdmin());
            }
            fetchCurrentAccountProfileFromSupabase();
            if (user != null && !user.isServant() && !user.isAdmin()) loadAttendanceHistory();
        }

        phone.setOnClickListener(v -> {
            if (user != null && user.getPhoneNumber() != null && !user.getPhoneNumber().isEmpty()) {
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:" + user.getPhoneNumber()));
                startActivity(intent);
            }
        });
    }

    private void fetchCurrentAccountProfileFromSupabase() {
        final User cachedAccount = user;
        if (cachedAccount == null) return;
        new Thread(() -> {
            try {
                SupabaseAuthClient client = new SupabaseAuthClient(this);
                User profileFromSupabase = client.fetchCurrentAccountProfile(cachedAccount);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    user = profileFromSupabase;
                    updateUserUI(user);
                    boolean studentAccount = !user.isServant() && !user.isAdmin();
                    setStudentAcademicSectionsVisible(studentAccount);
                    if (studentAccount) loadOwnStudentIdAndAttendance();
                    else {
                        supabaseStudentId = null;
                        if (user.isServant() && user.getAssignedStages() != null
                                && !user.getAssignedStages().isEmpty()) {
                            schoolLevel.setText(android.text.TextUtils.join("، ", user.getAssignedStages()));
                        }
                    }
                    dataCache.saveUser(user);
                });
            } catch (Exception error) {
                Log.e("ProfileActivity", "Supabase account profile fetch failed", error);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "تعذر تحميل بيانات الحساب من Supabase: " + error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void setStudentAcademicSectionsVisible(boolean visible) {
        int visibility = visible ? View.VISIBLE : View.GONE;
        View grades = findViewById(R.id.studentGradesCard);
        View attendance = findViewById(R.id.studentAttendanceCard);
        View total = findViewById(R.id.studentTotalCard);
        if (grades != null) grades.setVisibility(visibility);
        if (attendance != null) attendance.setVisibility(visibility);
        if (total != null) total.setVisibility(visibility);
        View changePictureHint = findViewById(R.id.tvChangeProfilePicture);
        if (changePictureHint != null) {
            changePictureHint.setVisibility(studentCode == null && user != null && !user.isServant() && !user.isAdmin() ? View.VISIBLE : View.GONE);
        }
    }


    private void refreshAcademicCalendar() {
        if (academicCalendarLoading) return;
        academicCalendarLoading = true;
        new Thread(() -> {
            try {
                org.json.JSONArray rows = new SupabaseAuthClient(this).loadCurrentAcademicTerms();
                AppConfig config = dataCache.getConfig();
                if (config == null) config = new AppConfig();
                AppConfig.TermsConfig terms = config.getTerms();
                if (terms == null) terms = new AppConfig.TermsConfig();

                for (int i = 0; i < rows.length(); i++) {
                    org.json.JSONObject row = rows.optJSONObject(i);
                    if (row == null) continue;
                    AppConfig.TermPeriod period = new AppConfig.TermPeriod();
                    String start = row.optString("starts_on", "");
                    String end = row.optString("ends_on", "");
                    period.setStart_date("null".equals(start) ? "" : start);
                    period.setEnd_date("null".equals(end) ? "" : end);
                    // Keep previously cached dates when the database has not been configured yet.
                    if (period.getStart_date().isEmpty() || period.getEnd_date().isEmpty()) continue;

                    switch (row.optString("term_code", "")) {
                        case "first": terms.setFirst_term(period); break;
                        case "second": terms.setSecond_term(period); break;
                        case "third": terms.setThird_term(period); break;
                    }
                }

                config.setTerms(terms);
                dataCache.saveConfig(config);
                AppConfig refreshedConfig = config;
                runOnUiThread(() -> {
                    academicCalendarLoading = false;
                    if (isFinishing() || isDestroyed()) return;
                    appConfig = refreshedConfig;
                    selectedTerm = appConfig.getCurrentTermValue();
                    updateTermTabsUI();
                    updateDegreesUI();
                    if (user != null && !user.isServant() && !user.isAdmin()) {
                        loadAttendanceHistory();
                    }
                });
            } catch (Exception error) {
                Log.w("ProfileActivity", "Could not refresh academic calendar from Supabase", error);
                runOnUiThread(() -> academicCalendarLoading = false);
            }
        }).start();
    }

    private void loadOwnStudentIdAndAttendance() {
        new Thread(() -> {
            try {
                supabaseStudentId = user.getStudentId();
                if (supabaseStudentId == null || supabaseStudentId.trim().isEmpty()) {
                    throw new Exception("معرّف الطالب غير متاح. يرجى تسجيل الدخول مرة أخرى.");
                }
                SupabaseAuthClient client = new SupabaseAuthClient(this);
                org.json.JSONArray degreeRows=client.loadStudentTermDegrees(supabaseStudentId);
                user.setDegree(mapSupabaseDegrees(degreeRows));
                runOnUiThread(() -> { if(!isFinishing()&&!isDestroyed()){updateDegreesUI();loadAttendanceHistory();} });
            } catch(Exception e){Log.e("ProfileActivity","Could not load Supabase student records",e);}
        }).start();
    }

    private void loadProfilePicture(User profile) {
        if (profilePicture == null) return;
        String path = profile == null || profile.isServant() || profile.isAdmin() ? null : profile.getAvatarPath();
        if (path == null || path.trim().isEmpty()) {
            displayedAvatarPath = null;
            profilePicture.setImageResource(R.drawable.baseline_person_24);
            return;
        }
        if (path.equals(displayedAvatarPath)) return;
        displayedAvatarPath = path;
        new Thread(() -> {
            try {
                byte[] image = new SupabaseAuthClient(this).downloadCurrentStudentAvatar(path);
                Bitmap bitmap = BitmapFactory.decodeByteArray(image, 0, image.length);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed() && user != null
                            && path.equals(user.getAvatarPath()) && bitmap != null) {
                        profilePicture.setImageBitmap(bitmap);
                    }
                });
            } catch (Exception error) {
                Log.e("ProfileActivity", "Could not load student avatar", error);
            }
        }).start();
    }

    private void uploadProfilePicture(Uri imageUri) {
        if (uploadingAvatar) return;
        uploadingAvatar = true;
        Toast.makeText(this, "جاري تجهيز الصورة ورفعها...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                byte[] imageBytes = prepareAvatarImage(imageUri);
                SupabaseAuthClient client = new SupabaseAuthClient(this);
                String path = client.uploadCurrentStudentAvatar(imageBytes);
                byte[] uploadedImage = client.downloadCurrentStudentAvatar(path);
                Bitmap bitmap = BitmapFactory.decodeByteArray(uploadedImage, 0, uploadedImage.length);
                runOnUiThread(() -> {
                    uploadingAvatar = false;
                    if (isFinishing() || isDestroyed()) return;
                    if (user != null) {
                        user.setAvatarPath(path);
                        dataCache.saveUser(user);
                    }
                    displayedAvatarPath = path;
                    if (bitmap != null) profilePicture.setImageBitmap(bitmap);
                    Toast.makeText(this, "تم تحديث الصورة الشخصية بنجاح", Toast.LENGTH_LONG).show();
                });
            } catch (Exception error) {
                Log.e("ProfileActivity", "Avatar upload failed", error);
                runOnUiThread(() -> {
                    uploadingAvatar = false;
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "تعذر رفع الصورة: " + error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private byte[] prepareAvatarImage(Uri imageUri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(imageUri)) {
            if (input == null) throw new Exception("تعذر قراءة الصورة المختارة.");
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new Exception("ملف الصورة غير صالح.");
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / options.inSampleSize > 900
                || bounds.outHeight / options.inSampleSize > 900) {
            options.inSampleSize *= 2;
        }

        Bitmap bitmap;
        try (InputStream input = getContentResolver().openInputStream(imageUri)) {
            if (input == null) throw new Exception("تعذر قراءة الصورة المختارة.");
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) throw new Exception("تعذر معالجة الصورة.");

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output);
        bitmap.recycle();
        byte[] bytes = output.toByteArray();
        if (bytes.length == 0 || bytes.length > 5 * 1024 * 1024) {
            throw new Exception("حجم الصورة بعد الضغط غير مناسب.");
        }
        return bytes;
    }

    private void fetchStudentData(String code) {
        new Thread(() -> {
            try {
                SupabaseAuthClient client = new SupabaseAuthClient(this);
                org.json.JSONObject row = client.loadStudentByCode(code);
                User student = mapSupabaseStudent(row);
                String studentId = row.optString("id", "");

                // Render the student's basic profile immediately. Grades are a separate,
                // permission-controlled request and must not prevent the profile from opening.
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    user = student;
                    supabaseStudentId = studentId;
                    updateUserUI(user);
                });

                try {
                    org.json.JSONArray degreeRows = client.loadStudentTermDegrees(studentId);
                    Degree degree = mapSupabaseDegrees(degreeRows);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (user == student) {
                            student.setDegree(degree);
                            updateDegreesUI();
                        }
                    });
                } catch (Exception gradeError) {
                    Log.e("ProfileActivity", "Could not load viewed student's term degrees", gradeError);
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(this, "تم تحميل بيانات الطالب، لكن تعذر تحميل الدرجات: "
                                    + gradeError.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }

                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) loadAttendanceHistory();
                });
            } catch (Exception error) {
                Log.e("ProfileActivity", "Could not load viewed student profile", error);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "تعذر تحميل بيانات الطالب من Supabase: "
                                + error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private User mapSupabaseStudent(org.json.JSONObject row) {
        User student=new User();
        student.setStudentId(row.optString("id",""));
        student.setCode(row.optString("student_code",""));
        student.setFullName(row.optString("full_name",""));
        student.setPhoneNumber(row.optString("phone",""));
        String birth=row.optString("date_of_birth","");
        student.setBirthdate("null".equals(birth)?"":birth);
        student.setAddress(row.optString("address",""));
        org.json.JSONObject church=row.optJSONObject("church");
        org.json.JSONObject stage=row.optJSONObject("stage");
        student.setChurch(church==null?"":church.optString("name",""));
        student.setChurchId(row.optString("church_id",""));
        student.setGender(row.optString("gender",""));
        student.setLevel(stage==null?"":stage.optString("name",""));
        student.setStageId(row.optString("stage_id",""));
        student.setAvatarPath(row.optString("avatar_path",""));
        student.setActive("active".equals(row.optString("status","")));
        return student;
    }

    private Degree mapSupabaseDegrees(org.json.JSONArray rows) {
        Term first=new Term(), second=new Term(), third=new Term();
        for(int i=0;i<rows.length();i++) {
            org.json.JSONObject row=rows.optJSONObject(i);
            if(row==null) continue;
            org.json.JSONObject subject=row.optJSONObject("subject");
            String subjectCode=subject==null?"":subject.optString("code","");
            String termName=row.optString("term","");
            Term target="first".equals(termName)?first:("second".equals(termName)?second:("third".equals(termName)?third:null));
            if(target==null) continue;
            float score=(float)row.optDouble("score",0);
            switch(subjectCode) {
                case "HYMNS": target.setHymns(score); break;
                case "TAKS": target.setTaks(score); break;
                case "COPTIC": target.setCoptic(score); break;
                case "AGBYA": target.setAgbya(score); break;
            }
        }
        return new Degree(first,second,third);
    }

    private void initializeViews() {
        fullName = findViewById(R.id.fullnameTextView);
        phone = findViewById(R.id.phoneTextView);
        address = findViewById(R.id.AddressTextView);
        church = findViewById(R.id.churchTextView);
        birthdate = findViewById(R.id.birthdateTextView);
        schoolLevel = findViewById(R.id.levelTextView);
        code = findViewById(R.id.codeTextView);
        profilePicture = findViewById(R.id.ivProfilePicture);
        TextView changePictureHint = findViewById(R.id.tvChangeProfilePicture);
        if (changePictureHint != null) changePictureHint.setVisibility(studentCode == null ? View.VISIBLE : View.GONE);

        tvTerm1 = findViewById(R.id.tvTerm1);
        tvTerm2 = findViewById(R.id.tvTerm2);
        tvTerm3 = findViewById(R.id.tvTerm3);

        tvHymnsPercent = findViewById(R.id.tvHymnsPercent);
        tvTaksPercent = findViewById(R.id.tvTaksPercent);
        tvCopticPercent = findViewById(R.id.tvCopticPercent);
        tvAgbyaPercent = findViewById(R.id.tvAgbyaPercent);
        tvAttendancePercent = findViewById(R.id.tvAttendancePercent);
        tvTotalPercent = findViewById(R.id.tvTotalPercent);

        pbHymns = findViewById(R.id.pbHymns);
        pbTaks = findViewById(R.id.pbTaks);
        pbCoptic = findViewById(R.id.pbCoptic);
        pbAgbya = findViewById(R.id.pbAgbya);

        tvPresentCount = findViewById(R.id.tvPresentCount);
        tvAbsentCount = findViewById(R.id.tvAbsentCount);
        tvAttendanceRecordsCount = findViewById(R.id.tvAttendanceRecordsCount);
        attendanceHistoryContainer = findViewById(R.id.attendanceHistoryContainer);
    }

    private void setupTermTabs() {
        tvTerm1.setOnClickListener(v -> selectTerm(1));
        tvTerm2.setOnClickListener(v -> selectTerm(2));
        tvTerm3.setOnClickListener(v -> selectTerm(3));
        updateTermTabsUI();
    }

    private void selectTerm(int term) {
        selectedTerm = term;
        updateTermTabsUI();
        updateDegreesUI();
    }

    private void updateTermTabsUI() {
        tvTerm1.setBackgroundResource(selectedTerm == 1 ? R.drawable.rounded_corner : 0);
        tvTerm1.setBackgroundTintList(selectedTerm == 1 ? ContextCompat.getColorStateList(this, R.color.white) : null);
        tvTerm1.setTextColor(selectedTerm == 1 ? ContextCompat.getColor(this, R.color.dark_red) : ContextCompat.getColor(this, R.color.text_secondary));

        tvTerm2.setBackgroundResource(selectedTerm == 2 ? R.drawable.rounded_corner : 0);
        tvTerm2.setBackgroundTintList(selectedTerm == 2 ? ContextCompat.getColorStateList(this, R.color.white) : null);
        tvTerm2.setTextColor(selectedTerm == 2 ? ContextCompat.getColor(this, R.color.dark_red) : ContextCompat.getColor(this, R.color.text_secondary));

        tvTerm3.setBackgroundResource(selectedTerm == 3 ? R.drawable.rounded_corner : 0);
        tvTerm3.setBackgroundTintList(selectedTerm == 3 ? ContextCompat.getColorStateList(this, R.color.white) : null);
        tvTerm3.setTextColor(selectedTerm == 3 ? ContextCompat.getColor(this, R.color.dark_red) : ContextCompat.getColor(this, R.color.text_secondary));
    }

    void updateUserUI(User user) {
        fullName.setText(user.getFullName());
        boolean studentProfile = !user.isServant() && !user.isAdmin();
        code.setText(user.getCode());
        code.setVisibility(studentProfile ? View.VISIBLE : View.GONE);
        View qrButton = findViewById(R.id.btnShowStudentQr);
        if (qrButton != null) qrButton.setVisibility(studentProfile ? View.VISIBLE : View.GONE);
        phone.setText(safeText(user.getPhoneNumber()));
        address.setText(safeText(user.getAddress()));
        church.setText(safeText(user.getChurch()));
        birthdate.setText(safeText(user.getBirthdate()));
        schoolLevel.setText(safeText(user.getLevel()));
        View personalHeading = findViewById(R.id.tvPersonalInfoHeading);
        if (personalHeading instanceof TextView) {
            ((TextView) personalHeading).setText(studentProfile ? "بيانات الطالب"
                    : (user.isAdmin() ? "بيانات المسؤول" : "بيانات الخادم"));
        }
        loadProfilePicture(user);

        updateDegreesUI();
    }

    private float calculatePercentage(float earned, float maximum) {
        if (maximum <= 0 || Float.isNaN(earned) || Float.isInfinite(earned)) return 0f;
        return Math.max(0f, Math.min(100f, (earned / maximum) * 100f));
    }

    private void updateDegreesUI() {
        if (user == null) return;
        if (appConfig == null || appConfig.getDegrees() == null) {
            tvHymnsPercent.setText("غير متاح");
            tvTaksPercent.setText("غير متاح");
            tvCopticPercent.setText("غير متاح");
            tvAgbyaPercent.setText("غير متاح");
            tvAttendancePercent.setText("غير متاح");
            tvTotalPercent.setText("غير متاح");
            pbHymns.setProgress(0);
            pbTaks.setProgress(0);
            pbCoptic.setProgress(0);
            pbAgbya.setProgress(0);
            List<Attendance> records = selectedTerm == 1 ? attendanceTerm1
                    : (selectedTerm == 2 ? attendanceTerm2 : attendanceTerm3);
            updateAttendanceSummary(records);
            Log.w("ProfileActivity", "Grade maximums are not configured in Supabase; percentages are unavailable.");
            return;
        }

        Term termData = null;

        if (user.getDegree() != null) {
            switch (selectedTerm) {
                case 1: termData = user.getDegree().getFirstTerm(); break;
                case 2: termData = user.getDegree().getSecondTerm(); break;
                case 3: termData = user.getDegree().getThirdTerm(); break;
            }
        }

        if (termData == null) termData = new Term();

        AppConfig.DegreesConfig maxDegrees = appConfig.getDegrees();
        
        float hymnsPct = calculatePercentage(termData.getHymns(), maxDegrees.getHymns());
        float taksPct = calculatePercentage(termData.getTaks(), maxDegrees.getTaks());
        float copticPct = calculatePercentage(termData.getCoptic(), maxDegrees.getCoptic());
        float agbyaPct = calculatePercentage(termData.getAgbya(), maxDegrees.getAgbya());

        List<Attendance> currentAttendance = (selectedTerm == 1) ? attendanceTerm1 : (selectedTerm == 2) ? attendanceTerm2 : attendanceTerm3;
        AppConfig.TermPeriod selectedPeriod = null;
        AppConfig.TermsConfig terms = appConfig.getTerms();
        if (terms != null) {
            selectedPeriod = selectedTerm == 1 ? terms.getFirst_term()
                    : (selectedTerm == 2 ? terms.getSecond_term() : terms.getThird_term());
        }
        if (!hasValidAttendanceSchedule(selectedPeriod)) {
            tvAttendancePercent.setText("غير متاح");
            tvTotalPercent.setText("غير متاح");
            updateAttendanceSummary(currentAttendance);
            return;
        }
        int presentAttendanceCount = 0;
        for (Attendance record : currentAttendance) {
            String status = safeText(record.getStatus()).trim().toLowerCase(Locale.ROOT);
            if (status.equals("present") || status.equals("حاضر") || status.equals("تم الحضور")) {
                presentAttendanceCount++;
            }
        }
        float attendanceScore = appConfig.calculateAttendanceDegree(presentAttendanceCount, selectedTerm);
        float attendancePct = calculatePercentage(attendanceScore, maxDegrees.getAttendance());

        float totalEarned = termData.getHymns() + termData.getTaks() + termData.getCoptic() + termData.getAgbya() + attendanceScore;
        float totalMax = maxDegrees.getHymns() + maxDegrees.getTaks() + maxDegrees.getCoptic() + maxDegrees.getAgbya() + maxDegrees.getAttendance();
        float totalPct = calculatePercentage(totalEarned, totalMax);

        tvHymnsPercent.setText(String.format(Locale.getDefault(), "%.1f%%", hymnsPct));
        pbHymns.setProgress(Math.round(hymnsPct));

        tvTaksPercent.setText(String.format(Locale.getDefault(), "%.1f%%", taksPct));
        pbTaks.setProgress(Math.round(taksPct));

        tvCopticPercent.setText(String.format(Locale.getDefault(), "%.1f%%", copticPct));
        pbCoptic.setProgress(Math.round(copticPct));

        tvAgbyaPercent.setText(String.format(Locale.getDefault(), "%.1f%%", agbyaPct));
        pbAgbya.setProgress(Math.round(agbyaPct));

        tvAttendancePercent.setText(String.format(Locale.getDefault(), "%.1f%%", attendancePct));
        tvTotalPercent.setText(String.format(Locale.getDefault(), "%.1f%%", totalPct));
        updateAttendanceSummary(currentAttendance);
    }


    private boolean hasValidAttendanceSchedule(AppConfig.TermPeriod period) {
        if (period == null || period.getWeek_count() <= 0) return false;
        String start = period.getStart_date();
        String end = period.getEnd_date();
        return start != null && end != null
                && !start.trim().isEmpty() && !end.trim().isEmpty()
                && !"null".equalsIgnoreCase(start.trim())
                && !"null".equalsIgnoreCase(end.trim());
    }

    /**
     * Shows only attendance states actually stored in the attendance history.
     * Absence is never inferred from future or unrecorded meetings.
     */
    private void updateAttendanceSummary(List<Attendance> records) {
        if (tvPresentCount == null || tvAbsentCount == null
                || tvAttendanceRecordsCount == null || attendanceHistoryContainer == null) return;

        int present = 0;
        int absent = 0;
        int late = 0;
        attendanceHistoryContainer.removeAllViews();

        List<Attendance> sortedRecords = new ArrayList<>(records);
        java.util.Collections.sort(sortedRecords, (left, right) ->
                safeText(right.getDate()).compareTo(safeText(left.getDate())));

        for (Attendance record : sortedRecords) {
            String status = safeText(record.getStatus()).trim().toLowerCase(Locale.ROOT);
            boolean isAbsent = status.equals("absent") || status.equals("غياب")
                    || status.equals("غائب");
            boolean isLate = status.equals("late") || status.equals("متأخر")
                    || status.equals("متاخر");
            boolean isPresent = status.equals("present") || status.equals("حاضر")
                    || status.equals("تم الحضور");

            if (isAbsent) absent++;
            else if (isLate) { late++; present++; }
            else if (isPresent) present++;

            android.widget.TextView row = new android.widget.TextView(this);
            String label = isAbsent ? "غياب" : (isLate ? "حضور متأخر"
                    : (isPresent ? "حضور" : "حالة مسجلة"));
            row.setText(safeText(record.getDate()) + "   •   " + label);
            row.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            row.setTextSize(13);
            row.setPadding(0, 12, 0, 12);
            attendanceHistoryContainer.addView(row);

            android.view.View divider = new android.view.View(this);
            divider.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1));
            divider.setBackgroundColor(0xFFECEEF2);
            attendanceHistoryContainer.addView(divider);
        }

        tvPresentCount.setText(String.valueOf(present));
        tvAbsentCount.setText(String.valueOf(absent));
        tvAttendanceRecordsCount.setText(String.valueOf(records.size()));
        if (sortedRecords.isEmpty()) {
            android.widget.TextView empty = new android.widget.TextView(this);
            empty.setText("لا توجد سجلات حضور لهذا الترم حتى الآن");
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setTextSize(13);
            empty.setPadding(0, 12, 0, 4);
            attendanceHistoryContainer.addView(empty);
        }
    }

    private String safeText(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value.trim();
    }

    private void loadAttendanceHistory() {
        if(user==null || supabaseStudentId==null || supabaseStudentId.isEmpty()) return;
        new Thread(() -> {
            try {
                org.json.JSONArray rows=new SupabaseAuthClient(this).loadStudentAttendance(supabaseStudentId);
                List<Attendance> t1=new ArrayList<>(),t2=new ArrayList<>(),t3=new ArrayList<>();
                for(int i=0;i<rows.length();i++) {
                    org.json.JSONObject row=rows.getJSONObject(i);
                    String date=row.optString("week_start","");
                    if(date.isEmpty()||"null".equals(date)) date=row.optString("scanned_at","");
                    String status=row.optString("status","");
                    int term=appConfig==null?1:appConfig.getTermForDate(date);
                    Attendance record=new Attendance(date,status,term);
                    if(term==1)t1.add(record); else if(term==2)t2.add(record); else if(term==3)t3.add(record);
                }
                runOnUiThread(() -> {
                    attendanceTerm1.clear();attendanceTerm1.addAll(t1);
                    attendanceTerm2.clear();attendanceTerm2.addAll(t2);
                    attendanceTerm3.clear();attendanceTerm3.addAll(t3);
                    updateDegreesUI();
                });
            } catch(Exception error) {
                Log.e("ProfileActivity","Supabase attendance load failed",error);
            }
        }).start();
    }

    private void showQRCodeDialog(String qrCodeContent) {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_qr_code);
        ImageView qrCodeImage = dialog.findViewById(R.id.qr_code_image);
        Button closeButton = dialog.findViewById(R.id.close_button);
        try {
            BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
            Bitmap bitmap = barcodeEncoder.encodeBitmap(qrCodeContent, BarcodeFormat.QR_CODE, 600, 600);
            qrCodeImage.setImageBitmap(bitmap);
        } catch (WriterException e) {
            e.printStackTrace();
        }
        closeButton.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(KEY_USER_DATA, (Serializable) user);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_account;
    }
}
