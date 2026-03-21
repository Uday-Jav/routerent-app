package com.sharerent.analytics;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.sharerent.util.AnalyticsHelper;

import java.util.Locale;

public class AuthAnalyticsTracker {

    private static final String EVENT_OTP_REQUESTED = "auth_otp_requested";
    private static final String EVENT_OTP_SUCCESS = "auth_otp_success";
    private static final String EVENT_OTP_FAILURE = "auth_otp_failure";
    private static final String EVENT_LOGIN_SUCCESS = "auth_login_success";
    private static final String EVENT_LOGIN_FAILURE = "auth_login_failure";

    private static final String PARAM_AUTH_METHOD = "auth_method";
    private static final String PARAM_IS_RESEND = "is_resend";
    private static final String PARAM_OTP_CHANNEL = "otp_channel";
    private static final String PARAM_ERROR_TYPE = "error_type";
    private static final String PARAM_RETRY_AFTER_SECONDS = "retry_after_seconds";
    private static final String PARAM_NEW_USER = "new_user";

    private final AnalyticsHelper analyticsHelper;

    public AuthAnalyticsTracker(Context context) {
        this.analyticsHelper = AnalyticsHelper.getInstance();
    }

    public void trackOtpRequested(String method, boolean isResend, @Nullable String channel) {
        Bundle params = baseParams(method);
        params.putString(PARAM_IS_RESEND, isResend ? "true" : "false");
        if (channel != null && !channel.isBlank()) {
            params.putString(PARAM_OTP_CHANNEL, channel.toLowerCase(Locale.US));
        }
        analyticsHelper.logEvent(EVENT_OTP_REQUESTED, params);
    }

    public void trackOtpSuccess(String method) {
        analyticsHelper.logEvent(EVENT_OTP_SUCCESS, baseParams(method));
    }

    public void trackOtpFailure(String method, @Nullable String errorMessage, @Nullable Integer retryAfterSeconds) {
        Bundle params = baseParams(method);
        params.putString(PARAM_ERROR_TYPE, normalizeErrorType(errorMessage));
        if (retryAfterSeconds != null && retryAfterSeconds > 0) {
            params.putLong(PARAM_RETRY_AFTER_SECONDS, retryAfterSeconds);
        }
        analyticsHelper.logEvent(EVENT_OTP_FAILURE, params);
    }

    public void trackLoginSuccess(String method, boolean newUser) {
        Bundle params = baseParams(method);
        params.putString(PARAM_NEW_USER, newUser ? "true" : "false");
        analyticsHelper.logEvent(EVENT_LOGIN_SUCCESS, params);
    }

    public void trackLoginFailure(String method, @Nullable String errorMessage) {
        Bundle params = baseParams(method);
        params.putString(PARAM_ERROR_TYPE, normalizeErrorType(errorMessage));
        analyticsHelper.logEvent(EVENT_LOGIN_FAILURE, params);
    }

    private Bundle baseParams(String method) {
        Bundle params = new Bundle();
        params.putString(PARAM_AUTH_METHOD, normalizeMethod(method));
        return params;
    }

    private String normalizeMethod(@Nullable String method) {
        if (method == null || method.isBlank()) {
            return "unknown";
        }
        return method.trim().toLowerCase(Locale.US);
    }

    private String normalizeErrorType(@Nullable String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) {
            return "unknown";
        }

        String normalized = errorMessage.toLowerCase(Locale.US);
        if (normalized.contains("network")
                || normalized.contains("internet")
                || normalized.contains("timeout")
                || normalized.contains("connection")) {
            return "network";
        }
        if (normalized.contains("expired")) {
            return "otp_expired";
        }
        if (normalized.contains("invalid otp")
                || normalized.contains("invalid code")
                || normalized.contains("invalid")) {
            return "otp_invalid";
        }
        if (normalized.contains("too many")
                || normalized.contains("retry")
                || normalized.contains("locked")) {
            return "rate_limited";
        }
        return "other";
    }
}
