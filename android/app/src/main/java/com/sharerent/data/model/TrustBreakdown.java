package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class TrustBreakdown {

    @SerializedName("totalScore")
    public Integer totalScore;

    @SerializedName("trustLevel")
    public Integer trustLevel;

    @SerializedName("successfulRentals")
    public Integer successfulRentals;

    @SerializedName("rating")
    public Double rating;

    @SerializedName("rentalLimit")
    public String rentalLimit;
}
