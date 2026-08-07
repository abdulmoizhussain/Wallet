package com.example.abdul.bank.data;

import android.content.Context;
import android.database.Cursor;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

@Database(entities = {WalletEntity.class}, version = WalletDatabase.VERSION, exportSchema = true)
public abstract class WalletDatabase extends RoomDatabase {
    public static final String DATABASE_NAME = "wallet.db";
    public static final int VERSION = 2;

    private static volatile WalletDatabase instance;

    public abstract WalletDao walletDao();

    /**
     * Version 1 had Date, Amount and Details but no DateLong column.
     * Preserve every row and its original _id, then reconstruct DateLong from
     * the historical dd-MMM-yyyy-hh:mm a display value where possible.
     */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE Wallet ADD COLUMN DateLong INTEGER");

            Cursor cursor = database.query("SELECT _id, Date FROM Wallet");
            try {
                int idColumn = cursor.getColumnIndexOrThrow("_id");
                int dateColumn = cursor.getColumnIndexOrThrow("Date");
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idColumn);
                    String legacyDate = cursor.isNull(dateColumn) ? null : cursor.getString(dateColumn);
                    Long dateLong = parseLegacyDate(legacyDate);
                    if (dateLong != null) {
                        database.execSQL(
                                "UPDATE Wallet SET DateLong = ? WHERE _id = ?",
                                new Object[]{dateLong, id});
                    }
                }
            } finally {
                cursor.close();
            }
        }
    };

    public static WalletDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (WalletDatabase.class) {
                if (instance == null) {
                    instance = build(context.getApplicationContext(), DATABASE_NAME);
                }
            }
        }
        return instance;
    }

    /** Visible for migration instrumentation tests. */
    public static WalletDatabase build(Context context, String databaseName) {
        return Room.databaseBuilder(context.getApplicationContext(), WalletDatabase.class, databaseName)
                .addMigrations(MIGRATION_1_2)
                // The existing application performs these small local queries on the UI thread.
                // Preserve that behavior during the Room adoption; it can be made asynchronous separately.
                .allowMainThreadQueries()
                .build();
    }

    private static Long parseLegacyDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        Set<Locale> locales = new LinkedHashSet<>();
        locales.add(Locale.getDefault());
        locales.add(Locale.US);

        for (Locale locale : locales) {
            SimpleDateFormat parser = new SimpleDateFormat("dd-MMM-yyyy-hh:mm a", locale);
            parser.setLenient(false);
            try {
                Date parsed = parser.parse(value.trim());
                if (parsed != null) {
                    return parsed.getTime();
                }
            } catch (ParseException ignored) {
                // Try the next locale. The row itself is never discarded.
            }
        }
        return null;
    }
}
