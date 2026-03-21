package com.sharerent.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.PhoneAuthCredential;
import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.model.OtpSendResponse;
import com.sharerent.data.model.SendOtpRequest;
import com.sharerent.data.model.VerifyOtpRequest;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for OTP-based backend authentication.
 */
public class AuthRepository {

    private final ShareRentApi api;
    private final SessionManager sessionManager;

    public AuthRepository(Context context) {
        this.api = ApiClient.createService(ShareRentApi.class);
        this.sessionManager = new SessionManager(context);
    }

    public LiveData<Result<OtpSendResponse>> sendOtp(String phone, String email) {
        MutableLiveData<Result<OtpSendResponse>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        api.sendOtp(new SendOtpRequest(phone, email)).enqueue(new Callback<OtpSendResponse>() {
            @Override
            public void onResponse(Call<OtpSendResponse> call, Response<OtpSendResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    result.postValue(Result.success(response.body()));
                    return;
                }

                String message = ApiClient.getErrorMessage(response);
                Integer retryAfterSeconds = ApiClient.getRetryAfterSeconds(response);
                result.postValue(Result.error(message, retryAfterSeconds));
            }

            @Override
            public void onFailure(Call<OtpSendResponse> call, Throwable t) {
                result.postValue(Result.error(NetworkErrorUtil.toUserMessage(t)));
            }
        });

        return result;
    }

    public LiveData<Result<AuthResponse>> verifyOtp(String phone, String email, String code) {
        MutableLiveData<Result<AuthResponse>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        VerifyOtpRequest request = new VerifyOtpRequest(phone, email, code, null);
        api.verifyOtp(request).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse auth = response.body();
                    persistSession(auth, phone, email);
                    result.postValue(Result.success(auth));
                    return;
                }

                String message = ApiClient.getErrorMessage(response);
                Integer retryAfterSeconds = ApiClient.getRetryAfterSeconds(response);
                result.postValue(Result.error(message, retryAfterSeconds));
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                result.postValue(Result.error(NetworkErrorUtil.toUserMessage(t)));
            }
        });

        return result;
    }

    /**
     * Kept for compatibility with older call sites. This flow is backend-driven.
     */
    public LiveData<Result<AuthResponse>> signInWithCredential(PhoneAuthCredential credential) {
        MutableLiveData<Result<AuthResponse>> result = new MutableLiveData<>();
        result.setValue(Result.error("Firebase sign-in is not enabled for this build."));
        return result;
    }

    public void logout() {
        sessionManager.clearSession();
    }

    private void persistSession(AuthResponse auth, String phone, String email) {
        sessionManager.saveTokens(auth.accessToken, auth.refreshToken);

        if (auth.user != null) {
            sessionManager.saveUser(
                    auth.user.id,
                    auth.user.phone,
                    auth.user.email,
                    auth.user.fullName,
                    auth.user.profilePhotoUrl,
                    auth.user.kycStatus,
                    auth.user.role,
                    auth.user.phoneVerified,
                    auth.user.emailVerified);
            return;
        }

        sessionManager.saveSession(null, phone != null ? phone : email);
    }

    public static class Result<T> {
        public enum Status {
            LOADING, SUCCESS, ERROR
        }

        public final Status status;
        public final T data;
        public final String error;
        public final Integer retryAfterSeconds;

        private Result(Status status, T data, String error, Integer retryAfterSeconds) {
            this.status = status;
            this.data = data;
            this.error = error;
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public static <T> Result<T> loading() {
            return new Result<>(Status.LOADING, null, null, null);
        }

        public static <T> Result<T> success(T data) {
            return new Result<>(Status.SUCCESS, data, null, null);
        }

        public static <T> Result<T> error(String message) {
            return new Result<>(Status.ERROR, null, message, null);
        }

        public static <T> Result<T> error(String message, Integer retryAfterSeconds) {
            return new Result<>(Status.ERROR, null, message, retryAfterSeconds);
        }
    }
}
