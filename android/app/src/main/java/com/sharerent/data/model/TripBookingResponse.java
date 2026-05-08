package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class TripBookingResponse {
    @SerializedName("id")
    public String id;

    @SerializedName("trip")
    public Trip trip;

    @SerializedName("passenger")
    public User passenger;

    @SerializedName("seatsRequested")
    public Integer seatsRequested;

    @SerializedName("amount")
    public Double amount;

    @SerializedName("status")
    public String status;

    @SerializedName("notes")
    public String notes;

    @SerializedName("createdAt")
    public String createdAt;

    @SerializedName("updatedAt")
    public String updatedAt;
}
