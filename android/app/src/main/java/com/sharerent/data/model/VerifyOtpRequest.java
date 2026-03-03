package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class VerifyOtpRequest {
    @SerializedName("phone")
    public final String phone;
    @SerializedName("email")
    public final String email;
    @SerializedName("otp")
    public final String otp;
    @SerializedName("fullName")
    public final String fullName;

    public VerifyOtpRequest(String phone, String email, String otp, String fullName) {
        this.phone = phone;
        this.email = email;
        this.otp = otp;
        this.fullName = fullName;
    }
}
