package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;
import java.time.LocalDateTime;

public class Notification {
    @SerializedName("id")
    public String id;

    @SerializedName("title")
    public String title;

    @SerializedName("message")
    public String message;

    @SerializedName("type")
    public String type;

    @SerializedName("referenceId")
    public String referenceId;

    @SerializedName("chatId")
    public String chatId;

    @SerializedName("actorUserId")
    public String actorUserId;

    @SerializedName("read")
    public boolean isRead;

    @SerializedName("createdAt")
    public String createdAt;

    @SerializedName("imageUrl")
    public String imageUrl;

    @SerializedName("price")
    public String price;

    @SerializedName("offererName")
    public String offererName;
}
