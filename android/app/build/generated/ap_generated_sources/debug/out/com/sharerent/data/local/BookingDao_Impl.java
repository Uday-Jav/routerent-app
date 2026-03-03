package com.sharerent.data.local;

import android.database.Cursor;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class BookingDao_Impl implements BookingDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<CachedBooking> __insertionAdapterOfCachedBooking;

  private final SharedSQLiteStatement __preparedStmtOfClearAll;

  public BookingDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfCachedBooking = new EntityInsertionAdapter<CachedBooking>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `cached_bookings` (`id`,`itemId`,`itemTitle`,`itemPhotoUrl`,`startDate`,`cachedAt`) VALUES (?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          final CachedBooking entity) {
        if (entity.id == null) {
          statement.bindNull(1);
        } else {
          statement.bindString(1, entity.id);
        }
        if (entity.itemId == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.itemId);
        }
        if (entity.itemTitle == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.itemTitle);
        }
        if (entity.itemPhotoUrl == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.itemPhotoUrl);
        }
        if (entity.startDate == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.startDate);
        }
        statement.bindLong(6, entity.cachedAt);
      }
    };
    this.__preparedStmtOfClearAll = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM cached_bookings";
        return _query;
      }
    };
  }

  @Override
  public void insertAll(final List<CachedBooking> bookings) {
    __db.assertNotSuspendingTransaction();
    __db.beginTransaction();
    try {
      __insertionAdapterOfCachedBooking.insert(bookings);
      __db.setTransactionSuccessful();
    } finally {
      __db.endTransaction();
    }
  }

  @Override
  public void clearAll() {
    __db.assertNotSuspendingTransaction();
    final SupportSQLiteStatement _stmt = __preparedStmtOfClearAll.acquire();
    try {
      __db.beginTransaction();
      try {
        _stmt.executeUpdateDelete();
        __db.setTransactionSuccessful();
      } finally {
        __db.endTransaction();
      }
    } finally {
      __preparedStmtOfClearAll.release(_stmt);
    }
  }

  @Override
  public LiveData<List<CachedBooking>> getAllBookings() {
    final String _sql = "SELECT * FROM cached_bookings ORDER BY cachedAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return __db.getInvalidationTracker().createLiveData(new String[] {"cached_bookings"}, false, new Callable<List<CachedBooking>>() {
      @Override
      @Nullable
      public List<CachedBooking> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfItemId = CursorUtil.getColumnIndexOrThrow(_cursor, "itemId");
          final int _cursorIndexOfItemTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "itemTitle");
          final int _cursorIndexOfItemPhotoUrl = CursorUtil.getColumnIndexOrThrow(_cursor, "itemPhotoUrl");
          final int _cursorIndexOfStartDate = CursorUtil.getColumnIndexOrThrow(_cursor, "startDate");
          final int _cursorIndexOfCachedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "cachedAt");
          final List<CachedBooking> _result = new ArrayList<CachedBooking>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final CachedBooking _item;
            _item = new CachedBooking();
            if (_cursor.isNull(_cursorIndexOfId)) {
              _item.id = null;
            } else {
              _item.id = _cursor.getString(_cursorIndexOfId);
            }
            if (_cursor.isNull(_cursorIndexOfItemId)) {
              _item.itemId = null;
            } else {
              _item.itemId = _cursor.getString(_cursorIndexOfItemId);
            }
            if (_cursor.isNull(_cursorIndexOfItemTitle)) {
              _item.itemTitle = null;
            } else {
              _item.itemTitle = _cursor.getString(_cursorIndexOfItemTitle);
            }
            if (_cursor.isNull(_cursorIndexOfItemPhotoUrl)) {
              _item.itemPhotoUrl = null;
            } else {
              _item.itemPhotoUrl = _cursor.getString(_cursorIndexOfItemPhotoUrl);
            }
            if (_cursor.isNull(_cursorIndexOfStartDate)) {
              _item.startDate = null;
            } else {
              _item.startDate = _cursor.getString(_cursorIndexOfStartDate);
            }
            _item.cachedAt = _cursor.getLong(_cursorIndexOfCachedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public CachedBooking getBookingById(final String id) {
    final String _sql = "SELECT * FROM cached_bookings WHERE id = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    if (id == null) {
      _statement.bindNull(_argIndex);
    } else {
      _statement.bindString(_argIndex, id);
    }
    __db.assertNotSuspendingTransaction();
    final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
    try {
      final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
      final int _cursorIndexOfItemId = CursorUtil.getColumnIndexOrThrow(_cursor, "itemId");
      final int _cursorIndexOfItemTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "itemTitle");
      final int _cursorIndexOfItemPhotoUrl = CursorUtil.getColumnIndexOrThrow(_cursor, "itemPhotoUrl");
      final int _cursorIndexOfStartDate = CursorUtil.getColumnIndexOrThrow(_cursor, "startDate");
      final int _cursorIndexOfCachedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "cachedAt");
      final CachedBooking _result;
      if (_cursor.moveToFirst()) {
        _result = new CachedBooking();
        if (_cursor.isNull(_cursorIndexOfId)) {
          _result.id = null;
        } else {
          _result.id = _cursor.getString(_cursorIndexOfId);
        }
        if (_cursor.isNull(_cursorIndexOfItemId)) {
          _result.itemId = null;
        } else {
          _result.itemId = _cursor.getString(_cursorIndexOfItemId);
        }
        if (_cursor.isNull(_cursorIndexOfItemTitle)) {
          _result.itemTitle = null;
        } else {
          _result.itemTitle = _cursor.getString(_cursorIndexOfItemTitle);
        }
        if (_cursor.isNull(_cursorIndexOfItemPhotoUrl)) {
          _result.itemPhotoUrl = null;
        } else {
          _result.itemPhotoUrl = _cursor.getString(_cursorIndexOfItemPhotoUrl);
        }
        if (_cursor.isNull(_cursorIndexOfStartDate)) {
          _result.startDate = null;
        } else {
          _result.startDate = _cursor.getString(_cursorIndexOfStartDate);
        }
        _result.cachedAt = _cursor.getLong(_cursorIndexOfCachedAt);
      } else {
        _result = null;
      }
      return _result;
    } finally {
      _cursor.close();
      _statement.release();
    }
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
