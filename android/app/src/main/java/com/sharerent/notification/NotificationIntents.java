package com.sharerent.notification;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.sharerent.R;
import com.sharerent.ui.chat.ChatActivity;
import com.sharerent.ui.main.MainActivity;

import java.util.Locale;

public final class NotificationIntents {

    public static final String EXTRA_BOOKING_ID = "extra_booking_id";
    public static final String EXTRA_CHAT_ID = "extra_chat_id";
    public static final String EXTRA_USER_ID = "extra_user_id";
    public static final String EXTRA_USER_NAME = "extra_user_name";
    public static final String EXTRA_NOTIFICATION_TYPE = "extra_notification_type";
    public static final String EXTRA_NAV_DESTINATION_ID = "extra_nav_destination_id";
    public static final String EXTRA_ITEM_ID = "extra_item_id";
    public static final String EXTRA_NOTIFICATION_ID = "extra_notification_id";
    public static final String EXTRA_FOCUS_COMPOSER = "extra_focus_composer";
    public static final String EXTRA_BOOKING_TYPE = "extra_booking_type";
    public static final String KEY_TEXT_REPLY = "notification_text_reply";

    private NotificationIntents() {
    }

    public static Intent createChatIntent(
            Context context,
            @Nullable String bookingId,
            @Nullable String chatId,
            @Nullable String userId,
            @Nullable String userName,
            boolean focusComposer) {
        Intent intent = new Intent(context, ChatActivity.class);
        intent.putExtra(EXTRA_BOOKING_ID, bookingId);
        intent.putExtra(EXTRA_CHAT_ID, chatId);
        intent.putExtra(EXTRA_USER_ID, userId);
        intent.putExtra(EXTRA_USER_NAME, userName);
        intent.putExtra(EXTRA_FOCUS_COMPOSER, focusComposer);
        intent.putExtra("bookingId", bookingId);
        intent.putExtra("chatId", chatId);
        intent.putExtra("userId", userId);
        intent.putExtra("userName", userName);
        intent.putExtra("focusComposer", focusComposer);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return intent;
    }

    public static Intent createMainIntent(
            Context context,
            int destinationId,
            @Nullable String itemId,
            @Nullable String bookingId,
            @Nullable String notificationType) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.putExtra(EXTRA_NAV_DESTINATION_ID, destinationId);
        intent.putExtra(EXTRA_ITEM_ID, itemId);
        intent.putExtra(EXTRA_BOOKING_ID, bookingId);
        intent.putExtra(EXTRA_NOTIFICATION_TYPE, notificationType);
        intent.putExtra("itemId", itemId);
        intent.putExtra("bookingId", bookingId);
        intent.putExtra("booking_id", bookingId);
        intent.putExtra("notification_type", notificationType);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return intent;
    }

    public static PendingIntent createContentPendingIntent(
            Context context,
            int requestCode,
            @Nullable String notificationType,
            @Nullable String bookingId,
            @Nullable String chatId,
            @Nullable String userId,
            @Nullable String userName,
            @Nullable String referenceId) {
        if (shouldOpenChat(notificationType, bookingId, chatId)) {
            Intent mainIntent = createMainIntent(
                    context,
                    R.id.navigation_booking,
                    null,
                    null,
                    null);
            Intent chatIntent = createChatIntent(context, bookingId, chatId, userId, userName, false);
            return PendingIntent.getActivities(
                    context,
                    requestCode,
                    new Intent[]{mainIntent, chatIntent},
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        int destinationId = resolveMainDestination(notificationType);
        String itemId = "NEW_ITEM".equals(normalize(notificationType)) ? referenceId : null;
        Intent intent = createMainIntent(context, destinationId, itemId, bookingId, notificationType);
        return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static PendingIntent createReplyPendingIntent(
            Context context,
            int requestCode,
            int notificationId,
            @Nullable String bookingId,
            @Nullable String chatId,
            @Nullable String userId,
            @Nullable String userName,
            @Nullable String notificationType) {
        Intent intent = new Intent(context, NotificationReplyReceiver.class);
        intent.putExtra(EXTRA_NOTIFICATION_ID, notificationId);
        intent.putExtra(EXTRA_BOOKING_ID, bookingId);
        intent.putExtra(EXTRA_CHAT_ID, chatId);
        intent.putExtra(EXTRA_USER_ID, userId);
        intent.putExtra(EXTRA_USER_NAME, userName);
        intent.putExtra(EXTRA_NOTIFICATION_TYPE, notificationType);
        return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
    }

    public static boolean shouldOpenChat(@Nullable String notificationType, @Nullable String bookingId, @Nullable String chatId) {
        if (!isBlank(chatId)) {
            return true;
        }
        if (isBlank(bookingId)) {
            return false;
        }

        String normalizedType = normalize(notificationType);
        return "CHAT_MESSAGE".equals(normalizedType)
                || "BOOKING_REQUEST".equals(normalizedType)
                || "BOOKING_APPROVED".equals(normalizedType)
                || "BOOKING_ACCEPTED".equals(normalizedType)
                || "BOOKING_REJECTED".equals(normalizedType);
    }

    public static boolean shouldAllowInlineReply(
            @Nullable String notificationType,
            @Nullable String bookingId,
            @Nullable String chatId) {
        if (!shouldOpenChat(notificationType, bookingId, chatId)) {
            return false;
        }

        String normalizedType = normalize(notificationType);
        return normalizedType.isEmpty()
                || "CHAT_MESSAGE".equals(normalizedType)
                || "BOOKING_REQUEST".equals(normalizedType)
                || "BOOKING_APPROVED".equals(normalizedType)
                || "BOOKING_ACCEPTED".equals(normalizedType);
    }

    public static int resolveMainDestination(@Nullable String notificationType) {
        String normalizedType = normalize(notificationType);
        if ("BOOKING_REQUEST".equals(normalizedType)
                || "BOOKING_APPROVED".equals(normalizedType)
                || "BOOKING_ACCEPTED".equals(normalizedType)
                || "BOOKING_REJECTED".equals(normalizedType)) {
            return R.id.navigation_booking;
        }
        if ("NEW_RIDE".equals(normalizedType)) {
            return R.id.navigation_routeshare;
        }
        if ("KYC_REQUEST".equals(normalizedType)
                || "KYC_APPROVED".equals(normalizedType)
                || "KYC_REJECTED".equals(normalizedType)) {
            return R.id.navigation_profile;
        }
        if ("NEW_ITEM".equals(normalizedType)) {
            return R.id.navigation_marketplace;
        }
        return R.id.navigation_notifications;
    }

    private static String normalize(@Nullable String rawValue) {
        if (rawValue == null) {
            return "";
        }
        return rawValue.trim()
                .replace('-', '_')
                .replace(' ', '_')
                .toUpperCase(Locale.US);
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }
}
