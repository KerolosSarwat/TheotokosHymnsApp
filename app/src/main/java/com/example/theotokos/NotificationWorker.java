package com.example.theotokos;

import static androidx.core.content.ContextCompat.getSystemService;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class NotificationWorker extends Worker {

    private static final String CHANNEL_ID = "scheduled_notification_channel";
    DataCache dataCache;

    public NotificationWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
        dataCache = new DataCache(context);
    }

    @NonNull
    @Override
    public Result doWork() {
        // Create a notification
        NotificationManager notificationManager = (NotificationManager) getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);

        // Create a notification channel (required for Android 8.0 and above)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Scheduled Notifications", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Shows high priority scheduled notifications");
            notificationManager.createNotificationChannel(channel);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "My Channel",
                    NotificationManager.IMPORTANCE_HIGH // 👈 Heads-up popup enabled
            );
            channel.setDescription("Channel for important notifications");
//            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(channel);
        }


        // Build the notification
        if (dataCache.getUser() != null) {
            Notification notification = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                    .setContentTitle("مدرسة ثيؤطوكوس للألحان")
                    .setContentText("مرحباً " + dataCache.getUser().getFullName())
                    .setSmallIcon(R.drawable.oip) // Replace with your icon
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(Notification.DEFAULT_ALL)
                    .build();

            // Show the notification
            notificationManager.notify(1, notification);

            return Result.success();
        } else
            return Result.failure();


    }
}