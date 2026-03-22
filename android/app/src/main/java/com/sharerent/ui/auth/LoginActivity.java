package com.sharerent.ui.auth;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.sharerent.R;
import com.sharerent.databinding.ActivityLoginBinding;
import com.sharerent.ui.main.MainActivity;

import java.util.Locale;

/**
 * Login screen — email + password authentication.
 * OTP login has been temporarily disabled via backend feature flag.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        setupInputListeners();
        setupClickListeners();
        observeViewModel();

        renderLoading(Boolean.TRUE.equals(viewModel.getLoading().getValue()));
    }

    private void setupInputListeners() {
        binding.etEmail.addTextChangedListener(simpleWatcher(() -> {
            binding.tilEmail.setError(null);
            viewModel.clearError();
        }));

        binding.etPassword.addTextChangedListener(simpleWatcher(() -> {
            binding.tilPassword.setError(null);
            viewModel.clearError();
        }));

        binding.etEmail.setOnEditorActionListener((v, actionId, event) -> {
            if (isSubmitAction(actionId, event)) {
                binding.etPassword.requestFocus();
                return true;
            }
            return false;
        });

        binding.etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (isSubmitAction(actionId, event)) {
                attemptLogin();
                return true;
            }
            return false;
        });
    }

    private void setupClickListeners() {
        binding.btnPrimary.setOnClickListener(v -> attemptLogin());

        if (binding.btnRetryError != null) {
            binding.btnRetryError.setOnClickListener(v -> {
                viewModel.clearError();
                attemptLogin();
            });
        }
    }

    private void observeViewModel() {
        viewModel.getLoading().observe(this, this::renderLoading);
        viewModel.getErrorMessage().observe(this, this::renderErrorCard);

        viewModel.getLoginComplete().observe(this, complete -> {
            if (Boolean.TRUE.equals(complete)) {
                navigateToHome();
            }
        });
    }

    private void attemptLogin() {
        clearFieldErrors();
        viewModel.clearError();

        String email = getText(binding.etEmail);
        String password = getText(binding.etPassword);

        if (TextUtils.isEmpty(email)) {
            binding.tilEmail.setError("Enter your email address");
            triggerErrorAnimation(binding.tilEmail);
            return;
        }
        if (!isValidEmail(email)) {
            binding.tilEmail.setError("Enter a valid email address");
            triggerErrorAnimation(binding.tilEmail);
            return;
        }
        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError("Enter your password");
            triggerErrorAnimation(binding.tilPassword);
            return;
        }
        if (password.length() < 6) {
            binding.tilPassword.setError("Password must be at least 6 characters");
            triggerErrorAnimation(binding.tilPassword);
            return;
        }

        hideKeyboard();
        viewModel.loginWithEmail(email, password);
    }

    private void renderLoading(@Nullable Boolean loadingValue) {
        TransitionManager.beginDelayedTransition(binding.getRoot(), new AutoTransition());
        boolean loading = Boolean.TRUE.equals(loadingValue);
        binding.loadingOverlay.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnPrimary.setEnabled(!loading);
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
        if (lower.contains("password") || lower.contains("credential") || lower.contains("invalid")) {
            return R.string.login_error_title_generic;
        }
        return R.string.login_error_title_generic;
    }

    private boolean isSubmitAction(int actionId, KeyEvent event) {
        boolean isAction = actionId == EditorInfo.IME_ACTION_DONE
                || actionId == EditorInfo.IME_ACTION_GO
                || actionId == EditorInfo.IME_ACTION_NEXT;
        boolean isEnter = event != null
                && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
        return isAction || isEnter;
    }

    private void navigateToHome() {
        binding.getRoot().performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void clearFieldErrors() {
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
    }

    private String getText(TextView view) {
        return view.getText() != null ? view.getText().toString().trim() : "";
    }

    private boolean isValidEmail(String email) {
        return email != null && android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches();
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
}
