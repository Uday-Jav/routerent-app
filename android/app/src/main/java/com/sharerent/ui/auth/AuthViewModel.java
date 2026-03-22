package com.sharerent.ui.auth;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.sharerent.analytics.AuthAnalyticsTracker;
import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.repository.AuthRepository;

/**
 * ViewModel for email + password login flow.
 * <p>
 * Firebase Phone Auth and OTP logic have been removed.
 * The OTP system is disabled server-side via feature flag and can be
 * re-enabled in the future without changes to this class.
 */
public class AuthViewModel extends AndroidViewModel {

    private static final String AUTH_METHOD = "password_email";

    private final AuthRepository repository;
    private final AuthAnalyticsTracker analyticsTracker;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loginComplete = new MutableLiveData<>(false);
    private final MediatorLiveData<AuthRepository.Result<AuthResponse>> loginResult = new MediatorLiveData<>();

    public AuthViewModel(@NonNull Application application) {
        super(application);
        repository = new AuthRepository(application);
        analyticsTracker = new AuthAnalyticsTracker(application);
    }

    /**
     * Attempt email + password login.
     */
    public void loginWithEmail(String email, String password) {
        loading.setValue(true);
        errorMessage.setValue(null);
        loginComplete.setValue(false);

        LiveData<AuthRepository.Result<AuthResponse>> source =
                repository.loginWithEmail(email, password);

        loginResult.addSource(source, result -> {
            loginResult.setValue(result);
            handleLoginResult(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                loginResult.removeSource(source);
            }
        });
    }

    private void handleLoginResult(AuthRepository.Result<AuthResponse> result) {
        switch (result.status) {
            case LOADING -> loading.setValue(true);
            case SUCCESS -> {
                loading.setValue(false);
                errorMessage.setValue(null);
                analyticsTracker.trackLoginSuccess(AUTH_METHOD,
                        result.data != null && result.data.newUser);
                loginComplete.setValue(true);
            }
            case ERROR -> {
                loading.setValue(false);
                errorMessage.setValue(result.error);
                analyticsTracker.trackLoginFailure(AUTH_METHOD, result.error);
            }
        }
    }

    public void clearError() {
        errorMessage.setValue(null);
    }

    public void logout() {
        repository.logout();
    }

    // ── LiveData Accessors ─────────────────────────────────────────

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<Boolean> getLoginComplete() {
        return loginComplete;
    }

    public LiveData<AuthRepository.Result<AuthResponse>> getLoginResult() {
        return loginResult;
    }
}
