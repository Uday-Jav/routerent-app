package com.sharerent.ui.routeshare;

public class Trip {
    public String id;
    public double originLat;
    public double originLng;
    public Driver driver;

    public static class Driver {
        public String fullName;
    }
}
