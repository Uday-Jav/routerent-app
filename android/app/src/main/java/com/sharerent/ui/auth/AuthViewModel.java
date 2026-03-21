package com.sharerent.ui.auth;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.sharerent.analytics.AuthAnalyticsTracker;
import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.model.OtpSendResponse;
import com.sharerent.data.repository.AuthRepository;

/**
 * ViewModel for the login and OTP flow.
 */
public class AuthViewModel extends AndroidViewModel {

    public enum LoginMethod {
        PHONE,
        EMAIL
    }

    private final AuthRepository repository;
    private final AuthAnalyticsTracker analyticsTracker;
    private final MutableLiveData<LoginMethod> loginMethod = new MutableLiveData<>(LoginMethod.PHONE);
    private final MutableLiveData<Boolean> otpStepVisible = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loginComplete = new MutableLiveData<>(false);
    private final MutableLiveData<Long> resendAvailableAtMillis = new MutableLiveData<>(0L);
    private final MutableLiveData<OtpSendResponse> lastOtpResponse = new MutableLiveData<>();
    private final MediatorLiveData<AuthRepository.Result<OtpSendResponse>> otpSendResult = new MediatorLiveData<>();
    private final MediatorLiveData<AuthRepository.Result<AuthResponse>> otpVerifyResult = new MediatorLiveData<>();

    private String pendingPhone;
    private String pendingEmail;
    private boolean lastOtpRequestWasResend;

    public AuthViewModel(@NonNull Application application) {
        super(application);
        repository = new AuthRepository(application);
        analyticsTracker = new AuthAnalyticsTracker(application);
    }

    public void selectLoginMethod(LoginMethod method) {
        loginMethod.setValue(method);
        errorMessage.setValue(null);
    }

    public void requestOtp(String phone, String email) {
        requestOtp(phone, email, false);
    }

    private void requestOtp(String phone, String email, boolean isResend) {
        pendingPhone = phone;
        pendingEmail = email;
        lastOtpRequestWasResend = isResend;
        errorMessage.setValue(null);

        LiveData<AuthRepository.Result<OtpSendResponse>> source = repository.sendOtp(phone, email);
        otpSendResult.addSource(source, result -> {
            otpSendResult.setValue(result);
            handleSendOtpResult(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                otpSendResult.removeSource(source);
            }
        });
    }

    public void resendOtp() {
        if (pendingPhone == null && pendingEmail == null) {
            errorMessage.setValue("Start by entering your email or phone number.");
            return;
        }
        requestOtp(pendingPhone, pendingEmail, true);
    }

    public void verifyOtp(String code) {
        if (pendingPhone == null && pendingEmail == null) {
            errorMessage.setValue("Your login session expired. Request a new OTP.");
            return;
        }

        errorMessage.setValue(null);
        LiveData<AuthRepository.Result<AuthResponse>> source = repository.verifyOtp(pendingPhone, pendingEmail, code);
        otpVerifyResult.addSource(source, result -> {
            otpVerifyResult.setValue(result);
            handleVerifyOtpResult(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                otpVerifyResult.removeSource(source);
            }
        });
    }

    public void resetToContactEntry() {
        otpStepVisible.setValue(false);
        errorMessage.setValue(null);
        resendAvailableAtMillis.setValue(0L);
    }

    public void clearError() {
        errorMessage.setValue(null);
    }

    public LiveData<LoginMethod> getLoginMethod() {
        return loginMethod;
    }

    public LiveData<Boolean> getOtpStepVisible() {
        return otpStepVisible;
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

    public LiveData<Long> getResendAvailableAtMillis() {
        return resendAvailableAtMillis;
    }

    public LiveData<OtpSendResponse> getLastOtpResponse() {
        return lastOtpResponse;
    }

    public LiveData<AuthRepository.Result<OtpSendResponse>> getOtpSendResult() {
        return otpSendResult;
    }

    public LiveData<AuthRepository.Result<AuthResponse>> getOtpVerifyResult() {
        return otpVerifyResult;
    }

    public boolean isPhoneFlow() {
        return loginMethod.getValue() == LoginMethod.PHONE;
    }

    public void logout() {
        repository.logout();
    }

    private void handleSendOtpResult(AuthRepository.Result<OtpSendResponse> result) {
        switch (result.status) {
            case LOADING -> loading.setValue(true);
            case SUCCESS -> {
                loading.setValue(false);
                otpStepVisible.setValue(true);
                errorMessage.setValue(null);
                lastOtpResponse.setValue(result.data);
                analyticsTracker.trackOtpRequested(
                        getAnalyticsMethod(),
                        lastOtpRequestWasResend,
                        result.data != null ? result.data.channel : null);
                long resendDelaySeconds = result.data != null ? result.data.resendAfterSeconds : 30L;
                resendAvailableAtMillis.setValue(System.currentTimeMillis() + (resendDelaySeconds * 1000L));
            }
            case ERROR -> {
                loading.setValue(false);
                errorMessage.setValue(result.error);
                if (result.retryAfterSeconds != null) {
                    resendAvailableAtMillis.setValue(System.currentTimeMillis() + (result.retryAfterSeconds * 1000L));
                }
            }
        }
    }

    private void handleVerifyOtpResult(AuthRepository.Result<AuthResponse> result) {
        switch (result.status) {
            case LOADING -> loading.setValue(true);
            case SUCCESS -> {
                loading.setValue(false);
                errorMessage.setValue(null);
                analyticsTracker.trackOtpSuccess(getAnalyticsMethod());
                analyticsTracker.trackLoginSuccess(
                        getAnalyticsMethod(),
                        result.data != null && result.data.newUser);
                loginComplete.setValue(true);
            }
            case ERROR -> {
                loading.setValue(false);
                errorMessage.setValue(result.error);
                analyticsTracker.trackOtpFailure(getAnalyticsMethod(), result.error, result.retryAfterSeconds);
                analyticsTracker.trackLoginFailure(getAnalyticsMethod(), result.error);
                if (result.retryAfterSeconds != null) {
                    resendAvailableAtMillis.setValue(System.currentTimeMillis() + (result.retryAfterSeconds * 1000L));
                }
            }
        }
    }

    private String getAnalyticsMethod() {
        return isPhoneFlow() ? "phone" : "email";
    }
}
