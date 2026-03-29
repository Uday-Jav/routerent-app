package com.sharerent.ui.auth;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.auth.api.phone.SmsRetriever;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.gms.common.api.Status;
import com.google.android.material.snackbar.Snackbar;
import com.sharerent.BuildConfig;
import com.sharerent.R;
import com.sharerent.data.model.OtpSendResponse;
import com.sharerent.databinding.ActivityLoginBinding;
import com.sharerent.ui.main.MainActivity;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Login screen for backend-driven OTP authentication.
 */
public class LoginActivity extends AppCompatActivity {

    private static final Pattern OTP_PATTERN = Pattern.compile("\\b(\\d{6})\\b");

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;
    private CountDownTimer resendTimer;
    private BroadcastReceiver smsConsentReceiver;
    private boolean smsReceiverRegistered = false;

    private final ActivityResultLauncher<Intent> smsConsentLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    String message = result.getData().getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE);
                    handleIncomingOtpMessage(message);
                    return;
                }

                Snackbar.make(binding.getRoot(), R.string.login_sms_consent_denied, Snackbar.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        setupMethodToggle();
        setupInputListeners();
        setupClickListeners();
        observeViewModel();

        AuthViewModel.LoginMethod method = viewModel.getLoginMethod().getValue();
        renderLoginMethod(method != null ? method : AuthViewModel.LoginMethod.EMAIL);
        renderOtpStep(Boolean.TRUE.equals(viewModel.getOtpStepVisible().getValue()));
        renderStateCardForContactEntry(method != null ? method : AuthViewModel.LoginMethod.EMAIL);
        renderLoading(Boolean.TRUE.equals(viewModel.getLoading().getValue()));
    }

    private void setupMethodToggle() {
        binding.toggleLoginMethod.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }

            if (checkedId == R.id.btnMethodEmail) {
                viewModel.selectLoginMethod(AuthViewModel.LoginMethod.EMAIL);
            } else {
                viewModel.selectLoginMethod(AuthViewModel.LoginMethod.PHONE);
            }
        });
    }

    private void setupInputListeners() {
        binding.etPhone.addTextChangedListener(simpleWatcher(() -> {
            binding.tilPhone.setError(null);
            viewModel.clearError();
            if (!isOtpStepVisible()) {
                renderStateCardForContactEntry(AuthViewModel.LoginMethod.PHONE);
            }
        }));

        binding.etEmail.addTextChangedListener(simpleWatcher(() -> {
            binding.tilEmail.setError(null);
            viewModel.clearError();
            if (!isOtpStepVisible()) {
                renderStateCardForContactEntry(AuthViewModel.LoginMethod.EMAIL);
            }
        }));

        binding.etOtp.addTextChangedListener(simpleWatcher(() -> {
            binding.tilOtp.setError(null);
            viewModel.clearError();
            if (binding.etOtp.getText() != null && binding.etOtp.getText().length() == 6) {
                hideKeyboard();
                attemptVerifyOtp();
            }
        }));

        binding.etPhone.setOnEditorActionListener(this::handleEditorAction);
        binding.etEmail.setOnEditorActionListener(this::handleEditorAction);
        binding.etOtp.setOnEditorActionListener(this::handleEditorAction);
    }

    private void setupClickListeners() {
        binding.btnPrimary.setOnClickListener(v -> {
            if (isOtpStepVisible()) {
                attemptVerifyOtp();
            } else {
                attemptSendOtp();
            }
        });

        binding.btnChangeIdentifier.setOnClickListener(v -> {
            binding.etOtp.setText(null);
            stopSmsUserConsent();
            viewModel.resetToContactEntry();
        });

        binding.btnResend.setOnClickListener(v -> viewModel.resendOtp());

        if (binding.btnRetryError != null) {
            binding.btnRetryError.setOnClickListener(v -> {
                viewModel.clearError();
                if (isOtpStepVisible()) {
                    attemptVerifyOtp();
                } else {
                    attemptSendOtp();
                }
            });
        }
    }

    private void observeViewModel() {
        viewModel.getLoginMethod().observe(this, this::renderLoginMethod);
        viewModel.getOtpStepVisible().observe(this, this::renderOtpStep);
        viewModel.getLoading().observe(this, this::renderLoading);
        viewModel.getErrorMessage().observe(this, this::renderErrorCard);

        viewModel.getLastOtpResponse().observe(this, response -> {
            if (response == null) {
                return;
            }

            binding.tvDestination.setText(getString(R.string.login_destination_prefix, response.destination));
            renderStateCardForOtp(response);
            maybePrefillDebugOtp(response);

            if (viewModel.isPhoneFlow()) {
                startSmsUserConsent();
            } else {
                stopSmsUserConsent();
            }
        });

        viewModel.getResendAvailableAtMillis().observe(this, this::startResendTimer);

        viewModel.getLoginComplete().observe(this, complete -> {
            if (Boolean.TRUE.equals(complete)) {
                navigateToHome();
            }
        });

        // Crucial: These need active observers so the MediatorLiveData pipelines in AuthViewModel can execute!
        viewModel.getOtpSendResult().observe(this, result -> { /* Trigger handled inside ViewModel via side-effects */ });
        viewModel.getOtpVerifyResult().observe(this, result -> { /* Trigger handled inside ViewModel via side-effects */ });
    }

    private void attemptSendOtp() {
        clearFieldErrors();
        viewModel.clearError();

        AuthViewModel.LoginMethod method = getCurrentMethod();
        if (method == AuthViewModel.LoginMethod.EMAIL) {
            String email = normalizeEmail(binding.etEmail.getText());
            if (TextUtils.isEmpty(email)) {
                binding.tilEmail.setError("Enter your email address");
                triggerErrorAnimation(binding.tilEmail);
                return;
            }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.tilEmail.setError("Enter a valid email address");
                triggerErrorAnimation(binding.tilEmail);
                return;
            }

            binding.etEmail.setText(email);
            viewModel.requestOtp(null, email);
            return;
        }

        String phone = normalizePhone(binding.etPhone.getText());
        if (TextUtils.isEmpty(phone)) {
            binding.tilPhone.setError("Enter your phone number");
            triggerErrorAnimation(binding.tilPhone);
            return;
        }
        if (!isValidPhone(phone)) {
            binding.tilPhone.setError("Enter a valid phone number");
            triggerErrorAnimation(binding.tilPhone);
            return;
        }

        binding.etPhone.setText(phone);
        viewModel.requestOtp(phone, null);
    }

    private void attemptVerifyOtp() {
        binding.tilOtp.setError(null);
        viewModel.clearError();

        String otp = binding.etOtp.getText() != null ? binding.etOtp.getText().toString().trim() : "";
        if (!otp.matches("^\\d{6}$")) {
            binding.tilOtp.setError("Enter the 6-digit OTP");
            triggerErrorAnimation(binding.tilOtp);
            return;
        }

        viewModel.verifyOtp(otp);
    }

    private void renderLoginMethod(AuthViewModel.LoginMethod method) {
        if (method == null) {
            return;
        }

        if (method == AuthViewModel.LoginMethod.EMAIL) {
            binding.toggleLoginMethod.check(R.id.btnMethodEmail);
            binding.tilPhone.setVisibility(View.GONE);
            binding.tilEmail.setVisibility(View.VISIBLE);
        } else {
            binding.toggleLoginMethod.check(R.id.btnMethodPhone);
            binding.tilPhone.setVisibility(View.VISIBLE);
            binding.tilEmail.setVisibility(View.GONE);
        }

        if (!isOtpStepVisible()) {
            renderStateCardForContactEntry(method);
        }
    }

    private void renderOtpStep(@Nullable Boolean showOtpStep) {
        android.util.Log.i("LoginActivity", "renderOtpStep: show=" + showOtpStep);
        // TransitionManager.beginDelayedTransition(binding.getRoot(), new AutoTransition());
        boolean show = Boolean.TRUE.equals(showOtpStep);
        binding.toggleLoginMethod.setVisibility(show ? View.GONE : View.VISIBLE);
        binding.groupContactEntry.setVisibility(show ? View.GONE : View.VISIBLE);
        binding.groupOtp.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.btnPrimary.setText(show ? R.string.login_primary_verify : R.string.login_primary_request);

        if (!show) {
            binding.tvDestination.setText(null);
            binding.tvResendCountdown.setText(null);
            binding.btnResend.setEnabled(false);
            stopResendTimer();
            stopSmsUserConsent();
            renderStateCardForContactEntry(getCurrentMethod());
        }
    }

    private void renderStateCardForContactEntry(AuthViewModel.LoginMethod method) {
        binding.cardState.setCardBackgroundColor(ContextCompat.getColor(this, R.color.auth_info_bg));
        binding.stateIconContainer.setBackgroundColor(ContextCompat.getColor(this, R.color.auth_info_icon_bg));
        binding.ivStateIcon.setImageResource(R.drawable.ic_shield);
        binding.ivStateIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary_accent_dark));
        binding.tvStateTitle.setText(R.string.login_initial_title);
        binding.tvStateBody.setText(method == AuthViewModel.LoginMethod.EMAIL
                ? R.string.login_email_state_message
                : R.string.login_phone_state_message);
    }

    private void renderStateCardForOtp(OtpSendResponse response) {
        binding.cardState.setCardBackgroundColor(ContextCompat.getColor(this, R.color.auth_info_bg));
        binding.stateIconContainer.setBackgroundColor(ContextCompat.getColor(this, R.color.auth_info_icon_bg));
        binding.ivStateIcon.setImageResource(R.drawable.ic_shield);
        binding.ivStateIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary_accent_dark));
        binding.tvStateTitle.setText(R.string.login_code_sent_title);

        long expiryMinutes = Math.max(1L, response.expiresInSeconds / 60L);
        String channelMessage = "email".equalsIgnoreCase(response.channel)
                ? "Check your inbox and spam folder. "
                : "Enter the code from SMS. Auto-fill works when supported. ";
        binding.tvStateBody.setText(channelMessage + "This code expires in " + expiryMinutes + " minutes.");
    }

    private void renderErrorCard(@Nullable String message) {
        TransitionManager.beginDelayedTransition(binding.getRoot(), new AutoTransition());
        if (TextUtils.isEmpty(message)) {
            binding.cardError.setVisibility(View.GONE);
            return;
        }

        binding.cardError.setVisibility(View.VISIBLE);
        triggerErrorAnimation(binding.cardError);
        binding.tvErrorTitle.setText(resolveErrorTitle(message));
        binding.tvErrorMessage.setText(message);

        if (binding.btnRetryError != null) {
            binding.btnRetryError.setVisibility(View.VISIBLE);
        }
    }

    private int resolveErrorTitle(String message) {
        String lower = message.toLowerCase(Locale.US);
        if (lower.contains("network") || lower.contains("internet") || lower.contains("connection")
                || lower.contains("unavailable") || lower.contains("timeout")) {
            return R.string.login_error_title_network;
        }
        if (lower.contains("too many") || lower.contains("retry")) {
            return R.string.login_error_title_limit;
        }
        if (lower.contains("otp") || lower.contains("code") || lower.contains("expired")) {
            return R.string.login_error_title_otp;
        }
        return R.string.login_error_title_generic;
    }

    private void renderLoading(@Nullable Boolean loadingValue) {
        TransitionManager.beginDelayedTransition(binding.getRoot(), new AutoTransition());
        boolean loading = Boolean.TRUE.equals(loadingValue);
        binding.loadingOverlay.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnPrimary.setEnabled(!loading);
        binding.btnChangeIdentifier.setEnabled(!loading);
        updateResendUi(getRemainingResendMillis());
    }

    private void startResendTimer(@Nullable Long availableAtMillis) {
        stopResendTimer();

        long remainingMillis = availableAtMillis == null ? 0L : availableAtMillis - System.currentTimeMillis();
        if (remainingMillis <= 0L) {
            updateResendUi(0L);
            return;
        }

        resendTimer = new CountDownTimer(remainingMillis, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                updateResendUi(millisUntilFinished);
            }

            @Override
            public void onFinish() {
                updateResendUi(0L);
            }
        };
        resendTimer.start();
        updateResendUi(remainingMillis);
    }

    private void updateResendUi(long remainingMillis) {
        if (!isOtpStepVisible()) {
            binding.btnResend.setEnabled(false);
            binding.tvResendCountdown.setText(null);
            return;
        }

        boolean loading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        boolean canResend = remainingMillis <= 0L && !loading;
        binding.btnResend.setEnabled(canResend);

        if (canResend) {
            binding.tvResendCountdown.setText(R.string.login_resend_ready);
            binding.btnResend.setText(R.string.login_resend);
            return;
        }

        long totalSeconds = Math.max(1L, remainingMillis / 1000L);
        int minutes = (int) (totalSeconds / 60L);
        int seconds = (int) (totalSeconds % 60L);
        binding.tvResendCountdown.setText(getString(R.string.login_resend_countdown, minutes, seconds));
        binding.btnResend.setText(R.string.login_resend);
    }

    private long getRemainingResendMillis() {
        Long availableAtMillis = viewModel.getResendAvailableAtMillis().getValue();
        if (availableAtMillis == null) {
            return 0L;
        }
        return Math.max(0L, availableAtMillis - System.currentTimeMillis());
    }

    private void maybePrefillDebugOtp(OtpSendResponse response) {
        if (!BuildConfig.DEBUG || response == null || TextUtils.isEmpty(response.debugOtp)) {
            return;
        }
        binding.etOtp.setText(response.debugOtp);
        Snackbar.make(binding.getRoot(), "Debug mode enabled (Auto-filled)", Snackbar.LENGTH_LONG).show();
    }

    private void startSmsUserConsent() {
        stopSmsUserConsent();
        if (!viewModel.isPhoneFlow()) {
            return;
        }

        SmsRetriever.getClient(this).startSmsUserConsent(null);
        IntentFilter intentFilter = new IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION);
        smsConsentReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!SmsRetriever.SMS_RETRIEVED_ACTION.equals(intent.getAction()) || intent.getExtras() == null) {
                    return;
                }

                Status status = (Status) intent.getExtras().get(SmsRetriever.EXTRA_STATUS);
                if (status == null) {
                    return;
                }

                if (status.getStatusCode() == CommonStatusCodes.SUCCESS) {
                    Intent consentIntent = (Intent) intent.getExtras().get(SmsRetriever.EXTRA_CONSENT_INTENT);
                    if (consentIntent != null) {
                        smsConsentLauncher.launch(consentIntent);
                    }
                }
            }
        };

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(smsConsentReceiver, intentFilter, SmsRetriever.SEND_PERMISSION, null,
                    Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(smsConsentReceiver, intentFilter, SmsRetriever.SEND_PERMISSION, null);
        }
        smsReceiverRegistered = true;
    }

    private void stopSmsUserConsent() {
        if (!smsReceiverRegistered || smsConsentReceiver == null) {
            return;
        }

        unregisterReceiver(smsConsentReceiver);
        smsConsentReceiver = null;
        smsReceiverRegistered = false;
    }

    private void handleIncomingOtpMessage(@Nullable String message) {
        if (TextUtils.isEmpty(message)) {
            return;
        }

        Matcher matcher = OTP_PATTERN.matcher(message);
        if (!matcher.find()) {
            return;
        }

        String otp = matcher.group(1);
        binding.etOtp.setText(otp);
        binding.etOtp.setSelection(binding.etOtp.length());
        attemptVerifyOtp();
    }

    private boolean handleEditorAction(TextView v, int actionId, KeyEvent event) {
        boolean isAction = actionId == EditorInfo.IME_ACTION_DONE
                || actionId == EditorInfo.IME_ACTION_GO
                || actionId == EditorInfo.IME_ACTION_NEXT;
        boolean isEnter = event != null
                && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;

        if (!isAction && !isEnter) {
            return false;
        }

        if (v.getId() == R.id.etOtp) {
            attemptVerifyOtp();
        } else if (!isOtpStepVisible()) {
            attemptSendOtp();
        }
        return true;
    }

    private TextWatcher simpleWatcher(Runnable runnable) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                runnable.run();
            }
        };
    }

    private void clearFieldErrors() {
        binding.tilPhone.setError(null);
        binding.tilEmail.setError(null);
        binding.tilOtp.setError(null);
    }

    private boolean isOtpStepVisible() {
        return Boolean.TRUE.equals(viewModel.getOtpStepVisible().getValue());
    }

    private AuthViewModel.LoginMethod getCurrentMethod() {
        AuthViewModel.LoginMethod method = viewModel.getLoginMethod().getValue();
        return method != null ? method : AuthViewModel.LoginMethod.EMAIL;
    }

    private String normalizeEmail(@Nullable Editable editable) {
        String value = editable != null ? editable.toString().trim() : "";
        return value.toLowerCase(Locale.US);
    }

    private String normalizePhone(@Nullable Editable editable) {
        String rawPhone = editable != null ? editable.toString().trim() : "";
        if (rawPhone.isEmpty()) {
            return "";
        }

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
        if (digitsOnly.length() >= 11 && digitsOnly.length() <= 15) {
            return "+" + digitsOnly;
        }
        return digitsOnly;
    }

    private boolean isValidPhone(String phone) {
        return phone != null && phone.matches("^\\+?[1-9]\\d{9,14}$");
    }

    private void navigateToHome() {
        binding.getRoot().performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        stopSmsUserConsent();
        stopResendTimer();

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void stopResendTimer() {
        if (resendTimer != null) {
            resendTimer.cancel();
            resendTimer = null;
        }
    }

    @Override
    protected void onDestroy() {
        stopResendTimer();
        stopSmsUserConsent();
        super.onDestroy();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    private void triggerErrorAnimation(View view) {
        if (view == null) {
            return;
        }
        view.performHapticFeedback(HapticFeedbackConstants.REJECT);
        try {
            Animation shake = AnimationUtils.loadAnimation(this, R.anim.shake);
            view.startAnimation(shake);
        } catch (Exception ignored) {
        }
    }
}
