package com.example.theotokos;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

public class LoginActivity extends AppCompatActivity {

    private EditText etUsername;
    private TextInputLayout usernameLayout;
    private DataCache dataCache;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_CAMERA_PERMISSION = 101;
    User user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        etUsername = findViewById(R.id.etUsername);
        usernameLayout = findViewById(R.id.usernameLayout);
        Button btnLogin = findViewById(R.id.btnLogin);
        dataCache = DataCache.getInstance(this);

        try {
            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQUEST_STORAGE_PERMISSION);
            
            fetchConfig(); // Always fetch/update config

            user = dataCache.getUser();
            if (user != null) {
                navigateToMainActivity();
            }
        } catch (Exception ex) {
            dataCache.clearCache();
        }

        usernameLayout.setEndIconOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
            } else {
                startQRScanner();
            }
        });

        btnLogin.setOnClickListener(view -> {
            String username = etUsername.getText().toString();
            performLogin(username);
        });
    }

    private void fetchConfig() {
        FirebaseDatabase.getInstance().getReference("config")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        AppConfig config = snapshot.getValue(AppConfig.class);
                        if (config != null) {
                            dataCache.saveConfig(config);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.e("LoginActivity", "Config fetch cancelled", error.toException());
                    }
                });
    }

    private void startQRScanner() {
        IntentIntegrator integrator = new IntentIntegrator(this);
        integrator.setPrompt("امسح كود المستخدم الخاص بك");
        integrator.setOrientationLocked(false);
        integrator.setCaptureActivity(CaptureActivityPortrait.class);
        integrator.setBeepEnabled(true);
        integrator.initiateScan();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null) {
            if (result.getContents() != null) {
                if (etUsername != null) {
                    etUsername.setText(result.getContents());
                    performLogin(result.getContents());
                }
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void performLogin(String username) {
        try {
            if (username.isEmpty()) {
                Toast.makeText(LoginActivity.this, "برجاء ادخال كود المستخدم", Toast.LENGTH_LONG).show();
            } else {
                if (NetworkUtils.isNetworkConnected(LoginActivity.this)) {
                    FirebaseDatabase.getInstance().getReference("users").child(username).get().addOnCompleteListener(task -> {
                        if (task.isSuccessful() && task.getResult().exists()) {
                            user = task.getResult().getValue(User.class);
                            if (user != null) {
                                if (user.isActive()) {
                                    dataCache.saveUser(user);
                                    navigateToMainActivity();
                                } else {
                                    Toast.makeText(LoginActivity.this, "برجاء التواصل مع الخادم المسئول لتفعيل الكود", Toast.LENGTH_LONG).show();
                                }
                            }
                        } else {
                            Toast.makeText(LoginActivity.this, "المستخدم غير موجود", Toast.LENGTH_LONG).show();
                        }
                    });
                } else {
                    Toast.makeText(LoginActivity.this, "برجاء الاتصال بالانترنت", Toast.LENGTH_LONG).show();
                }
            }
        } catch (Exception ex) {
            Log.e("performLogin: ", ex.getMessage());
        }
    }

    private void navigateToMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startQRScanner();
            } else {
                Toast.makeText(this, "Camera permission is required to scan QR code", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
