package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class CreateBookingModelRequest {
    @SerializedName("itemId")
    public final String itemId;

    @SerializedName("startDate")
    public final String startDate;

    @SerializedName("endDate")
    public final String endDate;

    public CreateBookingModelRequest(String itemId, String startDate, String endDate) {
        this.itemId = itemId;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
