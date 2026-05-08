package com.sharerent.ui.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.ui.auth.LoginActivity;
import com.sharerent.util.ActivityLauncher;
import com.sharerent.util.MultipartUploadUtil;
import com.sharerent.util.NavigationHelper;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;
import com.sharerent.util.SessionManager;
import com.sharerent.util.ThemeManager;
import com.sharerent.util.UiFeedback;

import java.util.HashMap;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileFragment extends Fragment {

    private SwitchMaterial switchTheme;
    private EditText etFullName;
    private EditText etPhone;
    private EditText etEmail;
    private EditText etAddress;
    private EditText etCollegeName;
    private EditText etStudentUid;
    private ImageButton btnEditName;
    private ImageButton btnEditPhone;
    private ImageButton btnEditEmail;
    private ImageButton btnEditAddress;
    private ImageButton btnEditCollege;
    private ImageButton btnEditUid;
    private MaterialButton btnSaveProfile;
    private CircleImageView ivAvatar;
    private View fabEditPhoto;
    private TextView btnLogout;
    private TextView tvPrivacyPolicy;
    private TextView tvTermsConditions;
    private TextView tvEmailVerifyStatus;
    private TextView tvAadhaarVerifyStatus;
    private TextView tvStatRating;
    private TextView tvStatRentals;
    private TextView tvStatDeliveries;
    private View sectionAdmin;
    private View sectionMyItems;
    private View sectionChangePassword;

    private String currentPhotoUrl = "";
    private boolean profileDirty;
    private boolean suppressDirtyTracking;
    private ShareRentApi api;
    private SessionManager session;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMedia = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),
            uri -> {
                if (uri != null) {
                    ivAvatar.setImageURI(uri);
                    currentPhotoUrl = uri.toString();
                    setProfileDirty(true);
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
        etPhone = view.findViewById(R.id.etPhone);
        etEmail = view.findViewById(R.id.etEmail);
        etAddress = view.findViewById(R.id.etAddress);
        etCollegeName = view.findViewById(R.id.etCollegeName);
        etStudentUid = view.findViewById(R.id.etStudentUid);
        btnEditName = view.findViewById(R.id.btnEditName);
        btnEditPhone = view.findViewById(R.id.btnEditPhone);
        btnEditEmail = view.findViewById(R.id.btnEditEmail);
        btnEditAddress = view.findViewById(R.id.btnEditAddress);
        btnEditCollege = view.findViewById(R.id.btnEditCollege);
        btnEditUid = view.findViewById(R.id.btnEditUid);
        btnSaveProfile = view.findViewById(R.id.btnSaveProfile);
        tvStatRating = view.findViewById(R.id.tvStatRating);
        tvStatRentals = view.findViewById(R.id.tvStatRentals);
        tvStatDeliveries = view.findViewById(R.id.tvStatDeliveries);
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

        disableAllEditableFields();
        attachDirtyWatchers();
        refreshUIFromSession();
        fetchUserProfile();

        fabEditPhoto.setOnClickListener(v -> pickMedia.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));

        btnEditName.setOnClickListener(v -> enableField(etFullName));
        btnEditPhone.setOnClickListener(v -> enableField(etPhone));
        btnEditEmail.setOnClickListener(v -> enableField(etEmail));
        btnEditAddress.setOnClickListener(v -> enableField(etAddress));
        btnEditCollege.setOnClickListener(v -> enableField(etCollegeName));
        btnEditUid.setOnClickListener(v -> enableField(etStudentUid));

        if (sectionChangePassword != null) {
            sectionChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        }

        btnSaveProfile.setOnClickListener(v -> saveProfileChanges());

        switchTheme.setChecked(ThemeManager.isDarkMode());
        switchTheme.setOnCheckedChangeListener((buttonView, isChecked) -> ThemeManager.setDarkMode(isChecked));

        View sectionVerification = view.findViewById(R.id.sectionVerification);
        if (sectionVerification != null) {
            sectionVerification.setOnClickListener(v -> {
                boolean navigated = NavigationHelper.safeNavigate(this, R.id.action_profile_to_verification, null, "Profile verification");
                if (!navigated) {
                    UiFeedback.showMessage(this, view, "We couldn't open verification right now.");
                }
            });
        }

        if (sectionMyItems != null) {
            sectionMyItems.setOnClickListener(v -> {
                boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_my_items, null, "Profile my items");
                if (!navigated) {
                    UiFeedback.showMessage(this, view, "We couldn't open your listings right now.");
                }
            });
        }

        if (sectionAdmin != null) {
            sectionAdmin.setVisibility(session.isAdmin() ? View.VISIBLE : View.GONE);
            sectionAdmin.setOnClickListener(v -> {
                boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_admin, null, "Profile admin");
                if (!navigated) {
                    UiFeedback.showMessage(this, view, "We couldn't open the admin screen right now.");
                }
            });
        }

        tvPrivacyPolicy.setOnClickListener(v -> Toast.makeText(requireContext(), "Opening Privacy Policy...", Toast.LENGTH_SHORT).show());
        tvTermsConditions.setOnClickListener(v -> Toast.makeText(requireContext(), "Opening Terms & Conditions...", Toast.LENGTH_SHORT).show());

        btnLogout.setOnClickListener(v -> {
            session.clearSession();
            Intent intent = new Intent(requireActivity(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            ActivityLauncher.safeStartActivity(this, intent, "Logout -> login", "We couldn't return to login right now.");
        });
    }

    private void attachDirtyWatchers() {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!suppressDirtyTracking) {
                    setProfileDirty(true);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };

        etFullName.addTextChangedListener(watcher);
        etPhone.addTextChangedListener(watcher);
        etEmail.addTextChangedListener(watcher);
        etAddress.addTextChangedListener(watcher);
        etCollegeName.addTextChangedListener(watcher);
        etStudentUid.addTextChangedListener(watcher);
    }

    private void enableField(EditText field) {
        field.setEnabled(true);
        field.requestFocus();
        setProfileDirty(true);
    }

    private void disableAllEditableFields() {
        etFullName.setEnabled(false);
        etPhone.setEnabled(false);
        etEmail.setEnabled(false);
        etAddress.setEnabled(false);
        etCollegeName.setEnabled(false);
        etStudentUid.setEnabled(false);
    }

    private void setProfileDirty(boolean dirty) {
        profileDirty = dirty;
        btnSaveProfile.setEnabled(dirty);
        btnSaveProfile.setAlpha(dirty ? 1f : 0.65f);
        btnSaveProfile.setText("Save Changes");
    }

    private void showChangePasswordDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Change Password");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 10);

        EditText etEmailInput = new EditText(requireContext());
        etEmailInput.setHint("Your account email");
        etEmailInput.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etEmailInput.setText(etEmail.getText());
        layout.addView(etEmailInput);

        builder.setView(layout);
        builder.setPositiveButton("Send OTP", (dialog, which) -> {
            String email = etEmailInput.getText().toString().trim();
            if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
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
        api.sendForgotPasswordOtp(body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "OTP sent to " + email, Toast.LENGTH_SHORT).show();
                    showVerifyOtpAndNewPasswordDialog(email);
                } else {
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() != null) {
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showVerifyOtpAndNewPasswordDialog(String email) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Enter OTP and New Password");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 10);

        EditText etOtp = new EditText(requireContext());
        etOtp.setHint("Enter 7-digit OTP");
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(etOtp);

        EditText etNewPassword = new EditText(requireContext());
        etNewPassword.setHint("New Password (min 6 characters)");
        etNewPassword.setInputType(InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etNewPassword);

        builder.setView(layout);
        builder.setPositiveButton("Change Password", (dialog, which) -> {
            String otp = etOtp.getText().toString().trim();
            String newPass = etNewPassword.getText().toString().trim();
            if (!otp.matches("^\\d{7}$")) {
                Toast.makeText(requireContext(), "OTP must be 7 digits", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPass.length() < 6) {
                Toast.makeText(requireContext(), "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }
            changePassword(email, otp, newPass);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void changePassword(String email, String otp, String newPassword) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("otp", otp);
        body.put("newPassword", newPassword);
        api.resetForgotPassword(body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "Password changed successfully!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() != null) {
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void refreshUIFromSession() {
        suppressDirtyTracking = true;
        etFullName.setText(session.getName() != null ? session.getName() : "Student");
        suppressDirtyTracking = false;
        if (session.getPhoto() != null && !session.getPhoto().isEmpty()) {
            Glide.with(this).load(session.getPhoto()).placeholder(R.drawable.ic_nav_profile).into(ivAvatar);
        }
        updateVerificationBadges();
        setProfileDirty(false);
    }

    private void fetchUserProfile() {
        api.getMyProfile().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) {
                    return;
                }

                Map<String, Object> data = response.body();
                String name = value(data.get("fullName"));
                String photo = value(data.get("profilePhotoUrl"));
                String kyc = value(data.get("kycStatus"));
                String role = value(data.get("role"));
                String phone = value(data.get("phone"));
                String email = value(data.get("email"));
                String address = value(data.get("address"));
                String collegeName = value(data.get("collegeName"));
                String studentUid = value(data.get("studentUid"));

                session.setName(name);
                session.setPhoto(photo);
                session.setKycStatus(kyc);
                session.setRole(role);
                session.setEmailVerified(Boolean.TRUE.equals(data.get("isEmailVerified")));
                session.setAadhaarVerified("VERIFIED".equalsIgnoreCase(kyc));

                suppressDirtyTracking = true;
                etFullName.setText(name);
                etPhone.setText(phone);
                etEmail.setText(email);
                etAddress.setText(address);
                etCollegeName.setText(collegeName);
                etStudentUid.setText(studentUid);
                suppressDirtyTracking = false;

                if (sectionAdmin != null) {
                    sectionAdmin.setVisibility("ADMIN".equalsIgnoreCase(role) ? View.VISIBLE : View.GONE);
                }

                if (!photo.isEmpty()) {
                    Glide.with(ProfileFragment.this).load(photo).into(ivAvatar);
                }
                updateVerificationBadges();
                fetchUserStats();
                setProfileDirty(false);
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (getView() != null && !NetworkErrorUtil.isOffline(t)) {
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void fetchUserStats() {
        api.getMyStats().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) {
                    return;
                }

                Map<String, Object> stats = response.body();
                Object rating = stats.get("rating");
                Object rentals = stats.get("rentalsCompleted");
                Object deliveries = stats.get("deliveriesCompleted");

                tvStatRating.setText(rating != null ? String.valueOf(rating) : "New");
                tvStatRentals.setText(rentals != null ? String.valueOf(rentals) : "0");
                tvStatDeliveries.setText(deliveries != null ? String.valueOf(deliveries) : "0");
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
            }
        });
    }

    private void saveProfileChanges() {
        if (!profileDirty) {
            Toast.makeText(requireContext(), "No changes to save", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
            Toast.makeText(requireContext(), "You're offline. Reconnect before saving your profile.", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = etFullName.getText().toString().trim();
        btnSaveProfile.setEnabled(false);
        btnSaveProfile.setText("Saving...");

        if (!currentPhotoUrl.isEmpty() && currentPhotoUrl.startsWith("content://")) {
            uploadPhoto(Uri.parse(currentPhotoUrl), name);
        } else {
            updateProfileFields(name);
        }
    }

    private void uploadPhoto(Uri uri, String name) {
        okhttp3.MultipartBody.Part body = MultipartUploadUtil.buildFilePart(
                requireContext(),
                "file",
                uri,
                "profile-photo",
                "image/jpeg");
        if (body == null) {
            restoreSaveState();
            Toast.makeText(requireContext(), "Failed to read image", Toast.LENGTH_SHORT).show();
            return;
        }

        api.uploadProfilePhoto(body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    String newUrl = response.body().get("url");
                    session.setPhoto(newUrl);
                    currentPhotoUrl = "";
                    updateProfileFields(name);
                } else {
                    restoreSaveState();
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                restoreSaveState();
                Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateProfileFields(String name) {
        Map<String, String> body = new HashMap<>();
        body.put("fullName", name);
        putIfNotEmpty(body, "phone", etPhone.getText().toString().trim());
        putIfNotEmpty(body, "email", etEmail.getText().toString().trim());
        putIfNotEmpty(body, "address", etAddress.getText().toString().trim());
        putIfNotEmpty(body, "collegeName", etCollegeName.getText().toString().trim());
        putIfNotEmpty(body, "studentUid", etStudentUid.getText().toString().trim());

        api.updateProfile(body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null) {
                    return;
                }

                if (response.isSuccessful()) {
                    session.setName(name);
                    disableAllEditableFields();
                    setProfileDirty(false);
                    Toast.makeText(requireContext(), "Profile updated!", Toast.LENGTH_SHORT).show();
                } else {
                    restoreSaveState();
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() != null) {
                    restoreSaveState();
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void restoreSaveState() {
        btnSaveProfile.setEnabled(true);
        btnSaveProfile.setText("Save Changes");
    }

    private void updateVerificationBadges() {
        boolean emailVerified = session.isEmailVerified();
        tvEmailVerifyStatus.setText(emailVerified ? "Verified" : "Verify Now ->");
        tvEmailVerifyStatus.setTextColor(getResources().getColor(
                emailVerified ? R.color.trust_blue : R.color.primary_accent, null));

        boolean aadhaarVerified = session.isAadhaarVerified();
        tvAadhaarVerifyStatus.setText(aadhaarVerified ? "Verified" : "Verify Now ->");
        tvAadhaarVerifyStatus.setTextColor(getResources().getColor(
                aadhaarVerified ? R.color.trust_blue : R.color.primary_accent, null));
    }

    private void putIfNotEmpty(Map<String, String> body, String key, String value) {
        if (value != null && !value.isEmpty()) {
            body.put(key, value);
        }
    }

    private String value(Object object) {
        return object == null ? "" : object.toString();
    }
}
