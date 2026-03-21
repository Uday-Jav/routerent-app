package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Android-side AuthResponse model mirroring the backend DTO.
 */
public class AuthResponse {
    @SerializedName("accessToken")
    public String accessToken;
    @SerializedName("refreshToken")
    public String refreshToken;
    @SerializedName("tokenType")
    public String tokenType;
    @SerializedName("accessTokenExpiresIn")
    public long accessTokenExpiresIn;
    @SerializedName("newUser")
    public boolean newUser;
    @SerializedName("user")
    public UserInfo user;

    public static class UserInfo {
        @SerializedName("id")
        public String id;
        @SerializedName("phone")
        public String phone;
        @SerializedName("email")
        public String email;
        @SerializedName("fullName")
        public String fullName;
        @SerializedName("profilePhotoUrl")
        public String profilePhotoUrl;
        @SerializedName("kycStatus")
        public String kycStatus;
        @SerializedName("role")
        public String role;
        @SerializedName("rating")
        public double rating;
        @SerializedName("phoneVerified")
        public boolean phoneVerified;
        @SerializedName("emailVerified")
        public boolean emailVerified;
    }
}
