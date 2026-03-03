package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class Booking {
    @SerializedName("id")
    public String id;
    @SerializedName("item")
    public Item item;
    @SerializedName("startDate")
    public String startDate;
    @SerializedName("endDate")
    public String endDate;
    @SerializedName("status")
    public String status;
    @SerializedName("totalAmount")
    public double totalAmount;
    @SerializedName("depositAmount")
    public double depositAmount;
    @SerializedName("razorpayOrderId")
    public String razorpayOrderId;
    @SerializedName("paymentStatus")
    public String paymentStatus;
    @SerializedName("renterNote")
    public String renterNote;
    @SerializedName("createdAt")
    public String createdAt;
}
