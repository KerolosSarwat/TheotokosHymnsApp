package com.example.theotokos;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class SignupActivity extends AppCompatActivity {

    private EditText etFullName, etPhone, etAddress;
    private AutoCompleteTextView spChurch;
    private RadioGroup rgGender;
    private AutoCompleteTextView spStudentLevel;
    private Button btnSignup, btnPickDate;
    private TextView tvBack;
    private String genderValue = "";
    private FirebaseAuth fAuth;
    private final List<JSONObject> referenceStages = new ArrayList<>();
    private final List<JSONObject> referenceChurches = new ArrayList<>();
    private DataCache dataCache;
    private String userID;
    private DatePickerDialog.OnDateSetListener dateSetListener;
    private String selectedLevel = "";
    private String selectedChurch = "";
    private String selectedStageId = "";
    private String selectedChurchId = "";
    private static final String TAG = "SignupActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_signup);
            EdgeToEdge.enable(this);

            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }

            FirebaseApp.initializeApp(this);
            fAuth = FirebaseAuth.getInstance();
            dataCache = DataCache.getInstance(this);

            initializeViews();
            setupLevelSpinner();
            setupChurchSpinner();
            loadReferenceData();
            setupDatePicker();
            setupClickListeners();

            userID = generateCodeWithDateUtils();
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "حدث خطأ أثناء تحميل الصفحة", Toast.LENGTH_SHORT).show();
        }
    }

    private void initializeViews() {
        tvBack = findViewById(R.id.tvBack);
        btnPickDate = findViewById(R.id.btnPickDate);
        etFullName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);
        etAddress = findViewById(R.id.etAddress);
        spChurch = findViewById(R.id.spChurch);
        rgGender = findViewById(R.id.rgGender);
        spStudentLevel = findViewById(R.id.spStudentLevel);
        btnSignup = findViewById(R.id.btnSignup);
    }

    private void setupLevelSpinner() {
        spStudentLevel.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        spStudentLevel.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < referenceStages.size()) {
                JSONObject stage = referenceStages.get(position);
                selectedLevel = stage.optString("name", "");
                selectedStageId = stage.optString("id", "");
            }
        });
    }

    private void setupChurchSpinner() {
        spChurch.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        spChurch.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < referenceChurches.size()) {
                JSONObject church = referenceChurches.get(position);
                selectedChurch = church.optString("name", "");
                selectedChurchId = church.optString("id", "");
            }
        });
    }

    private void loadReferenceData() {
        btnSignup.setEnabled(false);
        new Thread(() -> {
            try {
                SupabaseAuthClient api = new SupabaseAuthClient(this);
                JSONArray stageRows = api.loadReferenceStages();
                JSONArray churchRows = api.loadReferenceChurches();
                List<JSONObject> loadedStages = new ArrayList<>();
                List<JSONObject> loadedChurches = new ArrayList<>();
                List<String> stageNames = new ArrayList<>();
                List<String> churchNames = new ArrayList<>();
                for (int i = 0; i < stageRows.length(); i++) {
                    JSONObject row = stageRows.optJSONObject(i);
                    if (row != null && !row.optString("id", "").isEmpty()) {
                        loadedStages.add(row);
                        stageNames.add(row.optString("name", ""));
                    }
                }
                for (int i = 0; i < churchRows.length(); i++) {
                    JSONObject row = churchRows.optJSONObject(i);
                    if (row != null && !row.optString("id", "").isEmpty()) {
                        loadedChurches.add(row);
                        churchNames.add(row.optString("name", ""));
                    }
                }
                runOnUiThread(() -> {
                    referenceStages.clear();
                    referenceStages.addAll(loadedStages);
                    referenceChurches.clear();
                    referenceChurches.addAll(loadedChurches);
                    spStudentLevel.setAdapter(new ArrayAdapter<>(this,
                            android.R.layout.simple_dropdown_item_1line, stageNames));
                    spChurch.setAdapter(new ArrayAdapter<>(this,
                            android.R.layout.simple_dropdown_item_1line, churchNames));
                    btnSignup.setEnabled(!stageNames.isEmpty() && !churchNames.isEmpty());
                    if (stageNames.isEmpty() || churchNames.isEmpty()) {
                        showToast("قوائم المراحل والكنائس غير متاحة حاليًا.");
                    }
                });
            } catch (Exception error) {
                Log.e(TAG, "Could not load reference lists", error);
                runOnUiThread(() -> {
                    btnSignup.setEnabled(false);
                    showToast("تعذر تحميل المراحل والكنائس: " + error.getMessage());
                });
            }
        }).start();
    }

    private void setupDatePicker() {
        dateSetListener = (view, year, month, day) -> {
            month = month + 1;
            String date = day + "-" + month + "-" + year;
            btnPickDate.setText(date);
        };

        btnPickDate.setOnClickListener(view -> {
            Calendar calendar = Calendar.getInstance();
            int year = calendar.get(Calendar.YEAR);
            int month = calendar.get(Calendar.MONTH);
            int day = calendar.get(Calendar.DAY_OF_MONTH);
            DatePickerDialog datePickerDialog = new DatePickerDialog(this, android.R.style.Theme_Holo_Light_Dialog_MinWidth, dateSetListener, year, month, day);
            if (datePickerDialog.getWindow() != null) {
                datePickerDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
            datePickerDialog.show();
        });
    }

    private void setupClickListeners() {
        tvBack.setOnClickListener(v -> finish());

        btnSignup.setOnClickListener(view -> {
            if (validateForm()) {
                submitData();
            }
        });
    }

    private boolean validateForm() {
        int checkedId = rgGender.getCheckedRadioButtonId();
        if (checkedId == R.id.rbMale) {
            genderValue = "Male";
        } else if (checkedId == R.id.rbFemale) {
            genderValue = "Female";
        } else {
            genderValue = "";
        }

        if (etFullName.getText().toString().trim().isEmpty()) {
            showToast("برجاء كتابة الأسم بالكامل");
            return false;
        }

        String phone = etPhone.getText().toString().trim();
        if (phone.length() != 11) {
            showToast("رقم الهاتف يجب أن يكون 11 رقم");
            return false;
        }

        if (btnPickDate.getText().toString().equals(getString(R.string.date_hint)) || btnPickDate.getText().toString().isEmpty()) {
            showToast("برجاء اختيار تاريخ الميلاد");
            return false;
        }

        if (etAddress.getText().toString().trim().isEmpty()) {
            showToast("برجاء كتابة العنوان");
            return false;
        }

        if (selectedChurch.isEmpty() && spChurch.getText().toString().trim().isEmpty()) {
            showToast("برجاء اختيار اسم الكنيسة");
            return false;
        }

        if (genderValue.isEmpty()) {
            showToast("برجاء اختيار النوع");
            return false;
        }

        if (selectedLevel.isEmpty()) {
            showToast("برجاء اختيار المرحلة الدراسية");
            return false;
        }

        return true;
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void submitData() {
        try {
            DatabaseReference database = FirebaseDatabase.getInstance().getReference("penddingUsers");
            
            Term term = new Term();
            Degree degrees = new Degree(term, term, term);
            List<String> attendance = new ArrayList<>();
            
            User user = new User(
                    etFullName.getText().toString().trim(),
                    etPhone.getText().toString().trim(),
                    btnPickDate.getText().toString(),
                    genderValue,
                    etAddress.getText().toString().trim(),
                    spChurch.getText().toString().trim(),
                    selectedLevel,
                    degrees,
                    false,
                    attendance
            );

            user.setChurchId(selectedChurchId);
            user.setStageId(selectedStageId);
            user.setCode(userID);
            String email = user.getCode() + "@theotokos.com";
            String password = user.getCode();

            fAuth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            database.child(userID).setValue(user)
                                    .addOnCompleteListener(t -> {
                                        showToast("تم إرسال طلب التسجيل بنجاح");
                                        startActivity(new Intent(SignupActivity.this, MainActivity.class));
                                        finish();
                                    })
                                    .addOnFailureListener(e -> {
                                        showToast("خطأ في حفظ البيانات: " + e.getMessage());
                                    });
                        }
                    })
                    .addOnFailureListener(e -> {
                        showToast("خطأ في إنشاء الحساب: " + e.getMessage());
                    });
        } catch (Exception e) {
            Log.e(TAG, "Error in submitData", e);
            showToast("حدث خطأ غير متوقع");
        }
    }

    public static String generateCodeWithDateUtils() {
        long now = System.currentTimeMillis();
        return android.text.format.DateFormat.format("yyyyMMddHHmmss", now).toString();
    }
}
