package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class AdTemplate {

    @SerializedName("id")
    public String id;

    @SerializedName("title")
    public String title;

    @SerializedName("subtitle")
    public String subtitle;

    @SerializedName("ctaText")
    public String ctaText;

    @SerializedName("targetUrl")
    public String targetUrl;

    @SerializedName("imageUrl")
    public String imageUrl;

    @SerializedName("backgroundColor")
    public String backgroundColor;

    @SerializedName("textColor")
    public String textColor;

    @SerializedName(value = "isActive", alternate = { "active" })
    public boolean active;

    @SerializedName("priority")
    public int priority;

    @SerializedName("startAt")
    public String startAt;

    @SerializedName("endAt")
    public String endAt;
}
