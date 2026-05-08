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
import androidx.core.app.RemoteInput;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.sharerent.R;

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
    private static final String CHANNEL_NAME = "RouteRent Notifications";
    private static final String TAG = "ShareRentFcmService";

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        String title = "RouteRent";
        String body = "You have a new update";

        if (remoteMessage.getNotification() != null) {
            title = remoteMessage.getNotification().getTitle();
            body = remoteMessage.getNotification().getBody();
        } else if (!remoteMessage.getData().isEmpty()) {
            title = remoteMessage.getData().getOrDefault("title", title);
            body = remoteMessage.getData().getOrDefault("body", body);
        }

        String bookingId = valueOrNull(remoteMessage.getData().get("booking_id"));
        String chatId = valueOrNull(remoteMessage.getData().get("chat_id"));
        String userId = valueOrNull(remoteMessage.getData().get("user_id"));
        String userName = valueOrNull(remoteMessage.getData().get("user_name"));
        String notificationType = valueOrNull(remoteMessage.getData().get("notification_type"));
        String referenceId = valueOrNull(remoteMessage.getData().get("reference_id"));

        if (isBlank(userName) && "CHAT_MESSAGE".equals(normalize(notificationType))) {
            userName = title;
        }

        showNotification(title, body, bookingId, chatId, userId, userName, notificationType, referenceId);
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

    private void showNotification(
            String title,
            String body,
            String bookingId,
            String chatId,
            String userId,
            String userName,
            String notificationType,
            String referenceId) {
        createNotificationChannel();
        int notificationId = (int) System.currentTimeMillis();
        PendingIntent pendingIntent = NotificationIntents.createContentPendingIntent(
                this,
                notificationId,
                notificationType,
                bookingId,
                chatId,
                userId,
                userName,
                referenceId);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                .setColor(getColor(R.color.primary_accent))
                .setContentIntent(pendingIntent);

        if (NotificationIntents.shouldAllowInlineReply(notificationType, bookingId, chatId)) {
            RemoteInput remoteInput = new RemoteInput.Builder(NotificationIntents.KEY_TEXT_REPLY)
                    .setLabel("Reply")
                    .build();

            PendingIntent replyPendingIntent = NotificationIntents.createReplyPendingIntent(
                    this,
                    notificationId + 1000,
                    notificationId,
                    bookingId,
                    chatId,
                    userId,
                    userName,
                    notificationType);

            NotificationCompat.Action replyAction = new NotificationCompat.Action.Builder(
                    android.R.drawable.ic_menu_send,
                    "Reply",
                    replyPendingIntent)
                    .addRemoteInput(remoteInput)
                    .setAllowGeneratedReplies(true)
                    .build();

            builder.addAction(replyAction)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE);
        }

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(notificationId, builder.build());
        }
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

    private String valueOrNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String normalize(String value) {
        if (isBlank(value)) {
            return "";
        }
        return value.trim()
                .replace('-', '_')
                .replace(' ', '_')
                .toUpperCase(java.util.Locale.US);
    }
}
