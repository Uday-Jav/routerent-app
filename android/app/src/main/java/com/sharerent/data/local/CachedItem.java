package com.sharerent.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Cached item for offline browsing. */
@Entity(tableName = "cached_items")
public class CachedItem {

    @PrimaryKey
    @NonNull
    public String id;

    public String title;
    public String description;
    public String category;
    public double pricePerDay;
    public double depositAmount;
    public String status;
    public String locationAddress;
    public double locationLat;
    public double locationLng;
    public double rating;
    public int ratingCount;
    public String firstPhotoUrl; // Only cache first photo
    public String ownerName;
    public double ownerRating;
    public long cachedAt; // Timestamp for cache invalidation
}