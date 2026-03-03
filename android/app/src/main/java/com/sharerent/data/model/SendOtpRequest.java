package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class SendOtpRequest {
    @SerializedName("phone")
    public final String phone;
    @SerializedName("email")
    public final String email;

    public SendOtpRequest(String phone, String email) {
        this.phone = phone;
        this.email = email;
    }
}
