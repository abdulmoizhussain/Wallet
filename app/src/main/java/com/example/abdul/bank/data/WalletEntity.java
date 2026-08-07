package com.example.abdul.bank.data;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Room representation of the legacy Wallet table.
 *
 * Boxed types are intentional: the original SQLite schema did not declare
 * NOT NULL constraints, so Room must model the columns as nullable to adopt
 * an already-installed version-2 database without rebuilding or deleting it.
 */
@Entity(tableName = "Wallet")
public class WalletEntity {
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "_id")
    public Long id;

    @ColumnInfo(name = "Date")
    public String date;

    @ColumnInfo(name = "DateLong")
    public Long dateLong;

    @ColumnInfo(name = "Amount")
    public Long amount;

    @ColumnInfo(name = "Details")
    public String details;
}
