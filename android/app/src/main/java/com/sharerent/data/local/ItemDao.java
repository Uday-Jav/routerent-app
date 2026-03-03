package com.sharerent.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ItemDao {

    @Query("SELECT * FROM items")
    LiveData<List<ItemEntity>> getAllItems();

    @Query("SELECT * FROM items WHERE category = :category")
    LiveData<List<ItemEntity>> getItemsByCategory(String category);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<ItemEntity> items);

    @Query("DELETE FROM items")
    void clearAll();
}
