package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class ChatParticipantResponse {
    @SerializedName("id")
    public String id;

    @SerializedName("fullName")
    public String fullName;

    @SerializedName("profilePhotoUrl")
    public String profilePhotoUrl;

    @SerializedName("role")
    public String role;
}
