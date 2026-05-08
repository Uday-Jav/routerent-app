package com.sharerent.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.model.OtpSendResponse;
import com.sharerent.data.model.SendOtpRequest;
import com.sharerent.data.model.VerifyOtpRequest;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.SessionManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for backend authentication and password recovery.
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
                    persistSession(auth, phone != null ? phone : email);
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

    public LiveData<Result<AuthResponse>> loginWithEmail(String email, String password) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        return enqueueAuth(api.loginWithEmail(body), email);
    }

    public LiveData<Result<AuthResponse>> registerWithEmail(String fullName, String email, String password) {
        Map<String, String> body = new HashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("password", password);
        return enqueueAuth(api.registerWithEmail(body), email);
    }

    public LiveData<Result<OtpSendResponse>> sendLoginOtp(String email, String password) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        return enqueue(api.sendLoginOtp(body));
    }

    public LiveData<Result<AuthResponse>> verifyLoginOtp(String email, String password, String code) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        body.put("otp", code);
        return enqueueAuth(api.verifyLoginOtp(body), email);
    }

    public LiveData<Result<OtpSendResponse>> sendRegistrationOtp(String fullName, String email, String password) {
        Map<String, String> body = new HashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("password", password);
        return enqueue(api.sendRegistrationOtp(body));
    }

    public LiveData<Result<AuthResponse>> verifyRegistrationOtp(String fullName, String email, String password, String code) {
        Map<String, String> body = new HashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("password", password);
        body.put("otp", code);
        return enqueueAuth(api.verifyRegistrationOtp(body), email);
    }

    public LiveData<Result<Map<String, String>>> sendForgotPasswordOtp(String email) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        return enqueue(api.sendForgotPasswordOtp(body));
    }

    public LiveData<Result<Map<String, String>>> resetForgotPassword(String email, String otp, String newPassword) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("otp", otp);
        body.put("newPassword", newPassword);
        return enqueue(api.resetForgotPassword(body));
    }

    public void logout() {
        sessionManager.clearSession();
    }

    private void persistSession(AuthResponse auth, String fallbackIdentifier) {
        sessionManager.saveAuthSession(auth, fallbackIdentifier);
    }

    private <T> LiveData<Result<T>> enqueue(Call<T> call) {
        MutableLiveData<Result<T>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                if (response.isSuccessful() && response.body() != null) {
                    result.postValue(Result.success(response.body()));
                    return;
                }

                String message = ApiClient.getErrorMessage(response);
                Integer retryAfterSeconds = ApiClient.getRetryAfterSeconds(response);
                result.postValue(Result.error(message, retryAfterSeconds));
            }

            @Override
            public void onFailure(Call<T> call, Throwable t) {
                result.postValue(Result.error(NetworkErrorUtil.toUserMessage(t)));
            }
        });

        return result;
    }

    private LiveData<Result<AuthResponse>> enqueueAuth(Call<AuthResponse> call, String fallbackIdentifier) {
        MutableLiveData<Result<AuthResponse>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse auth = response.body();
                    persistSession(auth, fallbackIdentifier);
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
