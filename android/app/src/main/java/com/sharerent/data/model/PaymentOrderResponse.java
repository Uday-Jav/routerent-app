package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class PaymentOrderResponse {
    @SerializedName("orderId")
    public String orderId;

    @SerializedName("amount")
    public double amount;

    @SerializedName("amountPaise")
    public long amountPaise;

    @SerializedName("currency")
    public String currency;

    @SerializedName("status")
    public String status;
}
