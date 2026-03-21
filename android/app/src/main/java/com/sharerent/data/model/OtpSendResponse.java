package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class OtpSendResponse {

    @SerializedName("message")
    public String message;

    @SerializedName("destination")
    public String destination;

    @SerializedName("deliveryMode")
    public String deliveryMode;

    @SerializedName("channel")
    public String channel;

    @SerializedName("resendAfterSeconds")
    public long resendAfterSeconds;

    @SerializedName("expiresInSeconds")
    public long expiresInSeconds;

    @SerializedName("verificationAttemptsRemaining")
    public int verificationAttemptsRemaining;

    @SerializedName("debugOtp")
    public String debugOtp;
}
