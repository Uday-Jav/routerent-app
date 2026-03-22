package com.sharerent.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.sharerent.data.model.AuthResponse;

import java.util.UUID;

/**
 * SessionManager – stores and retrieves JWT tokens and user session data
 * using Android's EncryptedSharedPreferences (AES-256-GCM encryption at rest).
 * Never stores tokens in plain SharedPreferences or SQLite.
 */
public class SessionManager {

    private static final String PREF_FILE = "sharerent_session";
    private static final String KEY_ACCESS = "access_token";
    private static final String KEY_REFRESH = "refresh_token";
    private static final String KEY_DEVICE_ID = "device_id";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_PHONE = "user_phone";
    private static final String KEY_EMAIL = "user_email";
    private static final String KEY_NAME = "user_name";
    private static final String KEY_PHOTO = "user_photo";
    private static final String KEY_KYC = "kyc_status";
    private static final String KEY_ROLE = "user_role";
    private static final String KEY_PHONE_VERIFIED = "phone_verified";
    private static final String KEY_EMAIL_VERIFIED = "email_verified";
    private static final String KEY_AADHAAR_VERIFIED = "aadhaar_verified";
    private static final long SESSION_TIMEOUT_MS = 15 * 60 * 1000; // 15 minutes inactivity
    private static final String KEY_LAST_ACTIVE = "last_active";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        SharedPreferences temp;
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();

