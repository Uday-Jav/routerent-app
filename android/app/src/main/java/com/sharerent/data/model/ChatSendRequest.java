package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class ChatSendRequest {
    @SerializedName("message")
    public String message;

    @SerializedName("type")
    public String type = "TEXT";

    @SerializedName("imageUrl")
    public String imageUrl;

    public ChatSendRequest(String message) {
        this.message = message;
    }
}
