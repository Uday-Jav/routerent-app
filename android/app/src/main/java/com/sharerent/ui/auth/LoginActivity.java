package com.sharerent.ui.auth;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.sharerent.R;
import com.sharerent.data.repository.AuthRepository;
import com.sharerent.databinding.ActivityLoginBinding;
import com.sharerent.ui.main.MainActivity;

import java.util.Locale;

/**
 * Login screen for direct email/password auth with OTP-based password reset.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        setupInputListeners();
        setupClickListeners();
        observeViewModel();

        AuthViewModel.ScreenMode initialMode = viewModel.getScreenMode().getValue();
        renderScreenMode(initialMode != null ? initialMode : AuthViewModel.ScreenMode.LOGIN);
        renderLoading(Boolean.TRUE.equals(viewModel.getLoading().getValue()));
    }

    private void setupInputListeners() {
        binding.etFullName.addTextChangedListener(simpleWatcher(() -> {
            binding.tilFullName.setError(null);
            viewModel.clearError();
        }));
        binding.etEmail.addTextChangedListener(simpleWatcher(() -> {
            binding.tilEmail.setError(null);
            viewModel.clearError();
        }));
        binding.etPassword.addTextChangedListener(simpleWatcher(() -> {
            binding.tilPassword.setError(null);
            viewModel.clearError();
        }));

        binding.etFullName.setOnEditorActionListener(this::handleEditorAction);
        binding.etEmail.setOnEditorActionListener(this::handleEditorAction);
        binding.etPassword.setOnEditorActionListener(this::handleEditorAction);
    }

    private void setupClickListeners() {
        binding.btnPrimary.setOnClickListener(v -> attemptAuthentication());
        binding.tvSwitchMode.setOnClickListener(v -> switchMode());
        binding.tvForgotPassword.setOnClickListener(v -> showForgotPasswordEmailDialog());
    }

    private void observeViewModel() {
        viewModel.getScreenMode().observe(this, this::renderScreenMode);
        viewModel.getLoading().observe(this, this::renderLoading);
        viewModel.getErrorMessage().observe(this, this::renderErrorCard);

        viewModel.getLoginComplete().observe(this, complete -> {
            if (Boolean.TRUE.equals(complete)) {
                navigateToHome();
            }
        });

        // Keep this observer active so AuthViewModel MediatorLiveData pipelines execute.
        viewModel.getAuthResult().observe(this, result -> {
        });
    }

    private void attemptAuthentication() {
        clearFieldErrors();
        viewModel.clearError();

        AuthViewModel.ScreenMode mode = getCurrentMode();
        String fullName = normalizeName(binding.etFullName.getText());
        String email = normalizeEmail(binding.etEmail.getText());
        String password = normalizePassword(binding.etPassword.getText());

        if (mode == AuthViewModel.ScreenMode.REGISTER && TextUtils.isEmpty(fullName)) {
            binding.tilFullName.setError(getString(R.string.login_error_full_name_required));
            triggerErrorAnimation(binding.tilFullName);
            return;
        }

        if (!isValidEmail(email)) {
            binding.tilEmail.setError(getString(R.string.login_error_email_invalid));
            triggerErrorAnimation(binding.tilEmail);
            return;
        }

        if (password.length() < 6) {
            binding.tilPassword.setError(getString(R.string.login_error_password_short));
            triggerErrorAnimation(binding.tilPassword);
            return;
        }

        hideKeyboard();
        binding.etEmail.setText(email);
        binding.etPassword.setText(password);
        if (mode == AuthViewModel.ScreenMode.REGISTER) {
            binding.etFullName.setText(fullName);
            viewModel.requestRegistration(fullName, email, password);
            return;
        }

        viewModel.requestLogin(email, password);
    }

    private void switchMode() {
        AuthViewModel.ScreenMode nextMode = getCurrentMode() == AuthViewModel.ScreenMode.LOGIN
                ? AuthViewModel.ScreenMode.REGISTER
                : AuthViewModel.ScreenMode.LOGIN;
        viewModel.selectScreenMode(nextMode);
        viewModel.clearError();
        clearFieldErrors();
        renderStateCardForCredentialEntry(nextMode);
    }

    private void renderScreenMode(@Nullable AuthViewModel.ScreenMode mode) {
        if (mode == null) {
            return;
        }

        boolean registerMode = mode == AuthViewModel.ScreenMode.REGISTER;
        binding.tilFullName.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        binding.tvForgotPassword.setVisibility(registerMode ? View.GONE : View.VISIBLE);

        binding.tvCardTitle.setText(registerMode ? R.string.register_card_title : R.string.login_card_title);
        binding.tvCardSubtitle.setText(registerMode ? R.string.register_card_subtitle : R.string.login_card_subtitle);
        binding.tvSwitchMode.setText(registerMode ? R.string.login_switch_to_login : R.string.login_switch_to_register);

        renderStateCardForCredentialEntry(mode);
        updatePrimaryActionLabel();
    }

    private void renderStateCardForCredentialEntry(AuthViewModel.ScreenMode mode) {
        binding.cardState.setCardBackgroundColor(ContextCompat.getColor(this, R.color.auth_info_bg));
        binding.stateIconContainer.setBackgroundColor(ContextCompat.getColor(this, R.color.auth_info_icon_bg));
        binding.ivStateIcon.setImageResource(R.drawable.ic_shield);
        binding.ivStateIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary_accent_dark));
        binding.tvStateTitle.setText(R.string.login_initial_title);
        binding.tvStateBody.setText(mode == AuthViewModel.ScreenMode.REGISTER
                ? R.string.login_register_state_message
                : R.string.login_password_state_message);
    }

    private void renderErrorCard(@Nullable String message) {
        TransitionManager.beginDelayedTransition(binding.getRoot(), new AutoTransition());
        if (TextUtils.isEmpty(message)) {
            binding.cardError.setVisibility(View.GONE);
            return;
        }

        binding.cardError.setVisibility(View.VISIBLE);
        binding.btnRetryError.setVisibility(View.GONE);
        triggerErrorAnimation(binding.cardError);
        binding.tvErrorTitle.setText(resolveErrorTitle(message));
        binding.tvErrorMessage.setText(message);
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
        binding.tvSwitchMode.setEnabled(!loading);
        binding.tvForgotPassword.setEnabled(!loading);
    }

    private void updatePrimaryActionLabel() {
        binding.btnPrimary.setText(getCurrentMode() == AuthViewModel.ScreenMode.REGISTER
                ? R.string.register_primary_request
                : R.string.login_primary_request);
    }

    private void showForgotPasswordEmailDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.login_forgot_title);

        EditText etEmailInput = new EditText(this);
        etEmailInput.setHint(R.string.login_email_hint);
        etEmailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etEmailInput.setText(normalizeEmail(binding.etEmail.getText()));

        LinearLayout container = buildDialogContainer();
        container.addView(etEmailInput);
        builder.setView(container);
        builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.dismiss());
        builder.setPositiveButton(R.string.login_forgot_send_otp, null);

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String email = normalizeEmail(etEmailInput.getText());
            if (!isValidEmail(email)) {
                etEmailInput.setError(getString(R.string.login_error_email_invalid));
                return;
            }
            requestForgotPasswordOtp(email, dialog);
        }));
        dialog.show();
    }

    private void requestForgotPasswordOtp(String email, AlertDialog dialog) {
        observeResultOnce(viewModel.sendForgotPasswordOtp(email), result -> {
            if (result.status == AuthRepository.Result.Status.SUCCESS) {
                dialog.dismiss();
                Snackbar.make(binding.getRoot(), R.string.login_forgot_otp_sent, Snackbar.LENGTH_LONG).show();
                showForgotPasswordResetDialog(email);
                return;
            }
            renderErrorCard(result.error);
        });
    }

    private void showForgotPasswordResetDialog(String email) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.login_forgot_reset_title);

        EditText etOtp = new EditText(this);
        etOtp.setHint(R.string.login_otp_hint);
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);

        EditText etNewPassword = new EditText(this);
        etNewPassword.setHint(R.string.login_new_password_hint);
        etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout container = buildDialogContainer();
        container.addView(etOtp);
        container.addView(etNewPassword);
        builder.setView(container);
        builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.dismiss());
        builder.setPositiveButton(R.string.login_forgot_reset_action, null);

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String otp = etOtp.getText() != null ? etOtp.getText().toString().trim() : "";
            String newPassword = normalizePassword(etNewPassword.getText());

            if (!otp.matches("^\\d{7}$")) {
                etOtp.setError(getString(R.string.login_error_otp_invalid));
                return;
            }
            if (newPassword.length() < 6) {
                etNewPassword.setError(getString(R.string.login_error_password_short));
                return;
            }
            requestForgotPasswordReset(email, otp, newPassword, dialog);
        }));
        dialog.show();
    }

    private void requestForgotPasswordReset(String email, String otp, String newPassword, AlertDialog dialog) {
        observeResultOnce(viewModel.resetForgotPassword(email, otp, newPassword), result -> {
            if (result.status == AuthRepository.Result.Status.SUCCESS) {
                dialog.dismiss();
                Snackbar.make(binding.getRoot(), R.string.login_forgot_reset_success, Snackbar.LENGTH_LONG).show();
                return;
            }
            renderErrorCard(result.error);
        });
    }

    private LinearLayout buildDialogContainer() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int horizontal = dpToPx(20);
        int vertical = dpToPx(8);
        container.setPadding(horizontal, vertical, horizontal, vertical);
        return container;
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private <T> void observeResultOnce(
            LiveData<AuthRepository.Result<T>> source,
            @NonNull ResultHandler<T> handler) {
        Observer<AuthRepository.Result<T>> observer = new Observer<>() {
            @Override
            public void onChanged(AuthRepository.Result<T> result) {
                if (result == null || result.status == AuthRepository.Result.Status.LOADING) {
                    return;
                }
                source.removeObserver(this);
                handler.handle(result);
            }
        };
        source.observe(this, observer);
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

        if (v.getId() == R.id.etFullName
                || v.getId() == R.id.etEmail
                || v.getId() == R.id.etPassword) {
            attemptAuthentication();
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
        binding.tilFullName.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
    }

    private AuthViewModel.ScreenMode getCurrentMode() {
        AuthViewModel.ScreenMode mode = viewModel.getScreenMode().getValue();
        return mode != null ? mode : AuthViewModel.ScreenMode.LOGIN;
    }

    private String normalizeName(@Nullable Editable editable) {
        return editable != null ? editable.toString().trim() : "";
    }

    private String normalizeEmail(@Nullable Editable editable) {
        String value = editable != null ? editable.toString().trim() : "";
        return value.toLowerCase(Locale.US);
    }

    private String normalizePassword(@Nullable Editable editable) {
        return editable != null ? editable.toString().trim() : "";
    }

    private boolean isValidEmail(String email) {
        return !TextUtils.isEmpty(email) && android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches();
    }

    private void navigateToHome() {
        binding.getRoot().performHapticFeedback(HapticFeedbackConstants.CONFIRM);

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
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
            // Ignore animation failures to keep auth flow functional.
        }
    }

    private interface ResultHandler<T> {
        void handle(AuthRepository.Result<T> result);
    }
}
