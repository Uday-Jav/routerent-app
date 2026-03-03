package com.sharerent.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "items")
public class ItemEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String title;
    public String description;
    public double pricePerDay;
    public String photoUrl;
    public String category;

    public ItemEntity(@NonNull String id, String title, String description, double pricePerDay, String photoUrl,
            String category) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.pricePerDay = pricePerDay;
        this.photoUrl = photoUrl;
        this.category = category;
    }
}
