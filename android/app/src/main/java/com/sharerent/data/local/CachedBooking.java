package com.sharerent.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_bookings")
public class CachedBooking {

    @PrimaryKey
    @NonNull
    public String id;

    public String itemId;
    public String itemTitle;
    public String itemPhotoUrl;
    public String startDate;

    // ⭐ ADD THIS
    public long cachedAt;
}