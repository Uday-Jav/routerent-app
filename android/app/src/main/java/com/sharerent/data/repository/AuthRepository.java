package com.sharerent.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.sharerent.data.model.AuthResponse;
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
 * Repository for authentication — supports email/password and Firebase phone auth.
 */
public class AuthRepository {

    private final ShareRentApi api;
    private final SessionManager sessionManager;
    private final FirebaseAuth firebaseAuth;

    public AuthRepository(Context context) {
        this.api = ApiClient.createService(ShareRentApi.class);
        this.sessionManager = new SessionManager(context);
        this.firebaseAuth = FirebaseAuth.getInstance();
    }

    /**
     * Email + password login.
     */
    public LiveData<Result<AuthResponse>> loginWithEmail(String email, String password) {
        MutableLiveData<Result<AuthResponse>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);

        api.loginWithEmail(body).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse auth = response.body();
                    persistSession(auth, email);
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
     * Firebase phone login (kept for future re-activation).
     */
    public LiveData<Result<AuthResponse>> loginWithFirebasePhone(String idToken, String phone) {
        MutableLiveData<Result<AuthResponse>> result = new MutableLiveData<>();
        result.setValue(Result.loading());

        Map<String, String> body = new HashMap<>();
        body.put("idToken", idToken);

        api.firebasePhoneLogin(body).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse auth = response.body();
                    persistSession(auth, phone);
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

    public void logout() {
        firebaseAuth.signOut();
        sessionManager.clearSession();
    }

    private void persistSession(AuthResponse auth, String identifier) {
        sessionManager.saveAuthSession(auth, identifier);
        if (auth == null || auth.user == null) {
            sessionManager.saveSession(null, identifier);
        }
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
