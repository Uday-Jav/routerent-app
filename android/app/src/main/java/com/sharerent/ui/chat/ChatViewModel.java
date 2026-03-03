package com.sharerent.ui.chat;

import androidx.lifecycle.ViewModel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

public class ChatViewModel extends ViewModel {
    public void loadMessages(String uId, String bId) {
    }

    public LiveData<java.util.List<Object>> getMessages() {
        return new MutableLiveData<>();
    }

    public LiveData<String> getError() {
        return new MutableLiveData<>();
    }

    public void sendMessage(String uId, String bId, String text) {
    }
}
