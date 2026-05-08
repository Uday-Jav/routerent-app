package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class OrgRequest {

    @SerializedName("id")
    public String id;

    @SerializedName("title")
    public String title;

    @SerializedName("description")
    public String description;

    @SerializedName("neededQuantity")
    public Integer neededQuantity;

    @SerializedName("duration")
    public String duration;

    @SerializedName("status")
    public String status;

    @SerializedName("createdAt")
    public String createdAt;

    @SerializedName("updatedAt")
    public String updatedAt;
}