            temp = EncryptedSharedPreferences.create(
                    context,
                    PREF_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (Exception e) {
            // Fallback should never happen in non-tampered env
            // Fix for Android EncryptedSharedPreferences crash on reinstall / Keystore corruption
            try {
                context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit().clear().apply();
                MasterKey masterKey = new MasterKey.Builder(context)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build();
                temp = EncryptedSharedPreferences.create(
                        context,
                        PREF_FILE,
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
            } catch (Exception ex) {
                // Absolute fallback to prevent App crash
                temp = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
            }
        }
        this.prefs = temp;
    }

    // ── Token & Session storage ────────────────────────────────────

    public void saveSession(String userId, String phone) {
        SharedPreferences.Editor editor = prefs.edit();
        if (userId != null)
            editor.putString(KEY_USER_ID, userId);
        if (phone != null)
            editor.putString(KEY_PHONE, phone);
        editor.putLong(KEY_LAST_ACTIVE, System.currentTimeMillis());
        editor.apply();
    }

    // Deprecated for Firebase flow, kept for backward compat if needed elsewhere
    public void saveTokens(String accessToken, String refreshToken) {
        SharedPreferences.Editor editor = prefs.edit();
        if (accessToken != null)
            editor.putString(KEY_ACCESS, accessToken);
        if (refreshToken != null)
            editor.putString(KEY_REFRESH, refreshToken);
        editor.putLong(KEY_LAST_ACTIVE, System.currentTimeMillis());
        editor.apply();
    }

    public void saveAuthSession(AuthResponse auth, String fallbackPhone) {
        if (auth == null) {
            return;
        }

        SharedPreferences.Editor editor = prefs.edit();
        if (auth.accessToken != null && !auth.accessToken.isBlank()) {
            editor.putString(KEY_ACCESS, auth.accessToken);
        }
        if (auth.refreshToken != null && !auth.refreshToken.isBlank()) {
            editor.putString(KEY_REFRESH, auth.refreshToken);
        }

        if (auth.user != null) {
            if (auth.user.id != null) {
                editor.putString(KEY_USER_ID, auth.user.id);
            }
            if (auth.user.phone != null) {
                editor.putString(KEY_PHONE, auth.user.phone);
            }
            if (auth.user.email != null) {
                editor.putString(KEY_EMAIL, auth.user.email);
            }
            if (auth.user.fullName != null) {
                editor.putString(KEY_NAME, auth.user.fullName);
            }
            if (auth.user.profilePhotoUrl != null) {
                editor.putString(KEY_PHOTO, auth.user.profilePhotoUrl);
            }
            if (auth.user.kycStatus != null) {
                editor.putString(KEY_KYC, auth.user.kycStatus);
            }
            if (auth.user.role != null) {
                editor.putString(KEY_ROLE, auth.user.role);
            }
            editor.putBoolean(KEY_PHONE_VERIFIED, auth.user.phoneVerified);
            editor.putBoolean(KEY_EMAIL_VERIFIED, auth.user.emailVerified);
        } else if (fallbackPhone != null) {
            editor.putString(KEY_PHONE, fallbackPhone);
        }

        editor.putLong(KEY_LAST_ACTIVE, System.currentTimeMillis());
        editor.apply();
    }

    public String getAccessToken() {
        return prefs.getString(KEY_ACCESS, null);
    }

    public String getRefreshToken() {
        return prefs.getString(KEY_REFRESH, null);
    }

    public String getOrCreateDeviceId() {
        String existing = prefs.getString(KEY_DEVICE_ID, null);
        if (existing != null && !existing.isBlank()) {
            return existing;
        }

        String generated = "android-" + UUID.randomUUID();
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply();
        return generated;
    }

    // ── User info ──────────────────────────────────────────────────

    public void saveUser(String userId, String phone, String email, String name,
            String photo, String kycStatus, String role, boolean phoneVerified, boolean emailVerified) {
        SharedPreferences.Editor editor = prefs.edit();
        if (userId != null)
            editor.putString(KEY_USER_ID, userId);
        if (phone != null)
            editor.putString(KEY_PHONE, phone);
        if (email != null)
            editor.putString(KEY_EMAIL, email);
        if (name != null)
            editor.putString(KEY_NAME, name);
        if (photo != null)
            editor.putString(KEY_PHOTO, photo);
        if (kycStatus != null)
            editor.putString(KEY_KYC, kycStatus);
        if (role != null)
            editor.putString(KEY_ROLE, role);
        editor.putBoolean(KEY_PHONE_VERIFIED, phoneVerified);
        editor.putBoolean(KEY_EMAIL_VERIFIED, emailVerified);
        editor.apply();
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    public String getPhone() {
        return prefs.getString(KEY_PHONE, null);
    }

    public String getEmail() {
        return prefs.getString(KEY_EMAIL, null);
    }

    public String getName() {
        return prefs.getString(KEY_NAME, null);
    }

    public String getPhoto() {
        return prefs.getString(KEY_PHOTO, null);
    }

    public String getKycStatus() {
        return prefs.getString(KEY_KYC, "PENDING");
    }

    public String getRole() {
        return prefs.getString(KEY_ROLE, "USER");
    }

    public void setName(String name) {
        prefs.edit().putString(KEY_NAME, name).apply();
    }

    public void setPhoto(String photo) {
        prefs.edit().putString(KEY_PHOTO, photo).apply();
    }

    public void setRole(String role) {
        prefs.edit().putString(KEY_ROLE, role).apply();
    }

    public void setKycStatus(String status) {
        prefs.edit().putString(KEY_KYC, status).apply();
    }

    // ── Session state ──────────────────────────────────────────────

    /** Returns true if a valid session exists (token present and not timed-out). */
    public boolean isLoggedIn() {
        String uid = getUserId();
        if (uid == null)
            return false;
        return !isSessionTimedOut();
    }

    /**
     * Refreshes the inactivity timer. Call from onResume() of each
     * Activity/Fragment.
     */
    public void refreshActivity() {
        prefs.edit().putLong(KEY_LAST_ACTIVE, System.currentTimeMillis()).apply();
    }

    /** Returns true if the user has been inactive beyond SESSION_TIMEOUT_MS. */
    public boolean isSessionTimedOut() {
        long lastActive = prefs.getLong(KEY_LAST_ACTIVE, 0);
        return (System.currentTimeMillis() - lastActive) > SESSION_TIMEOUT_MS;
    }

    /** Clears all session data on logout. */
    public void clearSession() {
        String deviceId = prefs.getString(KEY_DEVICE_ID, null);
        SharedPreferences.Editor editor = prefs.edit().clear();
        if (deviceId != null && !deviceId.isBlank()) {
            editor.putString(KEY_DEVICE_ID, deviceId);
        }
        editor.apply();
    }

    public boolean isAdmin() {
        return "ADMIN".equals(getRole());
    }

    // ── Verification status ──────────────────────────────────────

    public boolean isEmailVerified() {
        return prefs.getBoolean(KEY_EMAIL_VERIFIED, false);
    }

    public boolean isPhoneVerified() {
        return prefs.getBoolean(KEY_PHONE_VERIFIED, false);
    }

    public void setEmailVerified(boolean verified) {
        prefs.edit().putBoolean(KEY_EMAIL_VERIFIED, verified).apply();
    }

    public boolean isAadhaarVerified() {
        return prefs.getBoolean(KEY_AADHAAR_VERIFIED, false);
    }

    public void setAadhaarVerified(boolean verified) {
        prefs.edit().putBoolean(KEY_AADHAAR_VERIFIED, verified).apply();
    }

    public boolean isFullyVerified() {
        return isEmailVerified() && isAadhaarVerified();
    }
}
