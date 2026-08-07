package com.example.abdul.bank.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * Creates databases exactly as released SQLiteOpenHelper versions did, then
 * opens them with Room. These tests guard against accidental row loss or a
 * schema mismatch during upgrades from an already-installed APK.
 */
@RunWith(AndroidJUnit4.class)
public class WalletDatabaseMigrationTest {
    private static final String TEST_DATABASE = "wallet-room-migration-test.db";

    private Context context;
    private WalletDatabase roomDatabase;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(TEST_DATABASE);
    }

    @After
    public void tearDown() {
        if (roomDatabase != null) {
            roomDatabase.close();
        }
        context.deleteDatabase(TEST_DATABASE);
    }

    @Test
    public void opensReleasedVersion2DatabaseWithoutChangingItsData() {
        SQLiteDatabase legacyDatabase = createLegacyVersion2Database();
        insertLegacyRow(legacyDatabase, 41L, "08-Aug-2026-02:30 PM",
                1_775_650_200_000L, -725L, "Existing installed entry");
        legacyDatabase.close();

        roomDatabase = WalletDatabase.build(context, TEST_DATABASE);

        assertEquals(1, roomDatabase.walletDao().count());
        WalletEntity entry = roomDatabase.walletDao().getById(41L);
        assertNotNull(entry);
        assertEquals(Long.valueOf(41L), entry.id);
        assertEquals("08-Aug-2026-02:30 PM", entry.date);
        assertEquals(Long.valueOf(1_775_650_200_000L), entry.dateLong);
        assertEquals(Long.valueOf(-725L), entry.amount);
        assertEquals("Existing installed entry", entry.details);

        try (Cursor cursor = roomDatabase.query(
                "SELECT COUNT(*) FROM room_master_table", null)) {
            assertTrue(cursor.moveToFirst());
            assertEquals(1, cursor.getInt(0));
        }
    }

    @Test
    public void migratesVersion1ByAddingDateLongAndPreservingIdAndValues() throws Exception {
        String legacyDate = "08-Aug-2026-02:30 PM";
        SQLiteDatabase legacyDatabase = createLegacyVersion1Database();
        insertLegacyRow(legacyDatabase, 17L, legacyDate, null, 500L, "Old version entry");
        legacyDatabase.close();

        roomDatabase = WalletDatabase.build(context, TEST_DATABASE);

        assertEquals(1, roomDatabase.walletDao().count());
        WalletEntity entry = roomDatabase.walletDao().getById(17L);
        assertNotNull(entry);
        assertEquals(Long.valueOf(17L), entry.id);
        assertEquals(legacyDate, entry.date);
        assertEquals(Long.valueOf(500L), entry.amount);
        assertEquals("Old version entry", entry.details);
        assertNotNull(entry.dateLong);

        long expected = new SimpleDateFormat(
                "dd-MMM-yyyy-hh:mm a", Locale.getDefault()).parse(legacyDate).getTime();
        assertEquals(expected, entry.dateLong.longValue());
    }

    @Test
    public void malformedVersion1DateNeverCausesTheRowToBeDeleted() {
        SQLiteDatabase legacyDatabase = createLegacyVersion1Database();
        insertLegacyRow(legacyDatabase, 9L, "unparseable date", null, 99L,
                "Must survive migration");
        legacyDatabase.close();

        roomDatabase = WalletDatabase.build(context, TEST_DATABASE);

        assertEquals(1, roomDatabase.walletDao().count());
        WalletEntity entry = roomDatabase.walletDao().getById(9L);
        assertNotNull(entry);
        assertEquals(Long.valueOf(9L), entry.id);
        assertEquals(Long.valueOf(99L), entry.amount);
        assertEquals("Must survive migration", entry.details);
        assertNull(entry.dateLong);
    }

    private SQLiteDatabase createLegacyVersion1Database() {
        SQLiteDatabase database = openEmptyDatabase();
        database.execSQL("CREATE TABLE Wallet ("
                + "_id integer primary key autoincrement, "
                + "Date text, Amount integer, Details text)");
        database.setVersion(1);
        return database;
    }

    private SQLiteDatabase createLegacyVersion2Database() {
        SQLiteDatabase database = openEmptyDatabase();
        database.execSQL("CREATE TABLE Wallet ("
                + "_id integer primary key autoincrement, "
                + "Date text, DateLong integer, Amount integer, Details text)");
        database.setVersion(2);
        return database;
    }

    private SQLiteDatabase openEmptyDatabase() {
        return SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath(TEST_DATABASE), null);
    }

    private static void insertLegacyRow(SQLiteDatabase database, long id, String date,
                                        Long dateLong, long amount, String details) {
        ContentValues values = new ContentValues();
        values.put("_id", id);
        values.put("Date", date);
        if (dateLong != null) {
            values.put("DateLong", dateLong);
        }
        values.put("Amount", amount);
        values.put("Details", details);
        assertEquals(id, database.insertOrThrow("Wallet", null, values));
    }
}
