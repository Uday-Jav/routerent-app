package com.sharerent.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BookingDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<CachedBooking> bookings);

    @Query("SELECT * FROM cached_bookings ORDER BY cachedAt DESC")
    LiveData<List<CachedBooking>> getAllBookings();

    @Query("SELECT * FROM cached_bookings WHERE id = :id")
    CachedBooking getBookingById(String id);

    @Query("DELETE FROM cached_bookings")
    void clearAll();
}
