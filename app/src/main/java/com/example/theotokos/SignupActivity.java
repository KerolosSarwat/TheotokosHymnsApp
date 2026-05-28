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
    private final String[] studentLevels = {"KG1", "KG2", "أولى ابتدائى", "ثانية ابتدائى", "ثالثة ابتدائى", "رابعة ابتدائى", "خامسة ابتدائى", "سادسة ابتدائى", "اعدادى", "ثانوى", "جامعيين و خريجين"};
    private final String[] churchList = {"كنيسة العذراء مريم و الشهيد أبانوب النهيسى", "كنيسة العذراء مريم و الأنبا صموئيل المعترف", "كنيسة الأنبا كاراس السائح", "كنيسة الأنبا موسى الأسود", "كنيسة القديس سمعان الخراز","أخرى"};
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

            FirebaseApp.initializeApp(this);
            fAuth = FirebaseAuth.getInstance();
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
