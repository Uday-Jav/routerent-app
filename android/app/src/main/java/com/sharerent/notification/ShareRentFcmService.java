package com.sharerent.notification;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.RingtoneManager;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.sharerent.R;
import com.sharerent.ui.main.MainActivity;

/**
 * FCM Messaging Service - receives push notifications from Firebase.
 *
 * Handles:
 * - Booking request/approval/rejection notifications
 * - Payment confirmation
 * - Chat messages (badge count)
 * - Trip updates
 */
public class ShareRentFcmService extends FirebaseMessagingService {

    private static final String CHANNEL_ID = "sharerent_notifications";
    private static final String CHANNEL_NAME = "ShareRent Notifications";
    private static final String TAG = "ShareRentFcmService";

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        String title = "ShareRent";
        String body = "You have a new update";

        if (remoteMessage.getNotification() != null) {
            title = remoteMessage.getNotification().getTitle();
            body = remoteMessage.getNotification().getBody();
        } else if (!remoteMessage.getData().isEmpty()) {
            title = remoteMessage.getData().getOrDefault("title", title);
            body = remoteMessage.getData().getOrDefault("body", body);
        }

        String bookingId = remoteMessage.getData().get("booking_id");
        showNotification(title, body, bookingId);
    }

    /**
     * Called when FCM token is refreshed.
     * Must sync new token to backend so notifications keep working.
     */
    @Override
    public void onNewToken(String token) {
        super.onNewToken(token);
        syncTokenToBackend(token);
    }

    private void showNotification(String title, String body, String bookingId) {
        createNotificationChannel();

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (bookingId != null) {
            intent.putExtra("booking_id", bookingId);
        }

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                .setColor(getColor(R.color.primary_accent))
                .setContentIntent(pendingIntent);

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        int notifId = (int) System.currentTimeMillis();
        manager.notify(notifId, builder.build());
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Booking and payment notifications");
            channel.enableLights(true);
            channel.enableVibration(true);

            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private void syncTokenToBackend(String token) {
        new Thread(() -> {
            try {
                String accessToken = com.sharerent.ShareRentApp.getInstance()
                        .getSessionManager()
                        .getAccessToken();
                if (accessToken == null || accessToken.isBlank()) {
                    Log.d(TAG, "Skipping token sync: no active session.");
                    return;
                }

                java.util.Map<String, String> body = new java.util.HashMap<>();
                body.put("deviceToken", token);

                retrofit2.Response<java.util.Map<String, String>> response = com.sharerent.data.remote.ApiClient
                        .createService(com.sharerent.data.remote.ShareRentApi.class)
                        .updateDeviceToken(body)
                        .execute();

                if (!response.isSuccessful()) {
                    Log.w(TAG, "Device token sync failed with status " + response.code());
                }
            } catch (Exception e) {
                Log.w(TAG, "Device token sync failed", e);
            }
        }).start();
    }
}
