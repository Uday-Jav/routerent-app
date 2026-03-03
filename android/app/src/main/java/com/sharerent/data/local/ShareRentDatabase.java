package com.sharerent.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

/**
 * Room Database for offline caching.
 * All data is cached locally for offline browsing and sync.
 */
@Database(entities = {
        CachedItem.class,
        CachedBooking.class,
        ItemEntity.class
}, version = 1, exportSchema = false)
public abstract class ShareRentDatabase extends RoomDatabase {

    private static volatile ShareRentDatabase INSTANCE;

    public abstract ItemDao itemDao();

    public abstract BookingDao bookingDao();

    public static ShareRentDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (ShareRentDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            ShareRentDatabase.class,
                            "sharerent_cache.db")
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
