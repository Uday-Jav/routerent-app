package com.sharerent.ui.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.ui.auth.LoginActivity;
import com.sharerent.util.SessionManager;
import com.sharerent.util.ThemeManager;

import java.util.HashMap;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * ProfileFragment — handles user profile display and editing.
 * Features: theme toggle, name/phone/email editing, photo selection,
 * change password via OTP, and logout.
 */
public class ProfileFragment extends Fragment {

    private SwitchMaterial switchTheme;
    private EditText etFullName, etPhone, etEmail;
    private ImageButton btnEditName, btnEditPhone, btnEditEmail;
    private MaterialButton btnSaveProfile;
    private CircleImageView ivAvatar;
    private View fabEditPhoto;
    private TextView btnLogout, tvPrivacyPolicy, tvTermsConditions;
    private TextView tvEmailVerifyStatus, tvAadhaarVerifyStatus;
    private View sectionAdmin, sectionMyItems, sectionChangePassword;

    private String currentPhotoUrl = "";
    private ShareRentApi api;
    private SessionManager session;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMedia = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),
            uri -> {
                if (uri != null) {
                    ivAvatar.setImageURI(uri);
                    currentPhotoUrl = uri.toString();
                    btnSaveProfile.setVisibility(View.VISIBLE);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        ivAvatar = view.findViewById(R.id.ivAvatar);
        fabEditPhoto = view.findViewById(R.id.fabEditPhoto);
        etFullName = view.findViewById(R.id.etFullName);
        btnEditName = view.findViewById(R.id.btnEditName);
        btnSaveProfile = view.findViewById(R.id.btnSaveProfile);

        // New fields
        etPhone = view.findViewById(R.id.etPhone);
        etEmail = view.findViewById(R.id.etEmail);
        btnEditPhone = view.findViewById(R.id.btnEditPhone);
        btnEditEmail = view.findViewById(R.id.btnEditEmail);
        sectionChangePassword = view.findViewById(R.id.sectionChangePassword);

        switchTheme = view.findViewById(R.id.switchTheme);
        btnLogout = view.findViewById(R.id.btnLogout);
        tvPrivacyPolicy = view.findViewById(R.id.tvPrivacyPolicy);
        tvTermsConditions = view.findViewById(R.id.tvTermsConditions);
        tvEmailVerifyStatus = view.findViewById(R.id.tvEmailVerifyStatus);
        tvAadhaarVerifyStatus = view.findViewById(R.id.tvAadhaarVerifyStatus);
        sectionAdmin = view.findViewById(R.id.sectionAdmin);
        sectionMyItems = view.findViewById(R.id.sectionMyItems);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        session = ShareRentApp.getInstance().getSessionManager();
        api = ApiClient.createService(ShareRentApi.class);

        refreshUIFromSession();
        fetchUserProfile();

        // ── Photo Editing ──
        fabEditPhoto.setOnClickListener(v -> {
            pickMedia.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });

        // ── Name Editing ──
        etFullName.setEnabled(false);
        btnEditName.setOnClickListener(v -> {
            etFullName.setEnabled(true);
            etFullName.requestFocus();
            btnSaveProfile.setVisibility(View.VISIBLE);
        });

        // ── Phone Editing ──
        if (btnEditPhone != null) {
            btnEditPhone.setOnClickListener(v -> {
                etPhone.setEnabled(true);
                etPhone.requestFocus();
                btnSaveProfile.setVisibility(View.VISIBLE);
            });
        }

        // ── Email Editing ──
        if (btnEditEmail != null) {
            btnEditEmail.setOnClickListener(v -> {
                etEmail.setEnabled(true);
                etEmail.requestFocus();
                btnSaveProfile.setVisibility(View.VISIBLE);
            });
        }

        // ── Change Password ──
        if (sectionChangePassword != null) {
            sectionChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        }

        // ── Save Changes ──
        btnSaveProfile.setOnClickListener(v -> saveProfileChanges());

        // ── Theme Toggle ──
        switchTheme.setChecked(ThemeManager.isDarkMode());
        switchTheme.setOnCheckedChangeListener((buttonView, isChecked) -> {
            ThemeManager.setDarkMode(isChecked);
        });

        // ── Verification ──
        View sectionVerification = view.findViewById(R.id.sectionVerification);
        if (sectionVerification != null) {
            sectionVerification.setOnClickListener(v -> {
                try {
                    Navigation.findNavController(v).navigate(R.id.action_profile_to_verification);
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "Verification screen not available", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // ── My Items ──
        if (sectionMyItems != null) {
            sectionMyItems.setOnClickListener(v -> {
                try {
                    Navigation.findNavController(v).navigate(R.id.navigation_my_items);
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "My Items screen not available", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // ── Admin Panel ──
        if (sectionAdmin != null) {
            sectionAdmin.setVisibility(session.isAdmin() ? View.VISIBLE : View.GONE);
            sectionAdmin.setOnClickListener(v -> {
                try {
                    Navigation.findNavController(v).navigate(R.id.navigation_admin);
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "Admin Panel not available", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // ── Static Links ──
        tvPrivacyPolicy.setOnClickListener(
                v -> Toast.makeText(requireContext(), "Opening Privacy Policy...", Toast.LENGTH_SHORT).show());
        tvTermsConditions.setOnClickListener(
                v -> Toast.makeText(requireContext(), "Opening Terms & Conditions...", Toast.LENGTH_SHORT).show());

        // ── Logout ──
        btnLogout.setOnClickListener(v -> {
            session.clearSession();
            Intent intent = new Intent(requireActivity(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }

    private void showChangePasswordDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Change Password");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 10);

        final EditText etEmailInput = new EditText(requireContext());
        etEmailInput.setHint("Your Email (for OTP)");
        etEmailInput.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        layout.addView(etEmailInput);

        builder.setView(layout);
        builder.setPositiveButton("Send OTP", (dialog, which) -> {
            String email = etEmailInput.getText().toString().trim();
            if (email.isEmpty() || !email.contains("@")) {
                Toast.makeText(requireContext(), "Enter a valid email", Toast.LENGTH_SHORT).show();
                return;
            }
            sendPasswordOtp(email);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void sendPasswordOtp(String email) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        api.sendPasswordOtp(body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null)
                    return;
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "OTP sent to " + email, Toast.LENGTH_SHORT).show();
                    showVerifyOtpAndNewPasswordDialog(email);
                } else {
                    Toast.makeText(requireContext(), "Failed to send OTP", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() == null)
                    return;
                Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showVerifyOtpAndNewPasswordDialog(String email) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Enter OTP & New Password");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 10);

        final EditText etOtp = new EditText(requireContext());
        etOtp.setHint("Enter 6-digit OTP");
        etOtp.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        layout.addView(etOtp);

        final EditText etNewPassword = new EditText(requireContext());
        etNewPassword.setHint("New Password (min 6 characters)");
        etNewPassword.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etNewPassword);

        builder.setView(layout);
        builder.setPositiveButton("Change Password", (dialog, which) -> {
            String otp = etOtp.getText().toString().trim();
            String newPass = etNewPassword.getText().toString().trim();
            if (otp.length() != 6 || newPass.length() < 6) {
                Toast.makeText(requireContext(), "OTP must be 6 digits, password min 6 chars", Toast.LENGTH_SHORT)
                        .show();
                return;
            }
            changePassword(otp, newPass);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void changePassword(String otp, String newPassword) {
        Map<String, String> body = new HashMap<>();
        body.put("otp", otp);
        body.put("newPassword", newPassword);
        api.changePassword(body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null)
                    return;
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "Password changed successfully!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), "Failed to change password. Check OTP.", Toast.LENGTH_SHORT)
                            .show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (getView() == null)
                    return;
                Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void refreshUIFromSession() {
        etFullName.setText(session.getName() != null ? session.getName() : "Student");
        if (session.getPhoto() != null && !session.getPhoto().isEmpty()) {
            Glide.with(this).load(session.getPhoto()).placeholder(R.drawable.ic_nav_profile).into(ivAvatar);
        }
        updateVerificationBadges();
    }

    private void fetchUserProfile() {
        api.getMyProfile().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null)
                    return;

                Map<String, Object> data = response.body();
                String name = (String) data.get("fullName");
                String photo = (String) data.get("profilePhotoUrl");
                String kyc = (String) data.get("kycStatus");
                String role = (String) data.get("role");
                String phone = (String) data.get("phone");
                String email = (String) data.get("email");

                // Update Session
                session.setName(name);
                session.setPhoto(photo);
                session.setKycStatus(kyc);
                session.setRole(role);

                // Update UI
                etFullName.setText(name);
                if (etPhone != null && phone != null)
                    etPhone.setText(phone);
                if (etEmail != null && email != null)
                    etEmail.setText(email);

                if (photo != null && !photo.isEmpty()) {
                    Glide.with(ProfileFragment.this).load(photo).into(ivAvatar);
                }
                updateVerificationBadges();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
            }
        });
    }

    private void saveProfileChanges() {
        String name = etFullName.getText().toString().trim();
        btnSaveProfile.setEnabled(false);
        btnSaveProfile.setText("Saving...");

        // If photo was changed, upload it first
        if (!currentPhotoUrl.isEmpty() && currentPhotoUrl.startsWith("content://")) {
            uploadPhoto(Uri.parse(currentPhotoUrl), name);
        } else {
            updateProfileFields(name);
        }
    }

    private void uploadPhoto(Uri uri, String name) {
        try {
            java.io.InputStream is = requireContext().getContentResolver().openInputStream(uri);
            byte[] bytes = new byte[is.available()];
            is.read(bytes);
            is.close();

            okhttp3.RequestBody requestFile = okhttp3.RequestBody.create(bytes, okhttp3.MediaType.parse("image/*"));
            okhttp3.MultipartBody.Part body = okhttp3.MultipartBody.Part.createFormData("file", "profile.jpg",
                    requestFile);

            api.uploadProfilePhoto(body).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        String newUrl = response.body().get("url");
                        session.setPhoto(newUrl);
                        currentPhotoUrl = "";
                        updateProfileFields(name);
                    } else {
                        btnSaveProfile.setEnabled(true);
                        btnSaveProfile.setText("Save Changes");
                        Toast.makeText(requireContext(), "Photo upload failed", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    btnSaveProfile.setEnabled(true);
                    btnSaveProfile.setText("Save Changes");
                    Toast.makeText(requireContext(), "Network error during upload", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (java.io.IOException e) {
            btnSaveProfile.setEnabled(true);
            Toast.makeText(requireContext(), "Failed to read image", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateProfileFields(String name) {
        Map<String, String> body = new HashMap<>();
        body.put("fullName", name);

        // Include phone if changed
        if (etPhone != null) {
            String phone = etPhone.getText().toString().trim();
            if (!phone.isEmpty())
                body.put("phone", phone);
        }
        // Include email if changed
        if (etEmail != null) {
            String email = etEmail.getText().toString().trim();
            if (!email.isEmpty())
                body.put("email", email);
        }

        api.updateProfile(body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null)
                    return;
                btnSaveProfile.setEnabled(true);
                btnSaveProfile.setText("Save Changes");

                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "Profile updated!", Toast.LENGTH_SHORT).show();
                    btnSaveProfile.setVisibility(View.GONE);
                    etFullName.setEnabled(false);
                    if (etPhone != null)
                        etPhone.setEnabled(false);
                    if (etEmail != null)
                        etEmail.setEnabled(false);
                    session.setName(name);
                } else {
                    Toast.makeText(requireContext(), "Update failed", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() == null)
                    return;
                btnSaveProfile.setEnabled(true);
                Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateVerificationBadges() {
        if (tvEmailVerifyStatus != null) {
            boolean verified = session.isEmailVerified();
            tvEmailVerifyStatus.setText(verified ? "✓ Verified" : "Verify Now →");
            tvEmailVerifyStatus.setTextColor(
                    getResources().getColor(verified ? R.color.trust_blue : R.color.primary_accent, null));
        }

        if (tvAadhaarVerifyStatus != null) {
            boolean verified = session.isAadhaarVerified();
            tvAadhaarVerifyStatus.setText(verified ? "✓ Verified" : "Verify Now →");
            tvAadhaarVerifyStatus.setTextColor(
                    getResources().getColor(verified ? R.color.trust_blue : R.color.primary_accent, null));
        }
    }
}
