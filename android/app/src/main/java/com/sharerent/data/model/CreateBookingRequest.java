package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class CreateBookingRequest {
    @SerializedName("itemId")
    public final String itemId;

    @SerializedName("startDate")
    public final String startDate;

    @SerializedName("endDate")
    public final String endDate;

    public CreateBookingRequest(String itemId, String startDate, String endDate) {
        this.itemId = itemId;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
