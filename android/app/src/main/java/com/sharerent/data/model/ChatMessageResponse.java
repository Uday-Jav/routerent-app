package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class ChatMessageResponse {
    @SerializedName("id")
    public String id;

    @SerializedName("chatId")
    public String chatId;

    @SerializedName("bookingId")
    public String bookingId;

    @SerializedName("listingId")
    public String listingId;

    @SerializedName("senderId")
    public String senderId;

    @SerializedName("senderName")
    public String senderName;

    @SerializedName("senderProfilePhotoUrl")
    public String senderProfilePhotoUrl;

    @SerializedName("message")
    public String message;

    @SerializedName("type")
    public String type;

    @SerializedName("status")
    public String status;

    @SerializedName("imageUrl")
    public String imageUrl;

    @SerializedName("systemMessage")
    public boolean systemMessage;

    @SerializedName("createdAt")
    public String createdAt;
}
