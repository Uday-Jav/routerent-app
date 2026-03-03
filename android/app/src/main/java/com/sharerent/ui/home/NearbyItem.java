package com.sharerent.ui.home;

import com.sharerent.data.model.Item;

/**
 * NearbyItem — wraps an Item model for the home feed.
 * Previously was just a bare id field; now carries full Item data
 * for rich card rendering with trust indicators.
 */
public class NearbyItem {
    public String id;
    public Item item; // Full item model from API

    public NearbyItem() {
    }

    public NearbyItem(Item item) {
        this.item = item;
        this.id = item != null ? item.id : null;
    }

    // Convenience accessors
    public String getTitle() {
        return item != null ? item.title : "Untitled";
    }

    public String getPrice() {
        return item != null ? "₹" + (int) item.pricePerDay + "/day" : "";
    }

    public String getOwnerName() {
        return (item != null && item.owner != null) ? item.owner.fullName : "Student";
    }

    public double getRating() {
        return item != null ? item.rating : 0;
    }

    public boolean isOwnerVerified() {
        return item != null && item.owner != null && "VERIFIED".equals(item.owner.kycStatus);
    }

    public String getFirstPhotoUrl() {
        return item != null ? item.getFirstPhoto() : null;
    }

    public String getCategory() {
        return item != null ? item.category : "";
    }

    public String getDistance() {
        // API could return distance, for now show location
        return item != null && item.locationAddress != null
                ? item.locationAddress.split(",")[0]
                : "Nearby";
    }
}
