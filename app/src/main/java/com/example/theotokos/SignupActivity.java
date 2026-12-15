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
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;


import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class SignupActivity extends AppCompatActivity {

    private EditText etFullName, etPhone, etAddress, etFatherPhone, etMotherPhone;
    private CheckBox cbIsDeacon;
    private String selectedBirthDate = "";
    private SupabaseAuthClient supabaseClient;
    private AutoCompleteTextView spChurch;
    private RadioGroup rgGender;
    private AutoCompleteTextView spStudentLevel;
    private Button btnSignup, btnPickDate;
    private TextView tvBack;
    private String genderValue = "";
    private final String[] studentLevels = {"حضانة", "تمهيدى", "KG1", "KG2", "أولى ابتدائى", "ثانية ابتدائى", "ثالثة ابتدائى", "رابعة ابتدائى", "خامسة ابتدائى", "سادسة ابتدائى", "المستوى الأول", "المستوى الثانى", "ثانوى"};
    private final String[] churchList = {"كنيسة مارمرقس ومارلوقا بالمقطم", "كنيسة القديس سمعان الخراز", "كنيسة الأنبا كاراس السائح", "كنيسة السيدة العذراء مريم والأنبا صموئيل المعترف", "كنيسة العذراء مريم والشهيد أبانوب", "كنيسة الأنبا موسى الأسود", "غير محدد", "كنيسة العذراء مريم (غير محددة التسمية)"};
    private DataCache dataCache;
    private String userID;
    private DatePickerDialog.OnDateSetListener dateSetListener;
    private String selectedLevel = "";
    private String selectedChurch = "";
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

            supabaseClient = new SupabaseAuthClient(this);
            dataCache = DataCache.getInstance(this);

            initializeViews();
            setupLevelSpinner();
            setupChurchSpinner();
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
        etFatherPhone = findViewById(R.id.etFatherPhone);
        etMotherPhone = findViewById(R.id.etMotherPhone);
        cbIsDeacon = findViewById(R.id.cbIsDeacon);
        spChurch = findViewById(R.id.spChurch);
        rgGender = findViewById(R.id.rgGender);
        spStudentLevel = findViewById(R.id.spStudentLevel);
        btnSignup = findViewById(R.id.btnSignup);
    }

    private void setupLevelSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, studentLevels);
        spStudentLevel.setAdapter(adapter);
        spStudentLevel.setOnItemClickListener((parent, view, position, id) -> {
            selectedLevel = parent.getItemAtPosition(position).toString();
        });
    }

    private void setupChurchSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, churchList);
        spChurch.setAdapter(adapter);
        spChurch.setOnItemClickListener((parent, view, position, id) -> {
            selectedChurch = parent.getItemAtPosition(position).toString();
        });
    }

    private void setupDatePicker() {
        dateSetListener = (view, year, month, day) -> {
            month = month + 1;
            selectedBirthDate = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day);
            btnPickDate.setText(String.format(java.util.Locale.US, "%02d/%02d/%04d", day, month, year));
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
        rgGender.setOnCheckedChangeListener((group, checkedId) -> {
            cbIsDeacon.setVisibility(checkedId == R.id.rbMale ? android.view.View.VISIBLE : android.view.View.GONE);
            if (checkedId != R.id.rbMale) cbIsDeacon.setChecked(false);
        });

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

        if (!etFatherPhone.getText().toString().trim().isEmpty() && etFatherPhone.getText().toString().trim().length() != 11) { showToast("رقم هاتف الأب يجب أن يكون 11 رقم"); return false; }
        if (!etMotherPhone.getText().toString().trim().isEmpty() && etMotherPhone.getText().toString().trim().length() != 11) { showToast("رقم هاتف الأم يجب أن يكون 11 رقم"); return false; }
        if (selectedBirthDate.isEmpty()) { showToast("برجاء اختيار تاريخ الميلاد"); return false; }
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
        btnSignup.setEnabled(false);
        btnSignup.setText("جارٍ إرسال طلب التسجيل...");
        try {
            org.json.JSONObject payload = new org.json.JSONObject();
            payload.put("full_name", etFullName.getText().toString().trim());
            payload.put("phone", etPhone.getText().toString().trim());
            payload.put("birthdate", selectedBirthDate);
            payload.put("gender", genderValue);
            payload.put("address", etAddress.getText().toString().trim());
            payload.put("church", spChurch.getText().toString().trim());
            payload.put("level", selectedLevel);
            payload.put("father_phone", etFatherPhone.getText().toString().trim());
            payload.put("mother_phone", etMotherPhone.getText().toString().trim());
            payload.put("is_deacon", "Male".equals(genderValue) && cbIsDeacon.isChecked());

            new Thread(() -> {
                try {
                    supabaseClient.submitStudentApplication(payload);
                    runOnUiThread(() -> new androidx.appcompat.app.AlertDialog.Builder(this)
                            .setTitle("تم استلام طلبك")
                            .setMessage("تم إرسال بيانات التسجيل بنجاح. سيقوم فريق المدرسة بمراجعة الطلب والتواصل معك.")
                            .setCancelable(false)
                            .setPositiveButton("حسناً", (dialog, which) -> finish())
                            .show());
                } catch (Exception e) {
                    Log.e(TAG, "Supabase signup failed", e);
                    runOnUiThread(() -> {
                        btnSignup.setEnabled(true);
                        btnSignup.setText("إرسال التسجيل");
                        showToast("تعذر إرسال الطلب: " + e.getMessage());
                    });
                }
            }).start();
        } catch (Exception e) {
            btnSignup.setEnabled(true);
            btnSignup.setText("إرسال التسجيل");
            showToast("تعذر تجهيز بيانات التسجيل");
        }
    }

    public static String generateCodeWithDateUtils() {
        long now = System.currentTimeMillis();
        return android.text.format.DateFormat.format("yyyyMMddHHmmss", now).toString();
    }
}
