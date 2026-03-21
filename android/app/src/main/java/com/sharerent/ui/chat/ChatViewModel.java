package com.sharerent.ui.chat;

import androidx.lifecycle.ViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.sharerent.data.model.ChatMessage;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatViewModel extends ViewModel {
    private final MutableLiveData<List<ChatMessage>> messages = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    public void loadMessages(String otherUserId, String bookingId) {
        api.getChatConversation(otherUserId, bookingId).enqueue(new Callback<List<ChatMessage>>() {
            @Override
            public void onResponse(Call<List<ChatMessage>> call, Response<List<ChatMessage>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    messages.setValue(response.body());
                } else {
                    error.setValue("Failed to load messages");
                }
            }

            @Override
            public void onFailure(Call<List<ChatMessage>> call, Throwable t) {
                error.setValue("Network error: " + t.getMessage());
            }
        });
    }

    public LiveData<List<ChatMessage>> getMessages() {
        return messages;
    }

    public LiveData<String> getError() {
        return error;
    }

    public void sendMessage(String receiverId, String bookingId, String text) {
        Map<String, Object> request = new HashMap<>();
        request.put("receiverId", receiverId);
        request.put("bookingId", bookingId);
        request.put("content", text);

        api.sendChatMessage(request).enqueue(new Callback<ChatMessage>() {
            @Override
            public void onResponse(Call<ChatMessage> call, Response<ChatMessage> response) {
                if (response.isSuccessful() && response.body() != null) {
                    // Append to current list
                    List<ChatMessage> current = messages.getValue();
                    if (current != null) {
                        current.add(response.body());
                        messages.setValue(current);
                    } else {
                        loadMessages(receiverId, bookingId);
                    }
                } else {
                    error.setValue("Failed to send message");
                }
            }

            @Override
            public void onFailure(Call<ChatMessage> call, Throwable t) {
                error.setValue("Failed to send message: " + t.getMessage());
            }
        });
    }
}
