package com.sharerent.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class RideClusterResponse {

    @SerializedName("clusterId")
    public String clusterId;

    @SerializedName("clusterVersion")
    public Long clusterVersion;

    @SerializedName("status")
    public String status;

    @SerializedName("clusterScore")
    public Double clusterScore;

    @SerializedName("seatsReserved")
    public Integer seatsReserved;

    @SerializedName("seatCapacity")
    public Integer seatCapacity;

    @SerializedName("departureTime")
    public String departureTime;

    @SerializedName("pickup")
    public StopPoint pickup;

    @SerializedName("drop")
    public StopPoint drop;

    @SerializedName("sharedRoute")
    public SharedRoute sharedRoute;

    @SerializedName("members")
    public List<Member> members;

    public static class StopPoint {
        @SerializedName("lat")
        public Double lat;

        @SerializedName("lng")
        public Double lng;

        @SerializedName("address")
        public String address;
    }

    public static class SharedRoute {
        @SerializedName("distanceM")
        public Integer distanceM;

        @SerializedName("durationS")
        public Integer durationS;

        @SerializedName("summary")
        public String summary;
    }

    public static class Member {
        @SerializedName("tripRequestId")
        public String tripRequestId;

        @SerializedName("requesterId")
        public String requesterId;

        @SerializedName("requesterName")
        public String requesterName;

        @SerializedName("seatsNeeded")
        public Integer seatsNeeded;

        @SerializedName("walkToPickupM")
        public Integer walkToPickupM;

        @SerializedName("walkFromDropM")
        public Integer walkFromDropM;

        @SerializedName("extraTravelS")
        public Integer extraTravelS;

        @SerializedName("memberScore")
        public Double memberScore;
    }
}
