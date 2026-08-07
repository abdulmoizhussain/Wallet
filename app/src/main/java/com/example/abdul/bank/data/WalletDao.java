package com.example.abdul.bank.data;

import android.database.Cursor;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.RawQuery;
import androidx.sqlite.db.SupportSQLiteQuery;

import java.util.List;

@Dao
public interface WalletDao {
    @Insert
    long insert(WalletEntity entry);

    @Insert
    List<Long> insertAll(List<WalletEntity> entries);

    @Query("UPDATE Wallet SET Date = :date, DateLong = :dateLong, Amount = :amount, Details = :details WHERE _id = :id")
    int update(long id, String date, long dateLong, long amount, String details);

    @Query("SELECT _id, Date, DateLong, Amount, Details FROM Wallet WHERE _id = :id LIMIT 1")
    WalletEntity getById(long id);

    @RawQuery(observedEntities = WalletEntity.class)
    Cursor query(SupportSQLiteQuery query);

    @Query("SELECT COUNT(*) FROM Wallet")
    int count();

    @Query("SELECT _id, Date, DateLong, Amount, Details FROM Wallet ORDER BY _id ASC")
    List<WalletEntity> getAllForExport();

    @Query("DELETE FROM Wallet WHERE _id = :id")
    int deleteById(long id);

    @Query("DELETE FROM Wallet")
    int deleteAll();
}
