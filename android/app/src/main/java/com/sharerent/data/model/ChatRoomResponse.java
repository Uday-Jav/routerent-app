package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class ChatRoomResponse {
    @SerializedName("id")
    public String id;

    @SerializedName("bookingId")
    public String bookingId;

    @SerializedName("listingId")
    public String listingId;

    @SerializedName("bookingType")
    public String bookingType;

    @SerializedName("bookingStatus")
    public String bookingStatus;

    @SerializedName("readOnly")
    public boolean readOnly;

    @SerializedName("flagged")
    public boolean flagged;

    @SerializedName("paymentEnabled")
    public boolean paymentEnabled;

    @SerializedName("unreadCount")
    public long unreadCount;

    @SerializedName("requester")
    public ChatParticipantResponse requester;

    @SerializedName("provider")
    public ChatParticipantResponse provider;

    @SerializedName("messages")
    public List<ChatMessageResponse> messages;
}
