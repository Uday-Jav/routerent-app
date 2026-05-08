package com.sharerent.ui.chat;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sharerent.data.model.ChatMessageResponse;
import com.sharerent.data.model.ChatRoomResponse;
import com.sharerent.data.repository.ChatRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChatViewModel extends ViewModel {
    private static final String DEFAULT_BOOKING_TYPE = "RENTAL";
    private static final int PAGE_SIZE = 40;
    private static final String STATUS_SENDING = "SENDING";
    private static final String STATUS_FAILED = "FAILED";

    private final MutableLiveData<List<ChatMessageResponse>> messages =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<ChatRoomResponse> chatRoom = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> connectionStatus = new MutableLiveData<>("");
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> loadingOlder = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> canLoadOlder = new MutableLiveData<>(false);
    private final ChatRepository repository = new ChatRepository();

    private String activeBookingId;
    private String activeChatId;
    private String activeBookingType = DEFAULT_BOOKING_TYPE;
    private String currentUserId;
    private boolean opening;
    private boolean refreshing;

    public void openChat(String bookingId, String chatId) {
        openChat(bookingId, chatId, DEFAULT_BOOKING_TYPE);
    }

    public void openChat(String bookingId, String chatId, String bookingType) {
        activeBookingId = normalize(bookingId);
        activeChatId = normalize(chatId);
        activeBookingType = normalizeBookingType(bookingType);
        loadChat(false, true);
    }

    public void setCurrentUserId(String currentUserId) {
        this.currentUserId = normalize(currentUserId);
    }

    public void refreshChat() {
        loadChat(false, false);
    }

    public void pollForUpdates() {
        loadChat(true, false);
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

    public LiveData<String> getConnectionStatus() {
        return connectionStatus;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<Boolean> isLoadingOlder() {
        return loadingOlder;
    }

    public LiveData<Boolean> canLoadOlder() {
        return canLoadOlder;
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

        ChatMessageResponse pendingMessage = buildPendingMessage(messageText);
        appendMessage(pendingMessage);

        repository.sendMessage(activeChatId, messageText, new ChatRepository.ResultCallback<>() {
            @Override
            public void onSuccess(ChatMessageResponse data) {
                replaceMessage(pendingMessage.id, data);
                connectionStatus.setValue("");
            }

            @Override
            public void onError(String message) {
                markMessageFailed(pendingMessage.id);
                error.setValue(message);
            }
        });
    }

    public void loadOlderMessages() {
        if (activeChatId == null || Boolean.TRUE.equals(loadingOlder.getValue())
                || !Boolean.TRUE.equals(canLoadOlder.getValue())) {
            return;
        }

        String before = oldestServerMessageTimestamp();
        if (before == null) {
            canLoadOlder.setValue(false);
            return;
        }

        loadingOlder.setValue(true);
        repository.getMessages(activeChatId, before, PAGE_SIZE, new ChatRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<ChatMessageResponse> data) {
                loadingOlder.setValue(false);
                canLoadOlder.setValue(data != null && data.size() >= PAGE_SIZE);
                mergeOlderMessages(data);
            }

            @Override
            public void onError(String message) {
                loadingOlder.setValue(false);
                error.setValue(message);
            }
        });
    }

    private void loadChat(boolean silent, boolean forceInitialLoading) {
        if (refreshing || opening) {
            return;
        }
        if (activeChatId == null && activeBookingId == null) {
            if (!silent) {
                error.setValue("A booking is required to open chat");
            }
            return;
        }

        refreshing = true;
        boolean initialLoad = forceInitialLoading || chatRoom.getValue() == null;
        if (initialLoad) {
            opening = true;
            loading.setValue(true);
        }

        ChatRepository.ResultCallback<ChatRoomResponse> callback = new ChatRepository.ResultCallback<>() {
            @Override
            public void onSuccess(ChatRoomResponse data) {
                refreshing = false;
                opening = false;
                loading.setValue(false);
                connectionStatus.setValue("");
                updateRoom(data, true);
            }

            @Override
            public void onError(String message) {
                refreshing = false;
                opening = false;
                loading.setValue(false);
                connectionStatus.setValue("Reconnecting...");
                if (!silent) {
                    error.setValue(message);
                }
            }
        };

        if (activeChatId != null) {
            repository.getChat(activeChatId, callback);
        } else {
            repository.getChatByBooking(activeBookingId, activeBookingType, callback);
        }
    }

    private void updateRoom(ChatRoomResponse room, boolean markRead) {
        activeChatId = normalize(room.id);
        activeBookingId = normalize(room.bookingId);
        activeBookingType = normalizeBookingType(room.bookingType);
        chatRoom.setValue(room);
        List<ChatMessageResponse> mergedMessages = mergeServerMessages(room.messages);
        messages.setValue(mergedMessages);
        canLoadOlder.setValue(room.messages != null && room.messages.size() >= PAGE_SIZE);

        if (markRead && room.unreadCount > 0 && activeChatId != null) {
            repository.markChatRead(activeChatId, new ChatRepository.ResultCallback<com.sharerent.data.model.ChatReceiptResponse>() {
                @Override
                public void onSuccess(com.sharerent.data.model.ChatReceiptResponse data) {
                    // Read receipts are not rendered in the current UI.
                }

                @Override
                public void onError(String message) {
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

    private void replaceMessage(String localId, ChatMessageResponse sentMessage) {
        if (sentMessage == null) {
            markMessageFailed(localId);
            return;
        }
        List<ChatMessageResponse> currentMessages = messages.getValue();
        List<ChatMessageResponse> updatedMessages = currentMessages == null
                ? new ArrayList<>()
                : new ArrayList<>(currentMessages);
        boolean replaced = false;
        for (int i = 0; i < updatedMessages.size(); i++) {
            ChatMessageResponse message = updatedMessages.get(i);
            if (message != null && localId.equals(message.id)) {
                updatedMessages.set(i, sentMessage);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            updatedMessages.add(sentMessage);
        }
        messages.setValue(sortAndDedupe(updatedMessages));
        syncRoomMessages();
    }

    private void markMessageFailed(String localId) {
        List<ChatMessageResponse> currentMessages = messages.getValue();
        if (currentMessages == null || currentMessages.isEmpty()) {
            return;
        }
        List<ChatMessageResponse> updatedMessages = new ArrayList<>(currentMessages);
        for (ChatMessageResponse message : updatedMessages) {
            if (message != null && localId.equals(message.id)) {
                message.status = STATUS_FAILED;
                break;
            }
        }
        messages.setValue(updatedMessages);
        syncRoomMessages();
    }

    private void mergeOlderMessages(List<ChatMessageResponse> olderMessages) {
        if (olderMessages == null || olderMessages.isEmpty()) {
            return;
        }
        List<ChatMessageResponse> currentMessages = messages.getValue();
        List<ChatMessageResponse> merged = new ArrayList<>();
        merged.addAll(olderMessages);
        if (currentMessages != null) {
            merged.addAll(currentMessages);
        }
        messages.setValue(sortAndDedupe(merged));
        syncRoomMessages();
    }

    private List<ChatMessageResponse> mergeServerMessages(List<ChatMessageResponse> serverMessages) {
        List<ChatMessageResponse> merged = serverMessages == null
                ? new ArrayList<>()
                : new ArrayList<>(serverMessages);

        List<ChatMessageResponse> currentMessages = messages.getValue();
        if (currentMessages != null) {
            for (ChatMessageResponse message : currentMessages) {
                if (isLocalPendingMessage(message)) {
                    merged.add(message);
                }
            }
        }
        return sortAndDedupe(merged);
    }

    private List<ChatMessageResponse> sortAndDedupe(List<ChatMessageResponse> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        List<ChatMessageResponse> sorted = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (ChatMessageResponse message : source) {
            if (message == null) {
                continue;
            }
            if (message.id != null && !message.id.startsWith("local-") && seenIds.contains(message.id)) {
                continue;
            }
            if (message.id != null && !message.id.startsWith("local-")) {
                seenIds.add(message.id);
            }
            sorted.add(message);
        }
        sorted.sort(Comparator.comparing(message -> message.createdAt != null ? message.createdAt : ""));
        return sorted;
    }

    private boolean isLocalPendingMessage(ChatMessageResponse message) {
        return message != null
                && message.id != null
                && message.id.startsWith("local-")
                && (STATUS_SENDING.equals(message.status) || STATUS_FAILED.equals(message.status));
    }

    private String oldestServerMessageTimestamp() {
        List<ChatMessageResponse> currentMessages = messages.getValue();
        if (currentMessages == null || currentMessages.isEmpty()) {
            return null;
        }
        for (ChatMessageResponse message : currentMessages) {
            if (message != null
                    && message.createdAt != null
                    && (message.id == null || !message.id.startsWith("local-"))) {
                return message.createdAt;
            }
        }
        return null;
    }

    private ChatMessageResponse buildPendingMessage(String text) {
        ChatMessageResponse message = new ChatMessageResponse();
        message.id = "local-" + System.currentTimeMillis();
        message.chatId = activeChatId;
        message.bookingId = activeBookingId;
        message.senderId = currentUserId;
        message.senderName = "You";
        message.message = text;
        message.type = "TEXT";
        message.status = STATUS_SENDING;
        message.systemMessage = false;
        message.createdAt = java.time.Instant.now().toString();
        return message;
    }

    private void syncRoomMessages() {
        ChatRoomResponse currentRoom = chatRoom.getValue();
        if (currentRoom != null) {
            currentRoom.messages = messages.getValue();
            currentRoom.unreadCount = 0;
            chatRoom.setValue(currentRoom);
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeBookingType(String value) {
        String normalized = normalize(value);
        if (normalized == null) {
            return null;
        }
        return "RIDE".equalsIgnoreCase(normalized) ? "RIDE" : DEFAULT_BOOKING_TYPE;
    }
}
