package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class Trip {
    @SerializedName("id")
    public String id;
    @SerializedName("originAddress")
    public String originAddress;
    @SerializedName("destAddress")
    public String destAddress;
    @SerializedName("originLat")
    public double originLat;
    @SerializedName("originLng")
    public double originLng;
    @SerializedName("destLat")
    public double destLat;
    @SerializedName("destLng")
    public double destLng;
    @SerializedName("departureTime")
    public String departureTime;
    @SerializedName("seatsAvailable")
    public int seatsAvailable;
    @SerializedName("pricePerSeat")
    public double pricePerSeat;
    @SerializedName("parcelSpaceKg")
    public double parcelSpaceKg;
    @SerializedName("pricePerKg")
    public double pricePerKg;
    @SerializedName("status")
    public String status;
    @SerializedName("vehicleType")
    public String vehicleType;
    @SerializedName("driver")
    public DriverInfo driver;

    public static class DriverInfo {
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
    }
}
