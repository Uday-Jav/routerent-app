package com.sharerent.ui.auth;

import android.app.Activity;
import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.google.firebase.auth.PhoneAuthCredential;
import com.sharerent.data.repository.AuthRepository;

/**
 * AuthViewModel — lifecycle-aware ViewModel for OTP login flow securely
 * interacting with Firebase.
 * Survives configuration changes (screen rotation).
 */
public class AuthViewModel extends AndroidViewModel {

    private final AuthRepository repository;

    // Exposed as MediatorLiveData for send and verify results
    private final MediatorLiveData<AuthRepository.Result<String>> otpSendResult = new MediatorLiveData<>();
    private final MediatorLiveData<AuthRepository.Result<String>> otpVerifyResult = new MediatorLiveData<>();

    public AuthViewModel(@NonNull Application application) {
        super(application);
        repository = new AuthRepository(application);
    }

    // ── OTP Send ──────────────────────────────────────────────────────────────

    public void sendOtp(String phone, String email, Activity activity) {
        LiveData<AuthRepository.Result<String>> source = repository.sendOtp(phone, email, activity);
        otpSendResult.addSource(source, result -> {
            otpSendResult.setValue(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                otpSendResult.removeSource(source);
            }
        });
    }

    public LiveData<AuthRepository.Result<String>> getOtpSendResult() {
        return otpSendResult;
    }

    // ── OTP Verify ────────────────────────────────────────────────────────────

    public void verifyOtp(String code) {
        LiveData<AuthRepository.Result<String>> source = repository.verifyOtp(code);
        otpVerifyResult.addSource(source, result -> {
            otpVerifyResult.setValue(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                otpVerifyResult.removeSource(source);
            }
        });
    }

    public void signInWithCredential(PhoneAuthCredential credential) {
        LiveData<AuthRepository.Result<String>> source = repository.signInWithCredential(credential);
        otpVerifyResult.addSource(source, result -> {
            otpVerifyResult.setValue(result);
            if (result.status != AuthRepository.Result.Status.LOADING) {
                otpVerifyResult.removeSource(source);
            }
        });
    }

    public LiveData<AuthRepository.Result<String>> getOtpVerifyResult() {
        return otpVerifyResult;
    }

    // ── Logout ────────────────────────────────────────────────────────────────

    public void logout() {
        repository.logout();
    }
}
