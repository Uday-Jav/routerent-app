package com.sharerent.ui.chat;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sharerent.data.model.ChatMessageResponse;
import com.sharerent.data.model.ChatReceiptResponse;
import com.sharerent.data.model.ChatRoomResponse;
import com.sharerent.data.model.ChatSendRequest;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatViewModel extends ViewModel {
    private static final String DEFAULT_BOOKING_TYPE = "RENTAL";

    private final MutableLiveData<List<ChatMessageResponse>> messages =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<ChatRoomResponse> chatRoom = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    private String activeBookingId;
    private String activeChatId;
    private String activeBookingType = DEFAULT_BOOKING_TYPE;

    public void openChat(String bookingId, String chatId) {
        activeBookingId = normalize(bookingId);
        activeChatId = normalize(chatId);
        activeBookingType = DEFAULT_BOOKING_TYPE;
        refreshChat();
    }

    public void refreshChat() {
        if (activeChatId != null) {
            loadChatById(activeChatId);
            return;
        }
        if (activeBookingId != null) {
            loadChatByBooking(activeBookingId, activeBookingType);
            return;
        }
        error.setValue("A booking is required to open chat");
    }

    public LiveData<List<ChatMessageResponse>> getMessages() {
        return messages;
    }

    public LiveData<ChatRoomResponse> getChatRoom() {
        return chatRoom;
    }

    public LiveData<String> getError() {
        return error;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public void sendMessage(String text) {
        String messageText = normalize(text);
        if (messageText == null) {
            return;
        }

        ChatRoomResponse currentRoom = chatRoom.getValue();
        if (currentRoom != null && currentRoom.readOnly) {
            error.setValue("Chat is read-only until the booking is accepted");
            return;
        }
        if (activeChatId == null) {
            error.setValue("Chat is not ready yet");
            return;
        }

        api.sendChatMessage(activeChatId, new ChatSendRequest(messageText))
                .enqueue(new Callback<ChatMessageResponse>() {
                    @Override
                    public void onResponse(Call<ChatMessageResponse> call, Response<ChatMessageResponse> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            appendMessage(response.body());
                        } else {
                            error.setValue(buildApiError("Failed to send message", response));
                        }
                    }

                    @Override
                    public void onFailure(Call<ChatMessageResponse> call, Throwable t) {
                        error.setValue(buildNetworkError("Failed to send message", t));
                    }
                });
    }

    private void loadChatByBooking(String bookingId, String bookingType) {
        loading.setValue(true);
        api.getChatByBooking(bookingId, bookingType).enqueue(new Callback<ChatRoomResponse>() {
            @Override
            public void onResponse(Call<ChatRoomResponse> call, Response<ChatRoomResponse> response) {
                loading.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    updateRoom(response.body(), true);
                } else {
                    error.setValue(buildApiError("Failed to load chat", response));
                }
            }

            @Override
            public void onFailure(Call<ChatRoomResponse> call, Throwable t) {
                loading.setValue(false);
                error.setValue(buildNetworkError("Failed to load chat", t));
            }
        });
    }

    private void loadChatById(String chatId) {
        loading.setValue(true);
        api.getChat(chatId).enqueue(new Callback<ChatRoomResponse>() {
            @Override
            public void onResponse(Call<ChatRoomResponse> call, Response<ChatRoomResponse> response) {
                loading.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    updateRoom(response.body(), true);
                } else {
                    error.setValue(buildApiError("Failed to refresh chat", response));
                }
            }

            @Override
            public void onFailure(Call<ChatRoomResponse> call, Throwable t) {
                loading.setValue(false);
                error.setValue(buildNetworkError("Failed to refresh chat", t));
            }
        });
    }

    private void updateRoom(ChatRoomResponse room, boolean markRead) {
        activeChatId = normalize(room.id);
        activeBookingId = normalize(room.bookingId);
        chatRoom.setValue(room);
        messages.setValue(copyMessages(room.messages));

        if (markRead && room.unreadCount > 0 && activeChatId != null) {
            api.markChatRead(activeChatId).enqueue(new Callback<ChatReceiptResponse>() {
                @Override
                public void onResponse(Call<ChatReceiptResponse> call, Response<ChatReceiptResponse> response) {
                    // Read receipts are not rendered in the current UI.
                }

                @Override
                public void onFailure(Call<ChatReceiptResponse> call, Throwable t) {
                    // Ignore read receipt failures to keep chat usable.
                }
            });
        }
    }

    private void appendMessage(ChatMessageResponse message) {
        List<ChatMessageResponse> currentMessages = messages.getValue();
        List<ChatMessageResponse> updatedMessages = currentMessages == null
                ? new ArrayList<>()
                : new ArrayList<>(currentMessages);
        updatedMessages.add(message);
        messages.setValue(updatedMessages);

        ChatRoomResponse currentRoom = chatRoom.getValue();
        if (currentRoom != null) {
            currentRoom.messages = updatedMessages;
            currentRoom.unreadCount = 0;
            chatRoom.setValue(currentRoom);
        }
    }

    private List<ChatMessageResponse> copyMessages(List<ChatMessageResponse> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        return new ArrayList<>(source);
    }

    private String buildApiError(String fallback, Response<?> response) {
        String backendMessage = ApiClient.getErrorMessage(response);
        if (!"Unknown error occurred".equals(backendMessage)) {
            Integer retryAfterSeconds = ApiClient.getRetryAfterSeconds(response);
            if (response.code() == 429 && retryAfterSeconds != null) {
                return backendMessage + " Try again in " + retryAfterSeconds + " seconds.";
            }
            return backendMessage;
        }
        return fallback;
    }

    private String buildNetworkError(String fallback, Throwable throwable) {
        if (throwable == null || throwable.getMessage() == null || throwable.getMessage().trim().isEmpty()) {
            return fallback;
        }
        return throwable.getMessage().trim();
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
