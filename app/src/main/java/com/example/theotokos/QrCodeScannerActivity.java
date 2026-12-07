package com.example.theotokos;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.FirebaseApp;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;

public class QrCodeScannerActivity extends AppCompatActivity {

    private static final String TAG = "QrCodeScanner";
    private static final int SCAN_RETRY_DELAY = 1000; // 1 second between scans
    private static final int MAX_RETRY_ATTEMPTS = 3;
    
    private DataCache dataCache;
    private SupabaseAuthClient supabaseAuth;
    private Set<String> scannedStudentsInSession;
    private int successfulScans = 0;
    private boolean isProcessing = false;
    private boolean isDestroyed = false;
    private Handler scanRetryHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_code_scanner);
        
        try {
            FirebaseApp.initializeApp(this);
            dataCache = DataCache.getInstance(this);
            supabaseAuth = new SupabaseAuthClient(this);
            User currentUser = dataCache.getUser();
            if (currentUser == null || (!currentUser.isAdmin() && !currentUser.isServant())) {
                Toast.makeText(this, "غير مصرح لك بفتح ماسح الحضور", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            scannedStudentsInSession = new HashSet<>();
            scanRetryHandler = new Handler(Looper.getMainLooper());
        } catch (Exception e) {
            Log.e(TAG, "Error initializing activity", e);
            showErrorAndFinish("فشل في تهيئة النظام");
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        try {
            super.onActivityResult(requestCode, resultCode, data);
            IntentResult intentResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
            
            if (intentResult != null) {
                if (intentResult.getContents() == null) {
                    // User cancelled - go back to MainActivity
                    finishScanning();
                } else {
                    String scannedContent = intentResult.getContents();
                    if (scannedContent != null && !scannedContent.trim().isEmpty()) {
                        markAttendance(scannedContent.trim());
                    } else {
                        Toast.makeText(this, "⚠️ كود غير صالح", Toast.LENGTH_SHORT).show();
                        scheduleNextScan();
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onActivityResult", e);
            handleException(e, "خطأ في معالجة المسح");
            scheduleNextScan();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isProcessing && !isDestroyed) {
            try {
                startScanning();
            } catch (Exception e) {
                Log.e(TAG, "Error starting scanner", e);
                handleException(e, "فشل في بدء الماسح الضوئي");
            }
        }
    }

    private void startScanning() {
        try {
            if (isDestroyed) return;
            
            IntentIntegrator intentIntegrator = new IntentIntegrator(this);
            intentIntegrator.setPrompt("امسح كود الطالب لتسجيل الحضور\nتم المسح: " + successfulScans);
            intentIntegrator.setOrientationLocked(false);
            intentIntegrator.setCaptureActivity(CaptureActivityPortrait.class);
            intentIntegrator.setBeepEnabled(true);
            intentIntegrator.initiateScan();
        } catch (Exception e) {
            Log.e(TAG, "Error in startScanning", e);
            handleException(e, "فشل في فتح الماسح الضوئي");
        }
    }

    public void markAttendance(String studentCode) {
        if (isProcessing || isDestroyed) return;
        if (studentCode == null || studentCode.trim().isEmpty()) {
            Toast.makeText(this, "كود الطالب غير صالح", Toast.LENGTH_SHORT).show();
            scheduleNextScan();
            return;
        }

        isProcessing = true;
        new Thread(() -> {
            try {
                org.json.JSONObject result = supabaseAuth.recordStageAttendance(studentCode.trim());
                String status = result.optString("status", "");
                String name = result.optString("student_name", "طالب");
                String level = result.optString("level", "");

                runOnUiThread(() -> {
                    if (isDestroyed) return;
                    String message;
                    switch (status) {
                        case "present":
                            message = "تم تسجيل الحضور: " + name + " - " + level;
                            break;
                        case "late":
                            message = "تم تسجيل الحضور متأخرًا: " + name + " - " + level;
                            break;
                        case "already_recorded":
                            message = "تم تسجيل حضور الطالب هذا الأسبوع بالفعل: " + name;
                            break;
                        default:
                            message = "لم يتم تأكيد تسجيل الحضور";
                            break;
                    }
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    if ("present".equals(status) || "late".equals(status)) successfulScans++;
                    scheduleNextScan();
                });
            } catch (Exception error) {
                Log.e(TAG, "Supabase attendance recording failed", error);
                runOnUiThread(() -> {
                    if (isDestroyed) return;
                    String message = error.getMessage();
                    Toast.makeText(this,
                            message == null ? "تعذر تسجيل الحضور. حاول مرة أخرى." : message,
                            Toast.LENGTH_LONG).show();
                    scheduleNextScan();
                });
            }
        }).start();
    }

    private void scheduleNextScan() {
        try {
            if (scanRetryHandler != null && !isDestroyed) {
                scanRetryHandler.postDelayed(() -> {
                    isProcessing = false;
                    if (!isDestroyed) {
                        startScanning();
                    }
                }, SCAN_RETRY_DELAY);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error scheduling next scan", e);
            isProcessing = false;
        }
    }

    private void handleException(Exception e, String userMessage) {
        try {
            Log.e(TAG, userMessage, e);
            if (!isDestroyed) {
                Toast.makeText(this, userMessage, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception ex) {
            Log.e(TAG, "Error in handleException", ex);
        }
    }

    private void showErrorAndFinish(String message) {
        try {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            finishScanning();
        } catch (Exception e) {
            Log.e(TAG, "Error showing error message", e);
            finish();
        }
    }

    private void finishScanning() {
        try {
            Intent intent = new Intent(QrCodeScannerActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        } catch (Exception e) {
            Log.e(TAG, "Error finishing activity", e);
            finish();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        isProcessing = false;
    }

    @Override
    protected void onDestroy() {
        try {
            isDestroyed = true;
            if (scanRetryHandler != null) {
                scanRetryHandler.removeCallbacksAndMessages(null);
            }
            scanRetryHandler = null;
            scannedStudentsInSession = null;
            dataCache = null;
            supabaseAuth = null;
        } catch (Exception e) {
            Log.e(TAG, "Error in onDestroy", e);
        } finally {
            super.onDestroy();
        }
    }
}
