package com.sharerent.ui.verification;

import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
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

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;

import androidx.navigation.fragment.NavHostFragment;
import com.sharerent.ui.camera.CameraFragment;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Step 1: College email OTP verification.
 * Step 2: Aadhaar image + 2-4 second selfie video upload.
 */
public class VerificationFragment extends Fragment {

    private static final long MAX_VIDEO_SIZE_BYTES = 25L * 1024 * 1024;
    private static final int MIN_VIDEO_SECONDS = 2;
    private static final int MAX_VIDEO_SECONDS = 4;

    private TextInputEditText etEmail;
    private TextInputEditText etOtp;
    private TextInputLayout layoutOtp;
    private MaterialButton btnSendOtp;
    private MaterialButton btnUploadAadhaar;
    private MaterialButton btnCaptureSelfie;
    private MaterialButton btnSubmitKyc;
    private TextView tvAadhaarFile;
    private TextView tvSelfieStatus;
    private TextView tvKycStatus;
    private ImageView ivEmailStatus;
    private ImageView ivAadhaarStatus;
    private LinearLayout layoutKycStatus;

    private Uri aadhaarUri;
    private Uri videoUri;
    private boolean emailOtpSent = false;

    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    private final ActivityResultLauncher<PickVisualMediaRequest> pickAadhaar = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),
            uri -> {
                if (uri != null) {
                    aadhaarUri = uri;
                    tvAadhaarFile.setVisibility(View.VISIBLE);
                    tvAadhaarFile.setText("Aadhaar image selected");
                }
            });

    private final ActivityResultLauncher<PickVisualMediaRequest> pickVideo = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),
            uri -> {
                if (uri != null) {
                    videoUri = uri;
                    tvSelfieStatus.setVisibility(View.VISIBLE);
                    tvSelfieStatus.setText("Selfie video selected");
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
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
        layoutKycStatus = view.findViewById(R.id.layoutKycStatus);

        loadVerificationStatus();

        btnSendOtp.setOnClickListener(v -> handleEmailOtpFlow());

        btnUploadAadhaar.setOnClickListener(v -> pickAadhaar.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));

        btnCaptureSelfie.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString(CameraFragment.KEY_MODE, "video");
            NavHostFragment.findNavController(this).navigate(R.id.navigation_camera, args);
        });

        // Listen for CameraFragment result
        NavHostFragment.findNavController(this).getCurrentBackStackEntry()
                .getSavedStateHandle()
                .getLiveData(CameraFragment.KEY_RESULT_URI)
                .observe(getViewLifecycleOwner(), uriResult -> {
                    if (uriResult != null) {
                        videoUri = Uri.parse((String) uriResult);
                        tvSelfieStatus.setVisibility(View.VISIBLE);
                        tvSelfieStatus.setText("Selfie video captured via CameraX");
                        NavHostFragment.findNavController(this).getCurrentBackStackEntry()
                                .getSavedStateHandle().remove(CameraFragment.KEY_RESULT_URI);
                    }
                });

        btnSubmitKyc.setOnClickListener(v -> submitKyc());
    }

    private void handleEmailOtpFlow() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        if (email.isEmpty() || !email.contains("@")) {
            Toast.makeText(requireContext(), "Enter a valid college email", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!emailOtpSent) {
            btnSendOtp.setEnabled(false);
            btnSendOtp.setText("Sending...");
            api.sendVerificationEmail(Map.of("email", email)).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (getView() == null) {
                        return;
                    }
                    btnSendOtp.setEnabled(true);
                    if (response.isSuccessful()) {
                        emailOtpSent = true;
                        layoutOtp.setVisibility(View.VISIBLE);
                        btnSendOtp.setText("Verify OTP");
                        Toast.makeText(requireContext(), "OTP sent to " + email, Toast.LENGTH_SHORT).show();
                    } else {
                        btnSendOtp.setText("Send OTP");
                        Toast.makeText(requireContext(), extractError(response, "Failed to send OTP"), Toast.LENGTH_LONG)
                                .show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    if (getView() == null) {
                        return;
                    }
                    btnSendOtp.setEnabled(true);
                    btnSendOtp.setText("Send OTP");
                    Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
            return;
        }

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
                if (getView() == null) {
                    return;
                }
                btnSendOtp.setEnabled(true);
                if (response.isSuccessful()) {
                    ShareRentApp.getInstance().getSessionManager().setEmailVerified(true);
                    showEmailVerified();
                    Toast.makeText(requireContext(), "Email verified", Toast.LENGTH_SHORT).show();
                } else {
                    btnSendOtp.setText("Verify OTP");
                    Toast.makeText(requireContext(), extractError(response, "Invalid or expired OTP"), Toast.LENGTH_LONG)
                            .show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (getView() == null) {
                    return;
                }
                btnSendOtp.setEnabled(true);
                btnSendOtp.setText("Verify OTP");
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void submitKyc() {
        if (aadhaarUri == null) {
            Toast.makeText(requireContext(), "Upload Aadhaar image first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (videoUri == null) {
            Toast.makeText(requireContext(), "Select selfie video first", Toast.LENGTH_SHORT).show();
            return;
        }

        long videoBytes = getFileSizeBytes(videoUri);
        if (videoBytes <= 0 || videoBytes > MAX_VIDEO_SIZE_BYTES) {
            Toast.makeText(requireContext(), "Video must be smaller than 25MB", Toast.LENGTH_LONG).show();
            return;
        }

        int durationSec = getVideoDurationSec(videoUri);
        if (durationSec < MIN_VIDEO_SECONDS || durationSec > MAX_VIDEO_SECONDS) {
            Toast.makeText(requireContext(), "Selfie video should be around 3 seconds", Toast.LENGTH_LONG).show();
            return;
        }

        MultipartBody.Part aadhaarPart = buildPart("aadhaarPhoto", aadhaarUri, "aadhaar.jpg", "image/jpeg");
        MultipartBody.Part videoPart = buildPart("videoFile", videoUri, "selfie.mp4", "video/mp4");
        if (aadhaarPart == null || videoPart == null) {
            Toast.makeText(requireContext(), "Could not read selected files", Toast.LENGTH_LONG).show();
            return;
        }

        btnSubmitKyc.setEnabled(false);
        btnSubmitKyc.setText("Submitting...");
        api.submitAadhaarKyc(aadhaarPart, videoPart).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful()) {
                    showKycPending();
                    Toast.makeText(requireContext(), "KYC submitted for review", Toast.LENGTH_SHORT).show();
                } else {
                    btnSubmitKyc.setEnabled(true);
                    btnSubmitKyc.setText("Submit for Verification");
                    Toast.makeText(requireContext(), extractError(response, "KYC submission failed"), Toast.LENGTH_LONG)
                            .show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() == null) {
                    return;
                }
                btnSubmitKyc.setEnabled(true);
                btnSubmitKyc.setText("Submit for Verification");
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadVerificationStatus() {
        SessionManager session = ShareRentApp.getInstance().getSessionManager();
        if (session.isEmailVerified()) {
            showEmailVerified();
        }
        if (session.isAadhaarVerified()) {
            showAadhaarVerified();
        }

        api.getMyProfile().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) {
                    return;
                }

                Map<String, Object> profile = response.body();
                Object emailVerified = profile.get("isEmailVerified");
                if (Boolean.TRUE.equals(emailVerified)) {
                    session.setEmailVerified(true);
                    showEmailVerified();
                }

                Object kycStatus = profile.get("kycStatus");
                if (kycStatus == null) {
                    return;
                }
                switch (kycStatus.toString()) {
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
                    default:
                        break;
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                // Keep cached state.
            }
        });
    }

    private void showEmailVerified() {
        ivEmailStatus.setVisibility(View.VISIBLE);
        btnSendOtp.setEnabled(false);
        btnSendOtp.setText("Verified");
        etEmail.setEnabled(false);
    }

    private void showAadhaarVerified() {
        ivAadhaarStatus.setVisibility(View.VISIBLE);
        btnSubmitKyc.setEnabled(false);
        btnSubmitKyc.setText("Verified");
        btnUploadAadhaar.setEnabled(false);
        btnCaptureSelfie.setEnabled(false);
        layoutKycStatus.setVisibility(View.VISIBLE);
        tvKycStatus.setText("KYC Verified");
        tvKycStatus.setTextColor(requireContext().getColor(R.color.success));
    }

    private void showKycPending() {
        btnSubmitKyc.setEnabled(false);
        btnSubmitKyc.setText("Submitted");
        btnUploadAadhaar.setEnabled(false);
        btnCaptureSelfie.setEnabled(false);
        layoutKycStatus.setVisibility(View.VISIBLE);
        tvKycStatus.setText("Pending Admin Review");
        tvKycStatus.setTextColor(requireContext().getColor(R.color.accent_amber));
    }

    private void showKycRejected() {
        btnSubmitKyc.setEnabled(true);
        btnSubmitKyc.setText("Resubmit for Verification");
        btnUploadAadhaar.setEnabled(true);
        btnCaptureSelfie.setEnabled(true);
        aadhaarUri = null;
        videoUri = null;
        tvAadhaarFile.setVisibility(View.GONE);
        tvSelfieStatus.setVisibility(View.GONE);
        layoutKycStatus.setVisibility(View.VISIBLE);
        tvKycStatus.setText("KYC Rejected. Please resubmit.");
        tvKycStatus.setTextColor(requireContext().getColor(R.color.danger));
    }

    private MultipartBody.Part buildPart(String partName, Uri uri, String fallbackFileName, String fallbackType) {
        try {
            InputStream is = requireContext().getContentResolver().openInputStream(uri);
            if (is == null) {
                return null;
            }

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8 * 1024];
            int read;
            while ((read = is.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            is.close();

            String contentType = requireContext().getContentResolver().getType(uri);
            if (contentType == null || contentType.isEmpty()) {
                contentType = fallbackType;
            }

            RequestBody requestBody = RequestBody.create(
                    buffer.toByteArray(),
                    MediaType.parse(contentType));
            return MultipartBody.Part.createFormData(partName, fallbackFileName, requestBody);
        } catch (Exception e) {
            return null;
        }
    }

    private long getFileSizeBytes(Uri uri) {
        try (InputStream is = requireContext().getContentResolver().openInputStream(uri)) {
            if (is == null) {
                return -1;
            }
            long total = 0;
            byte[] buffer = new byte[8 * 1024];
            int read;
            while ((read = is.read(buffer)) != -1) {
                total += read;
            }
            return total;
        } catch (Exception e) {
            return -1;
        }
    }

    private int getVideoDurationSec(Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(requireContext(), uri);
            String durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (durationMs == null) {
                return -1;
            }
            return (int) Math.round(Long.parseLong(durationMs) / 1000.0);
        } catch (Exception e) {
            return -1;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
    }

    private String extractError(Response<?> response, String fallback) {
        try {
            if (response.errorBody() == null) {
                return fallback;
            }
            return response.errorBody().string();
        } catch (Exception e) {
            return fallback;
        }
    }
}

