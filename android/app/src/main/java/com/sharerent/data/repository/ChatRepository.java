package com.sharerent.data.repository;

import com.sharerent.data.model.ChatMessageResponse;
import com.sharerent.data.model.ChatReceiptResponse;
import com.sharerent.data.model.ChatRoomResponse;
import com.sharerent.data.model.ChatSendRequest;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.NetworkErrorUtil;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatRepository {

    public interface ResultCallback<T> {
        void onSuccess(T data);

        void onError(String message);
    }

    private final ShareRentApi api;

    public ChatRepository() {
        this(ApiClient.createService(ShareRentApi.class));
    }

    ChatRepository(ShareRentApi api) {
        this.api = api;
    }

    public void getChatByBooking(String bookingId, String bookingType, ResultCallback<ChatRoomResponse> callback) {
        String normalizedType = normalizeBookingType(bookingType);
        if (normalizedType == null) {
            getChatByBookingWithFallback(bookingId, "RENTAL", callback);
            return;
        }
        enqueue(api.getChatByBooking(bookingId, normalizedType), "Failed to load chat", callback);
    }

    public void getChat(String chatId, ResultCallback<ChatRoomResponse> callback) {
        enqueue(api.getChat(chatId), "Failed to refresh chat", callback);
    }

    public void getMessages(
            String chatId,
            String before,
            int size,
            ResultCallback<List<ChatMessageResponse>> callback) {
        enqueue(api.getChatMessages(chatId, before, size), "Failed to load older messages", callback);
    }

    public void sendMessage(String chatId, String text, ResultCallback<ChatMessageResponse> callback) {
        enqueue(api.sendChatMessage(chatId, new ChatSendRequest(text)), "Failed to send message", callback);
    }

    public void markChatRead(String chatId, ResultCallback<ChatReceiptResponse> callback) {
        enqueue(api.markChatRead(chatId), "Failed to mark chat as read", callback);
    }

    private <T> void enqueue(Call<T> call, String fallback, ResultCallback<T> callback) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                    return;
                }
                callback.onError(buildApiError(fallback, response));
            }

            @Override
            public void onFailure(Call<T> call, Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(NetworkErrorUtil.toUserMessage(t));
            }
        });
    }

    private void getChatByBookingWithFallback(
            String bookingId,
            String initialBookingType,
            ResultCallback<ChatRoomResponse> callback) {
        api.getChatByBooking(bookingId, initialBookingType).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ChatRoomResponse> call, Response<ChatRoomResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                    return;
                }

                if ("RENTAL".equals(initialBookingType) && shouldRetryAsRide(response)) {
                    enqueue(api.getChatByBooking(bookingId, "RIDE"), "Failed to load chat", callback);
                    return;
                }

                callback.onError(buildApiError("Failed to load chat", response));
            }

            @Override
            public void onFailure(Call<ChatRoomResponse> call, Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(NetworkErrorUtil.toUserMessage(t));
            }
        });
    }

    private String buildApiError(String fallback, Response<?> response) {
        String backendMessage = ApiClient.getErrorMessage(response);
        if (!"Unknown error occurred".equals(backendMessage)) {
            Integer retryAfterSeconds = ApiClient.getRetryAfterSeconds(response);
            if (response != null && response.code() == 429 && retryAfterSeconds != null) {
                return backendMessage + " Try again in " + retryAfterSeconds + " seconds.";
            }
            return backendMessage;
        }
        return fallback;
    }

    private boolean shouldRetryAsRide(Response<?> response) {
        if (response == null || (response.code() != 400 && response.code() != 404)) {
            return false;
        }
        String backendMessage = ApiClient.getErrorMessage(response);
        return backendMessage != null && backendMessage.toLowerCase().contains("booking not found");
    }

    private String normalizeBookingType(String bookingType) {
        if (bookingType == null || bookingType.trim().isEmpty()) {
            return null;
        }
        return "RIDE".equalsIgnoreCase(bookingType.trim()) ? "RIDE" : "RENTAL";
    }
}
