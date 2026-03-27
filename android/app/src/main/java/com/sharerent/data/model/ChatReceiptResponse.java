package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class ChatReceiptResponse {
    @SerializedName("chatId")
    public String chatId;

    @SerializedName("messageIds")
    public List<String> messageIds;

    @SerializedName("status")
    public String status;

    @SerializedName("updatedAt")
    public String updatedAt;
}
