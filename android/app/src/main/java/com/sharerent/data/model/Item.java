package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class Item {
    @SerializedName("id")
    public String id;
    @SerializedName("title")
    public String title;
    @SerializedName("description")
    public String description;
    @SerializedName("category")
    public String category;
    @SerializedName("pricePerDay")
    public double pricePerDay;
    @SerializedName("depositAmount")
    public double depositAmount;
    @SerializedName("status")
    public String status;
    @SerializedName("locationAddress")
    public String locationAddress;
    @SerializedName("locationLat")
    public double locationLat;
    @SerializedName("locationLng")
    public double locationLng;
    @SerializedName("maxDuration")
    public String maxDuration;
    @SerializedName("rating")
    public double rating;
    @SerializedName("ratingCount")
    public int ratingCount;
    @SerializedName("isDynamicPricingEnabled")
    public Boolean isDynamicPricingEnabled;
    @SerializedName("lastRecommendedPrice")
    public Double lastRecommendedPrice;
    @SerializedName("lastPricingMultiplier")
    public Double lastPricingMultiplier;
    @SerializedName("photoUrls")
    public List<String> photoUrls;
    @SerializedName("helmetRequired")
    public boolean helmetRequired;
    @SerializedName("fuelPolicy")
    public String fuelPolicy;
    @SerializedName("conditions")
    public String conditions;
    @SerializedName("owner")
    public OwnerInfo owner;

    public static class OwnerInfo {
        @SerializedName("id")
        public String id;
        @SerializedName("fullName")
        public String fullName;
        @SerializedName("rating")
        public double rating;
        @SerializedName("profilePhotoUrl")
        public String profilePhotoUrl;
        @SerializedName("phone")
        public String phone;
        @SerializedName("kycStatus")
        public String kycStatus;
        @SerializedName("collegeName")
        public String collegeName;
        @SerializedName("studentUid")
        public String studentUid;
    }

    public String getFirstPhoto() {
        return (photoUrls != null && !photoUrls.isEmpty()) ? photoUrls.get(0) : null;
    }
}
