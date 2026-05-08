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
 * ViewModel for direct email/password auth with OTP-based password recovery.
 */
public class AuthViewModel extends AndroidViewModel {

    public enum ScreenMode {
        LOGIN,
        REGISTER
    }

    private final AuthRepository repository;
    private final AuthAnalyticsTracker analyticsTracker;
    private final MutableLiveData<ScreenMode> screenMode = new MutableLiveData<>(ScreenMode.LOGIN);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loginComplete = new MutableLiveData<>(false);
    private final MediatorLiveData<AuthRepository.Result<AuthResponse>> authResult = new MediatorLiveData<>();

    public AuthViewModel(@NonNull Application application) {
        super(application);
        repository = new AuthRepository(application);
        analyticsTracker = new AuthAnalyticsTracker(application);
    }

    public void selectScreenMode(ScreenMode mode) {
        screenMode.setValue(mode);
        errorMessage.setValue(null);
    }

    public void requestLoginOtp(String email, String password) {
        requestLogin(email, password);
    }

    public void requestLogin(String email, String password) {
        loginComplete.setValue(false);
        errorMessage.setValue(null);
        handleAuth(repository.loginWithEmail(email, password));
    }

    public void requestRegistrationOtp(String fullName, String email, String password) {
        requestRegistration(fullName, email, password);
    }

    public void requestRegistration(String fullName, String email, String password) {
        loginComplete.setValue(false);
        errorMessage.setValue(null);
        handleAuth(repository.registerWithEmail(fullName, email, password));
    }

    public void clearError() {
        errorMessage.setValue(null);
    }

    public void logout() {
        repository.logout();
    }

    public LiveData<ScreenMode> getScreenMode() {
        return screenMode;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<Boolean> getLoginComplete() {
        return loginComplete;
    }

    public LiveData<AuthRepository.Result<AuthResponse>> getAuthResult() {
        return authResult;
    }

    public LiveData<AuthRepository.Result<java.util.Map<String, String>>> sendForgotPasswordOtp(String email) {
        return repository.sendForgotPasswordOtp(email);
    }

    public LiveData<AuthRepository.Result<java.util.Map<String, String>>> resetForgotPassword(
            String email,
            String otp,
            String newPassword) {
        return repository.resetForgotPassword(email, otp, newPassword);
    }

    private void handleAuth(LiveData<AuthRepository.Result<AuthResponse>> source) {
        authResult.addSource(source, result -> {
            authResult.setValue(result);
            handleAuthResult(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                authResult.removeSource(source);
            }
        });
    }

    private void handleAuthResult(AuthRepository.Result<AuthResponse> result) {
        switch (result.status) {
            case LOADING -> loading.setValue(true);
            case SUCCESS -> {
                loading.setValue(false);
                errorMessage.setValue(null);
                analyticsTracker.trackLoginSuccess(
                        getAnalyticsMethod(),
                        result.data != null && result.data.newUser);
                loginComplete.setValue(true);
            }
            case ERROR -> {
                loading.setValue(false);
                loginComplete.setValue(false);
                errorMessage.setValue(result.error);
                analyticsTracker.trackLoginFailure(getAnalyticsMethod(), result.error);
            }
        }
    }

    private String getAnalyticsMethod() {
        ScreenMode currentMode = screenMode.getValue();
        if (currentMode == ScreenMode.REGISTER) {
            return "register_email_password";
        }
        return "login_email_password";
    }
}
