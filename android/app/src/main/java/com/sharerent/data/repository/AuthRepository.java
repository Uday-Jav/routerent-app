package com.sharerent.data.repository;

import android.app.Activity;
import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.PhoneAuthCredential;
import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.model.SendOtpRequest;
import com.sharerent.data.model.VerifyOtpRequest;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.SessionManager;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Auth repository — uses the Spring Boot backend for OTP-based authentication.
 * Sends OTP via backend (no Firebase billing needed).
 * Exposes LiveData so ViewModels stay decoupled from network details.
 */
public class AuthRepository {

    private final ShareRentApi api;
    private final SessionManager sessionManager;

    private String pendingPhone;
    private String pendingEmail;

    public AuthRepository(Context context) {
        this.api = ApiClient.createService(ShareRentApi.class);
        this.sessionManager = new SessionManager(context);
    }

    // ── OTP Send ───────────────────────────────────────────────────────────────

    public LiveData<Result<String>> sendOtp(String phone, String email, Activity activity) {
        MutableLiveData<Result<String>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        this.pendingPhone = phone;
        this.pendingEmail = email;

        api.sendOtp(new SendOtpRequest(phone, email)).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (response.isSuccessful()) {
                    result.postValue(Result.success("CODE_SENT"));
                } else {
                    String msg = "Failed to send OTP";
                    try {
                        if (response.errorBody() != null) {
                            msg = response.errorBody().string();
                        }
                    } catch (Exception ignored) {
                    }
                    result.postValue(Result.error(msg));
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                result.postValue(Result.error(
                        t.getMessage() != null ? t.getMessage() : "Network error"));
            }
        });

        return result;
    }

    // ── OTP Verify ─────────────────────────────────────────────────────────────

    public LiveData<Result<String>> verifyOtp(String code) {
        MutableLiveData<Result<String>> result = new MutableLiveData<>();

        if (pendingPhone == null && pendingEmail == null) {
            result.setValue(Result.error("Contact info missing. Please resend OTP."));
            return result;
        }

        result.setValue(Result.loading());

        VerifyOtpRequest request = new VerifyOtpRequest(pendingPhone, pendingEmail, code, null);
        api.verifyOtp(request).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse auth = response.body();

                    // Save JWT tokens
                    sessionManager.saveTokens(auth.accessToken, auth.refreshToken);

                    // Save user info
                    if (auth.user != null) {
                        sessionManager.saveUser(
                                auth.user.id,
                                auth.user.phone,
                                auth.user.fullName,
                                auth.user.profilePhotoUrl,
                                auth.user.kycStatus,
                                auth.user.role);
                    } else {
                        sessionManager.saveSession(null, pendingPhone != null ? pendingPhone : pendingEmail);
                    }

                    result.postValue(Result.success("SUCCESS"));
                } else {
                    String msg = "Invalid OTP";
                    try {
                        if (response.errorBody() != null) {
                            msg = response.errorBody().string();
                        }
                    } catch (Exception ignored) {
                    }
                    result.postValue(Result.error(msg));
                }
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                result.postValue(Result.error(
                        t.getMessage() != null ? t.getMessage() : "Network error"));
            }
        });

        return result;
    }

    /**
     * Kept for interface compatibility with AuthViewModel.
     * Not used in backend-OTP flow.
     */
    public LiveData<Result<String>> signInWithCredential(PhoneAuthCredential credential) {
        MutableLiveData<Result<String>> result = new MutableLiveData<>();
        result.setValue(Result.error("Firebase sign-in not used. Use backend OTP."));
        return result;
    }

    // ── Logout ─────────────────────────────────────────────────────────────────

    public void logout() {
        sessionManager.clearSession();
    }

    // ── Result wrapper ─────────────────────────────────────────────────────────

    public static class Result<T> {
        public enum Status {
            LOADING, SUCCESS, ERROR
        }

        public final Status status;
        public final T data;
        public final String error;

        private Result(Status status, T data, String error) {
            this.status = status;
            this.data = data;
            this.error = error;
        }

        public static <T> Result<T> loading() {
            return new Result<>(Status.LOADING, null, null);
        }

        public static <T> Result<T> success(T data) {
            return new Result<>(Status.SUCCESS, data, null);
        }

        public static <T> Result<T> error(String message) {
            return new Result<>(Status.ERROR, null, message);
        }
    }
}
