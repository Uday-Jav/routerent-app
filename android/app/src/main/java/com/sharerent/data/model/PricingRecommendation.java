package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class PricingRecommendation {

    @SerializedName("recommendedPrice")
    public Double recommendedPrice;

    @SerializedName("basePrice")
    public Double basePrice;

    @SerializedName("pricingMultiplier")
    public Double pricingMultiplier;

    @SerializedName("reasonSummary")
    public String reasonSummary;

    @SerializedName("expiresAt")
    public String expiresAt;
}
