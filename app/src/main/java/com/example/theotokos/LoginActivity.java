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
    private Button btnLogin;
    private DataCache dataCache;
    private SupabaseAuthClient supabaseAuth;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_CAMERA_PERMISSION = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        etUsername = findViewById(R.id.etUsername);
        usernameLayout = findViewById(R.id.usernameLayout);
        btnLogin = findViewById(R.id.btnLogin);
        dataCache = DataCache.getInstance(this);
        supabaseAuth = new SupabaseAuthClient(this);

        if (getSupportActionBar() != null) getSupportActionBar().hide();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_STORAGE_PERMISSION);
        }

        // Firebase is still used by other legacy screens for app configuration/content.
        fetchConfig();

        usernameLayout.setEndIconOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.CAMERA},
                        REQUEST_CAMERA_PERMISSION);
            } else {
                startQRScanner();
            }
        });

        btnLogin.setOnClickListener(view ->
                performLogin(etUsername.getText().toString().trim()));

        restoreExistingSession();
    }

    private void fetchConfig() {
        FirebaseDatabase.getInstance().getReference("config")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        AppConfig config = snapshot.getValue(AppConfig.class);
                        if (config != null) dataCache.saveConfig(config);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.e("LoginActivity", "Config fetch cancelled", error.toException());
                    }
                });
    }

    private void restoreExistingSession() {
        User cachedUser = dataCache.getUser();
        if (cachedUser == null || !supabaseAuth.hasStoredSession()) {
            dataCache.clearUser();
            supabaseAuth.clearSession();
            return;
        }

        setLoginEnabled(false);
        new Thread(() -> {
            try {
                boolean refreshed = supabaseAuth.refreshStoredSession();
                if (refreshed) {
                    User restoredUser = dataCache.getUser();
                    supabaseAuth.refreshStaffAccess(restoredUser);
                    dataCache.saveUser(restoredUser);
                }
                runOnUiThread(() -> {
                    if (refreshed) {
                        navigateToMainActivity();
                    } else {
                        dataCache.clearUser();
                        setLoginEnabled(true);
                    }
                });
            } catch (Exception error) {
                Log.w("LoginActivity", "Could not restore Supabase session", error);
                supabaseAuth.clearSession();
                dataCache.clearUser();
                runOnUiThread(() -> setLoginEnabled(true));
            }
        }).start();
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
                etUsername.setText(result.getContents());
                performLogin(result.getContents().trim());
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void performLogin(String code) {
        if (code.isEmpty()) {
            Toast.makeText(this, "برجاء ادخال كود المستخدم", Toast.LENGTH_LONG).show();
            return;
        }
        if (!NetworkUtils.isNetworkConnected(this)) {
            Toast.makeText(this, "برجاء الاتصال بالانترنت", Toast.LENGTH_LONG).show();
            return;
        }

        setLoginEnabled(false);
        new Thread(() -> {
            try {
                SupabaseAuthClient.LoginProfile profile = supabaseAuth.loginWithCode(code);

                User loggedInUser = new User();
                loggedInUser.setCode(code);
                loggedInUser.setFullName(profile.fullName);
                loggedInUser.setActive(true);
                loggedInUser.setAccountRole(profile.role);
                loggedInUser.setAdmin(profile.isGeneralAdmin);
                loggedInUser.setServant(profile.isServant);
                loggedInUser.setCanManageAttendance(profile.canManageAttendance);
                loggedInUser.setAssignedStages(profile.assignedStages);
                dataCache.saveUser(loggedInUser);

                runOnUiThread(this::navigateToMainActivity);
            } catch (Exception error) {
                Log.w("LoginActivity", "Supabase code login failed", error);
                runOnUiThread(() -> {
                    setLoginEnabled(true);
                    Toast.makeText(LoginActivity.this,
                            error.getMessage() == null ? "تعذر تسجيل الدخول، راجع الكود وحاول مرة أخرى" : error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void setLoginEnabled(boolean enabled) {
        btnLogin.setEnabled(enabled);
        btnLogin.setAlpha(enabled ? 1.0f : 0.55f);
    }

    private void navigateToMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startQRScanner();
            } else {
                Toast.makeText(this, "Camera permission is required to scan QR code",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }
}
