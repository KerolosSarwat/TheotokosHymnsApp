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

    @RequiresApi(api = Build.VERSION_CODES.O)
    public void markAttendance(String studentId) {
        if (isProcessing || isDestroyed) {
            return;
        }
        
        try {
            isProcessing = true;
            
            // Validate student ID
            if (studentId == null || studentId.isEmpty()) {
                Toast.makeText(this, "⚠️ معرف الطالب غير صالح", Toast.LENGTH_SHORT).show();
                scheduleNextScan();
                return;
            }
            
            // Check if already scanned in this session
            if (scannedStudentsInSession != null && scannedStudentsInSession.contains(studentId)) {
                Toast.makeText(this, "⚠️ تم مسح هذا الطالب في هذه الجلسة", Toast.LENGTH_SHORT).show();
                scheduleNextScan();
                return;
            }
            
            String fullDateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            String dateOnly = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            
            int term = 1;
            try {
                AppConfig config = dataCache != null ? dataCache.getConfig() : null;
                if (config != null) {
                    term = config.getCurrentTermValue();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error getting term config", e);
            }

            final int finalTerm = term;
            DatabaseReference attendanceRef = FirebaseDatabase.getInstance()
                    .getReference("attendance").child(studentId);

            // Check if student already attended today
            attendanceRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    try {
                        if (isDestroyed) return;
                        
                        boolean alreadyAttended = false;
                        for (DataSnapshot child : snapshot.getChildren()) {
                            try {
                                Attendance existingAttendance = child.getValue(Attendance.class);
                                if (existingAttendance != null && 
                                    existingAttendance.getDate() != null && 
                                    existingAttendance.getDate().startsWith(dateOnly)) {
                                    alreadyAttended = true;
                                    break;
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing attendance data", e);
                            }
                        }

                        if (alreadyAttended) {
                            Toast.makeText(QrCodeScannerActivity.this, 
                                "⚠️ تم تسجيل حضور هذا الطالب اليوم", Toast.LENGTH_SHORT).show();
                            scheduleNextScan();
                        } else {
                            saveAttendance(studentId, fullDateTime, finalTerm);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error in onDataChange", e);
                        handleException(e, "خطأ في التحقق من الحضور");
                        scheduleNextScan();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e(TAG, "Database error: " + error.getMessage());
                    if (!isDestroyed) {
                        Toast.makeText(QrCodeScannerActivity.this, 
                            "❌ خطأ في قاعدة البيانات", Toast.LENGTH_SHORT).show();
                        scheduleNextScan();
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error in markAttendance", e);
            handleException(e, "خطأ في تسجيل الحضور");
            scheduleNextScan();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private void saveAttendance(String studentId, String fullDateTime, int term) {
        try {
            if (isDestroyed) return;
            
            Attendance attendance = new Attendance(fullDateTime, "تم الحضور", term);
            DatabaseReference attendanceRef = FirebaseDatabase.getInstance()
                    .getReference("attendance").child(studentId);

            DatabaseReference userRef = FirebaseDatabase.getInstance()
                    .getReference("users").child(studentId);

            userRef.get().addOnSuccessListener(dataSnapshot -> {
                try {
                    if (isDestroyed) return;
                    
                    if (dataSnapshot.exists()) {
                        String name = dataSnapshot.child("fullName").getValue(String.class);
                        String level = dataSnapshot.child("level").getValue(String.class);
                        
                        if (name == null) name = "غير معروف";
                        if (level == null) level = "غير محدد";
                        
                        final String finalName = name;
                        final String finalLevel = level;

                        attendanceRef.push().setValue(attendance)
                            .addOnSuccessListener(task -> {
                                try {
                                    if (isDestroyed) return;
                                    
                                    // Mark as successfully scanned
                                    if (scannedStudentsInSession != null) {
                                        scannedStudentsInSession.add(studentId);
                                    }
                                    successfulScans++;
                                    
                                    String message = "✅ " + finalName + " - " + finalLevel;
                                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                                    
                                    scheduleNextScan();
                                } catch (Exception e) {
                                    Log.e(TAG, "Error after successful save", e);
                                    scheduleNextScan();
                                }
                            })
                            .addOnFailureListener(task -> {
                                Log.e(TAG, "Failed to save attendance", task);
                                if (!isDestroyed) {
                                    Toast.makeText(this, "❌ فشل الحفظ", Toast.LENGTH_SHORT).show();
                                    scheduleNextScan();
                                }
                            });
                    } else {
                        Toast.makeText(this, "❌ الطالب غير موجود", Toast.LENGTH_SHORT).show();
                        scheduleNextScan();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in user data callback", e);
                    handleException(e, "خطأ في معالجة بيانات الطالب");
                    scheduleNextScan();
                }
            }).addOnFailureListener(e -> {
                Log.e(TAG, "Failed to get user data", e);
                if (!isDestroyed) {
                    Toast.makeText(this, "❌ خطأ في جلب البيانات", Toast.LENGTH_SHORT).show();
                    scheduleNextScan();
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error in saveAttendance", e);
            handleException(e, "خطأ في حفظ الحضور");
            scheduleNextScan();
        }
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
        } catch (Exception e) {
            Log.e(TAG, "Error in onDestroy", e);
        } finally {
            super.onDestroy();
        }
    }
}
