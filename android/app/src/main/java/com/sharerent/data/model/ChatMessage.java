package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class ChatMessage {
    @SerializedName("id")
    public String id;
    @SerializedName("sender")
    public User sender;
    @SerializedName("receiver")
    public User receiver;
    @SerializedName("bookingId")
    public String bookingId;
    @SerializedName("encryptedContent")
    public String content; // Decrypted content from backend
    @SerializedName("messageType")
    public String messageType;
    @SerializedName("mediaUrl")
    public String mediaUrl;
    @SerializedName("isRead")
    public boolean isRead;
    @SerializedName("createdAt")
    public String createdAt;

    public enum MessageType {
        TEXT, IMAGE, LOCATION
    }
}
