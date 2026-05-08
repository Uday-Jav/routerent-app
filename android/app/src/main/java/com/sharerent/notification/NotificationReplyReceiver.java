package com.sharerent.notification;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.core.app.RemoteInput;

import com.sharerent.data.model.ChatMessageResponse;
import com.sharerent.data.model.ChatRoomResponse;
import com.sharerent.data.model.ChatSendRequest;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NotificationReplyReceiver extends BroadcastReceiver {

    private static final String TAG = "NotificationReply";

    @Override
    public void onReceive(Context context, Intent intent) {
        android.os.Bundle remoteInput = RemoteInput.getResultsFromIntent(intent);
        if (remoteInput == null) {
            return;
        }

        CharSequence reply = remoteInput.getCharSequence(NotificationIntents.KEY_TEXT_REPLY);
        if (reply == null || reply.toString().trim().isEmpty()) {
            return;
        }

        String message = reply.toString().trim();
        String chatId = intent.getStringExtra(NotificationIntents.EXTRA_CHAT_ID);
        String bookingId = intent.getStringExtra(NotificationIntents.EXTRA_BOOKING_ID);
        int notificationId = intent.getIntExtra(NotificationIntents.EXTRA_NOTIFICATION_ID, -1);

        PendingResult pendingResult = goAsync();
        ShareRentApi api = ApiClient.createService(ShareRentApi.class);

        if (chatId != null && !chatId.trim().isEmpty()) {
            sendMessage(context.getApplicationContext(), api, chatId, message, notificationId, pendingResult);
            return;
        }

        if (bookingId == null || bookingId.trim().isEmpty()) {
            Log.w(TAG, "Inline reply skipped because both chatId and bookingId were missing.");
            pendingResult.finish();
            return;
        }

        resolveChatAndSend(context.getApplicationContext(), api, bookingId, "RENTAL", message, notificationId, pendingResult);
    }

    private void resolveChatAndSend(
            Context context,
            ShareRentApi api,
            String bookingId,
            String bookingType,
            String message,
            int notificationId,
            PendingResult pendingResult) {
        api.getChatByBooking(bookingId, bookingType).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ChatRoomResponse> call, Response<ChatRoomResponse> response) {
                if (!response.isSuccessful() || response.body() == null || response.body().id == null) {
                    if ("RENTAL".equals(bookingType) && shouldRetryAsRide(response)) {
                        resolveChatAndSend(context, api, bookingId, "RIDE", message, notificationId, pendingResult);
                        return;
                    }
                    Log.w(TAG, "Inline reply skipped because the chat could not be resolved.");
                    pendingResult.finish();
                    return;
                }
                sendMessage(context, api, response.body().id, message, notificationId, pendingResult);
            }

            @Override
            public void onFailure(Call<ChatRoomResponse> call, Throwable t) {
                Log.w(TAG, "Inline reply failed while resolving the chat.", t);
                pendingResult.finish();
            }
        });
    }

    private void sendMessage(
            Context context,
            ShareRentApi api,
            String chatId,
            String message,
            int notificationId,
            PendingResult pendingResult) {
        api.sendChatMessage(chatId, new ChatSendRequest(message)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ChatMessageResponse> call, Response<ChatMessageResponse> response) {
                if (response.isSuccessful() && notificationId >= 0) {
                    NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (manager != null) {
                        manager.cancel(notificationId);
                    }
                }
                pendingResult.finish();
            }

            @Override
            public void onFailure(Call<ChatMessageResponse> call, Throwable t) {
                Log.w(TAG, "Inline reply failed while sending the message.", t);
                pendingResult.finish();
            }
        });
    }

    private boolean shouldRetryAsRide(Response<?> response) {
        if (response == null || (response.code() != 400 && response.code() != 404)) {
            return false;
        }
        String backendMessage = ApiClient.getErrorMessage(response);
        return backendMessage != null && backendMessage.toLowerCase().contains("booking not found");
    }
}
