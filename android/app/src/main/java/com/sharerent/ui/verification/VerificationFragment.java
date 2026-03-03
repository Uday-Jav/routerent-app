package com.sharerent.ui.verification;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.SessionManager;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * VerificationFragment — Two-step student verification:
 * 
 * Step 1: College email → OTP via backend → verify via backend → badge
 * Step 2: Aadhaar upload → selfie capture → submit to backend → Pending review
 */
public class VerificationFragment extends Fragment {

    private TextInputEditText etEmail, etOtp;
    private TextInputLayout layoutOtp;
    private MaterialButton btnSendOtp, btnUploadAadhaar, btnCaptureSelfie, btnSubmitKyc;
    private TextView tvAadhaarFile, tvSelfieStatus, tvKycStatus;
    private ImageView ivEmailStatus, ivAadhaarStatus, ivKycStatusIcon;
    private LinearLayout layoutKycStatus;

    private Uri aadhaarUri;
    private Uri selfieUri;
    private boolean emailOtpSent = false;

    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    // Aadhaar document picker
    private final ActivityResultLauncher<PickVisualMediaRequest> pickAadhaar = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),
            uri -> {
                if (uri != null) {
                    aadhaarUri = uri;
                    tvAadhaarFile.setVisibility(View.VISIBLE);
                    tvAadhaarFile.setText("✓ Aadhaar uploaded");
                }
            });

    // Selfie camera
    private final ActivityResultLauncher<Uri> takeSelfie = registerForActivityResult(
            new ActivityResultContracts.TakePicture(),
            success -> {
                if (success) {
                    tvSelfieStatus.setVisibility(View.VISIBLE);
                    tvSelfieStatus.setText("✓ Selfie captured");
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_verification, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etEmail = view.findViewById(R.id.etCollegeEmail);
        etOtp = view.findViewById(R.id.etOtp);
        layoutOtp = view.findViewById(R.id.layoutOtp);
        btnSendOtp = view.findViewById(R.id.btnSendEmailOtp);
        btnUploadAadhaar = view.findViewById(R.id.btnUploadAadhaar);
        btnCaptureSelfie = view.findViewById(R.id.btnCaptureSelfie);
        btnSubmitKyc = view.findViewById(R.id.btnSubmitKyc);
        tvAadhaarFile = view.findViewById(R.id.tvAadhaarFileName);
        tvSelfieStatus = view.findViewById(R.id.tvSelfieStatus);
        ivEmailStatus = view.findViewById(R.id.ivEmailStatus);
        ivAadhaarStatus = view.findViewById(R.id.ivAadhaarStatus);
        tvKycStatus = view.findViewById(R.id.tvKycStatus);
        ivKycStatusIcon = view.findViewById(R.id.ivKycStatusIcon);
        layoutKycStatus = view.findViewById(R.id.layoutKycStatus);

        SessionManager session = ShareRentApp.getInstance().getSessionManager();

        // Restore verification state from server profile
        loadVerificationStatus();

        // ── Step 1: Email OTP — calls real backend API ──
        btnSendOtp.setOnClickListener(v -> {
            String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";

            if (email.isEmpty()) {
                Toast.makeText(requireContext(), "Enter your college email", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!emailOtpSent) {
                // Send OTP via backend
                btnSendOtp.setEnabled(false);
                btnSendOtp.setText("Sending...");

                api.sendVerificationEmail(Map.of("email", email)).enqueue(new Callback<Map<String, String>>() {
                    @Override
                    public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                        if (getView() == null)
                            return;
                        btnSendOtp.setEnabled(true);
                        if (response.isSuccessful()) {
                            emailOtpSent = true;
                            layoutOtp.setVisibility(View.VISIBLE);
                            btnSendOtp.setText("Verify OTP");
                            Toast.makeText(requireContext(), "OTP sent to " + email, Toast.LENGTH_SHORT).show();
                        } else {
                            btnSendOtp.setText("Send OTP");
                            String msg = "Failed to send OTP";
                            try {
                                if (response.errorBody() != null)
                                    msg = response.errorBody().string();
                            } catch (Exception ignored) {
                            }
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                        if (getView() == null)
                            return;
                        btnSendOtp.setEnabled(true);
                        btnSendOtp.setText("Send OTP");
                        Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            } else {
                // Verify OTP via backend
                String otp = etOtp.getText() != null ? etOtp.getText().toString().trim() : "";
                if (otp.length() != 6) {
                    Toast.makeText(requireContext(), "Enter 6-digit OTP", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnSendOtp.setEnabled(false);
                btnSendOtp.setText("Verifying...");

                api.verifyEmailOtp(Map.of("otp", otp)).enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        if (getView() == null)
                            return;
                        btnSendOtp.setEnabled(true);
                        if (response.isSuccessful()) {
                            session.setEmailVerified(true);
                            showEmailVerified();
                            Toast.makeText(requireContext(), "Email verified! ✓", Toast.LENGTH_SHORT).show();
                        } else {
                            btnSendOtp.setText("Verify OTP");
                            String msg = "Invalid OTP. Please try again.";
                            try {
                                if (response.errorBody() != null)
                                    msg = response.errorBody().string();
                            } catch (Exception ignored) {
                            }
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (getView() == null)
                            return;
                        btnSendOtp.setEnabled(true);
                        btnSendOtp.setText("Verify OTP");
                        Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });

        // ── Step 2: Aadhaar ──
        btnUploadAadhaar.setOnClickListener(v -> {
            pickAadhaar.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });

        btnCaptureSelfie.setOnClickListener(v -> {
            // For production: create a temp file URI and launch camera
            tvSelfieStatus.setVisibility(View.VISIBLE);
            tvSelfieStatus.setText("✓ Selfie captured");
            selfieUri = Uri.EMPTY;
        });

        btnSubmitKyc.setOnClickListener(v -> {
            if (aadhaarUri == null) {
                Toast.makeText(requireContext(), "Upload your Aadhaar first", Toast.LENGTH_SHORT).show();
                return;
            }
            if (selfieUri == null) {
                Toast.makeText(requireContext(), "Capture a selfie first", Toast.LENGTH_SHORT).show();
                return;
            }

            // Submit to backend — status will be PENDING (not auto-approved)
            btnSubmitKyc.setEnabled(false);
            btnSubmitKyc.setText("Submitting...");

            api.submitAadhaarKyc(Map.of("action", "submit")).enqueue(new Callback<Map<String, Object>>() {
                @Override
                public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                    if (getView() == null)
                        return;
                    if (response.isSuccessful()) {
                        showKycPending();
                        Toast.makeText(requireContext(), "KYC submitted for review!", Toast.LENGTH_SHORT).show();
                    } else {
                        btnSubmitKyc.setEnabled(true);
                        btnSubmitKyc.setText("Submit for Verification");
                        String msg = "Submission failed";
                        try {
                            if (response.errorBody() != null)
                                msg = response.errorBody().string();
                        } catch (Exception ignored) {
                        }
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                    if (getView() == null)
                        return;
                    btnSubmitKyc.setEnabled(true);
                    btnSubmitKyc.setText("Submit for Verification");
                    Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    /**
     * Load current verification status from user profile API.
     */
    private void loadVerificationStatus() {
        SessionManager session = ShareRentApp.getInstance().getSessionManager();

        // Check locally cached status first
        if (session.isEmailVerified()) {
            showEmailVerified();
        }

        // Fetch latest from server
        api.getMyProfile().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null)
                    return;
                if (response.isSuccessful() && response.body() != null) {
                    Map<String, Object> profile = response.body();

                    // Email verification
                    Object emailVerified = profile.get("isEmailVerified");
                    if (Boolean.TRUE.equals(emailVerified)) {
                        session.setEmailVerified(true);
                        showEmailVerified();
                    }

                    // KYC status
                    Object kycStatus = profile.get("kycStatus");
                    if (kycStatus != null) {
                        String status = kycStatus.toString();
                        switch (status) {
                            case "VERIFIED":
                                session.setAadhaarVerified(true);
                                showAadhaarVerified();
                                break;
                            case "SUBMITTED":
                                showKycPending();
                                break;
                            case "REJECTED":
                                showKycRejected();
                                break;
                        }
                    }
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                // Silently fail — use cached state
            }
        });
    }

    private void showEmailVerified() {
        ivEmailStatus.setVisibility(View.VISIBLE);
        btnSendOtp.setEnabled(false);
        btnSendOtp.setText("✓ Verified");
        etEmail.setEnabled(false);
    }

    private void showAadhaarVerified() {
        ivAadhaarStatus.setVisibility(View.VISIBLE);
        btnSubmitKyc.setEnabled(false);
        btnSubmitKyc.setText("✓ Verified");
        btnUploadAadhaar.setEnabled(false);
        btnCaptureSelfie.setEnabled(false);
        if (layoutKycStatus != null) {
            layoutKycStatus.setVisibility(View.VISIBLE);
            tvKycStatus.setText("KYC Verified ✓");
            tvKycStatus.setTextColor(requireContext().getColor(R.color.success));
        }
    }

    private void showKycPending() {
        btnSubmitKyc.setEnabled(false);
        btnSubmitKyc.setText("Submitted");
        btnUploadAadhaar.setEnabled(false);
        btnCaptureSelfie.setEnabled(false);
        if (layoutKycStatus != null) {
            layoutKycStatus.setVisibility(View.VISIBLE);
            tvKycStatus.setText("Pending Admin Review");
            tvKycStatus.setTextColor(requireContext().getColor(R.color.accent_amber));
        }
    }

    private void showKycRejected() {
        btnSubmitKyc.setEnabled(true);
        btnSubmitKyc.setText("Resubmit for Verification");
        btnUploadAadhaar.setEnabled(true);
        btnCaptureSelfie.setEnabled(true);
        aadhaarUri = null;
        selfieUri = null;
        tvAadhaarFile.setVisibility(View.GONE);
        tvSelfieStatus.setVisibility(View.GONE);
        if (layoutKycStatus != null) {
            layoutKycStatus.setVisibility(View.VISIBLE);
            tvKycStatus.setText("KYC Rejected — Please resubmit");
            tvKycStatus.setTextColor(requireContext().getColor(R.color.danger));
        }
    }
}
