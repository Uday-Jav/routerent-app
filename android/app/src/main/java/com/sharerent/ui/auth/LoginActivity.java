package com.sharerent.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.sharerent.BuildConfig;
import com.sharerent.R;
import com.sharerent.data.model.OtpSendResponse;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.databinding.ActivityLoginBinding;
import com.sharerent.ui.main.MainActivity;

import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * LoginActivity — Backend OTP Authentication + Forgot Password
 *
 * Step 1: User enters email/phone → Backend sends OTP.
 * Step 2: User enters 6-digit OTP → verifies and stores JWT.
 * Forgot Password: User enters email → receives OTP → verifies identity.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;

    private String identifier = "";
    private boolean otpSent = false;
    private CountDownTimer countDownTimer;

    // Forgot password state
    private boolean forgotPasswordMode = false;
    private boolean forgotOtpSent = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        setupObservers();
        setupClickListeners();
    }

    // ── UI setup ───────────────────────────────────────────────────────────────

    private void setupClickListeners() {
        // Primary CTA — alternates between "Send OTP" and "Verify"
        binding.btnPrimary.setOnClickListener(v -> {
            if (!otpSent) {
                handleSendOtp();
            } else {
                handleVerifyOtp();
            }
        });

        // Resend OTP link
        binding.btnResend.setOnClickListener(v -> {
            if (!TextUtils.isEmpty(identifier)) {
                if (android.util.Patterns.EMAIL_ADDRESS.matcher(identifier).matches()) {
                    viewModel.sendOtp(null, identifier, this);
                } else {
                    viewModel.sendOtp(identifier, null, this);
                }
                startResendTimer();
            }
        });

        // Edit phone number — go back to step 1
        binding.btnEditPhone.setOnClickListener(v -> {
            otpSent = false;
            stopResendTimer();
            showPhoneStep();
        });

        // ── Forgot Password ──
        binding.tvForgotPassword.setOnClickListener(v -> showForgotPasswordMode());

        binding.tvBackToLogin.setOnClickListener(v -> hideForgotPasswordMode());

        binding.btnForgotAction.setOnClickListener(v -> {
            if (!forgotOtpSent) {
                handleForgotSendOtp();
            } else {
                handleForgotVerifyOtp();
            }
        });
    }

    private void setupObservers() {
        // OTP send/auto-verify result
        viewModel.getOtpSendResult().observe(this, result -> {
            if (result == null)
                return;
            switch (result.status) {
                case LOADING -> setLoading(true);
                case SUCCESS -> {
                    setLoading(false);
                    OtpSendResponse payload = result.data;
                    if (payload != null) {
                        otpSent = true;
                        identifier = normalizeIdentifier(binding.etPhone.getText().toString());
                        showOtpStep();
                        maybeShowDebugOtp(payload);
                        startResendTimer();
                        String toastMessage = payload.message != null && !payload.message.isBlank()
                                ? payload.message
                                : "OTP sent to " + identifier;
                        Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show();
                    }
                }
                case ERROR -> {
                    setLoading(false);
                    showError(result.error);
                }
            }
        });

        // OTP verify result
        viewModel.getOtpVerifyResult().observe(this, result -> {
            if (result == null)
                return;
            switch (result.status) {
                case LOADING -> setLoading(true);
                case SUCCESS -> {
                    setLoading(false);
                    stopResendTimer();
                    navigateToHome();
                }
                case ERROR -> {
                    setLoading(false);
                    showError(result.error);
                }
            }
        });
    }

    // ── Login Actions ──────────────────────────────────────────────────────────

    private void handleSendOtp() {
        identifier = normalizeIdentifier(binding.etPhone.getText().toString());
        if (TextUtils.isEmpty(identifier)) {
            binding.tilPhone.setError("Enter email or phone number");
            return;
        }
        binding.tilPhone.setError(null);

        if (android.util.Patterns.EMAIL_ADDRESS.matcher(identifier).matches()) {
            viewModel.sendOtp(null, identifier, this);
        } else {
            if (!isValidPhone(identifier)) {
                binding.tilPhone.setError("Enter a valid phone number");
                return;
            }
            viewModel.sendOtp(identifier, null, this);
        }
    }

    private void handleVerifyOtp() {
        String otp = binding.etOtp.getText().toString().trim();

        if (otp.length() != 6) {
            binding.tilOtp.setError("Enter the 6-digit OTP");
            return;
        }
        binding.tilOtp.setError(null);
        viewModel.verifyOtp(otp);
    }

    // ── Forgot Password Actions ────────────────────────────────────────────────

    private void showForgotPasswordMode() {
        forgotPasswordMode = true;
        forgotOtpSent = false;
        binding.containerPhone.setVisibility(View.GONE);
        binding.tvForgotPassword.setVisibility(View.GONE);
        binding.btnPrimary.setVisibility(View.GONE);
        binding.containerForgotPassword.setVisibility(View.VISIBLE);
        binding.tilForgotOtp.setVisibility(View.GONE);
        binding.btnForgotAction.setText("Send Verification Code");
    }

    private void hideForgotPasswordMode() {
        forgotPasswordMode = false;
        forgotOtpSent = false;
        binding.containerForgotPassword.setVisibility(View.GONE);
        binding.containerPhone.setVisibility(View.VISIBLE);
        binding.tvForgotPassword.setVisibility(View.VISIBLE);
        binding.btnPrimary.setVisibility(View.VISIBLE);
        showPhoneStep();
    }

    private void handleForgotSendOtp() {
        String email = binding.etForgotEmail.getText().toString().trim();
        if (TextUtils.isEmpty(email)) {
            binding.tilForgotEmail.setError("Enter your email");
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilForgotEmail.setError("Enter a valid email address");
            return;
        }
        binding.tilForgotEmail.setError(null);
        setLoading(true);

        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.sendForgotPasswordOtp(Map.of("email", email)).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                setLoading(false);
                if (response.isSuccessful()) {
                    forgotOtpSent = true;
                    binding.tilForgotOtp.setVisibility(View.VISIBLE);
                    binding.btnForgotAction.setText("Verify Code");
                    Toast.makeText(LoginActivity.this, "Verification code sent to " + email, Toast.LENGTH_SHORT)
                            .show();
                } else {
                    String msg = ApiClient.getErrorMessage(response);
                    showError(msg);
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                setLoading(false);
                showError(t.getMessage() != null ? t.getMessage() : "Network error");
            }
        });
    }

    private void handleForgotVerifyOtp() {
        String email = binding.etForgotEmail.getText().toString().trim();
        String otp = binding.etForgotOtp.getText().toString().trim();

        if (otp.length() != 6) {
            binding.tilForgotOtp.setError("Enter the 6-digit code");
            return;
        }
        binding.tilForgotOtp.setError(null);
        setLoading(true);

        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.verifyForgotPasswordOtp(Map.of("email", email, "otp", otp))
                .enqueue(new Callback<Map<String, String>>() {
                    @Override
                    public void onResponse(Call<Map<String, String>> call,
                            Response<Map<String, String>> response) {
                        setLoading(false);
                        if (response.isSuccessful()) {
                            Toast.makeText(LoginActivity.this, "Identity verified! You can now login.",
                                    Toast.LENGTH_LONG).show();
                            hideForgotPasswordMode();
                            // Pre-fill the email field for easy login
                            binding.etPhone.setText(email);
                        } else {
                            String msg = ApiClient.getErrorMessage(response);
                            showError(msg);
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                        setLoading(false);
                        showError(t.getMessage() != null ? t.getMessage() : "Network error");
                    }
                });
    }

    // ── Timers & State Navigation ──────────────────────────────────────────────

    private void startResendTimer() {
        binding.btnResend.setEnabled(false);
        countDownTimer = new CountDownTimer(60000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                String val = "Resend in " + (millisUntilFinished / 1000) + "s";
                binding.btnResend.setText(val);
            }

            @Override
            public void onFinish() {
                binding.btnResend.setText("Resend OTP");
                binding.btnResend.setEnabled(true);
            }
        }.start();
    }

    private void stopResendTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        binding.btnResend.setText("Resend OTP");
        binding.btnResend.setEnabled(true);
    }

    private void showPhoneStep() {
        binding.containerPhone.setVisibility(View.VISIBLE);
        binding.containerOtp.setVisibility(View.GONE);
        binding.btnPrimary.setText(R.string.send_otp);
        binding.btnEditPhone.setVisibility(View.GONE);
        binding.btnResend.setVisibility(View.GONE);
    }

    private void showOtpStep() {
        binding.containerPhone.setVisibility(View.GONE);
        binding.containerOtp.setVisibility(View.VISIBLE);
        binding.tvPhoneDisplay.setText(identifier);
        binding.btnPrimary.setText(R.string.verify_otp);
        binding.btnEditPhone.setVisibility(View.VISIBLE);
        binding.btnResend.setVisibility(View.VISIBLE);

        // Hide explicit name field since Firebase handles user tokens
        if (binding.etName != null) {
            View parent = (View) binding.etName.getParent();
            if (parent != null)
                parent.setVisibility(View.GONE);
        }
    }

    private void maybeShowDebugOtp(OtpSendResponse payload) {
        if (!BuildConfig.DEBUG || payload == null || payload.debugOtp == null || payload.debugOtp.isBlank()) {
            return;
        }
        binding.etOtp.setText(payload.debugOtp);
        Toast.makeText(this, "Debug OTP: " + payload.debugOtp, Toast.LENGTH_LONG).show();
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnPrimary.setEnabled(!loading);
        binding.btnForgotAction.setEnabled(!loading);
    }

    private void showError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void navigateToHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private String normalizeIdentifier(String rawIdentifier) {
        String trimmed = rawIdentifier != null ? rawIdentifier.trim() : "";
        if (trimmed.isEmpty()) {
            return "";
        }

        if (android.util.Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
            return trimmed.toLowerCase(Locale.US);
        }

        return normalizePhone(trimmed);
    }

    private String normalizePhone(String rawPhone) {
        boolean hasLeadingPlus = rawPhone.startsWith("+");
        String digitsOnly = rawPhone.replaceAll("\\D", "");
        if (digitsOnly.isEmpty()) {
            return "";
        }
        if (hasLeadingPlus) {
            return "+" + digitsOnly;
        }
        if (digitsOnly.length() == 10) {
            return "+91" + digitsOnly;
        }
        return digitsOnly;
    }

    private boolean isValidPhone(String phone) {
        return phone != null && phone.matches("^\\+?[0-9]{10,15}$");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopResendTimer();
    }
}
