package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class User {
    @SerializedName("id")
    public String id;
    @SerializedName("fullName")
    public String fullName;
    @SerializedName("profilePhotoUrl")
    public String profilePhotoUrl;
    @SerializedName("phone")
    public String phone;
    @SerializedName("rating")
    public double rating;
}
