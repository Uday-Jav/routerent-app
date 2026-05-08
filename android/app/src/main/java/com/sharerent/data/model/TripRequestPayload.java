package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

public class TripRequestPayload {

    @SerializedName("originAddress")
    public String originAddress;

    @SerializedName("originLat")
    public Double originLat;

    @SerializedName("originLng")
    public Double originLng;

    @SerializedName("destAddress")
    public String destAddress;

    @SerializedName("destLat")
    public Double destLat;

    @SerializedName("destLng")
    public Double destLng;

    @SerializedName("departureTime")
    public String departureTime;

    @SerializedName("seatsNeeded")
    public Integer seatsNeeded;

    @SerializedName("timeFlexBeforeMin")
    public Integer timeFlexBeforeMin;

    @SerializedName("timeFlexAfterMin")
    public Integer timeFlexAfterMin;
}
