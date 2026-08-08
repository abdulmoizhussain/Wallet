package com.example.abdul.bank;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import com.example.abdul.bank.common.utils.DateUtil;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Date;

public class ExportData {
    private ExportData() {
    }

    public static String createBackupFileName() {
        return "wallet-v" + BuildConfig.VERSION_CODE + "-"
                + DateUtil.formatForFileNameTimeStamp(new Date()) + ".json.txt";
    }

    public static void writeBackup(Context context, Uri destination, DBHelper dbHelper) {
        try {
            ContentResolver contentResolver = context.getContentResolver();
            String serializedData = dbHelper.getAllSerialized();

            try (OutputStream outputStream = contentResolver.openOutputStream(destination, "wt")) {
                if (outputStream == null) {
                    throw new IOException(context.getString(R.string.backup_destination_unavailable));
                }
                try (BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                    writer.write(serializedData);
                }
            }

            AlertMessage.show(
                    context.getString(R.string.backup_saved_title),
                    context.getString(
                            R.string.backup_saved_message,
                            getDisplayName(contentResolver, destination),
                            destination.toString()),
                    context,
                    false);
        } catch (Exception ex) {
            AlertMessage.show(
                    context.getString(R.string.backup_failed_title),
                    messageOrFallback(context, ex, R.string.backup_failed_message),
                    context,
                    false);
        }
    }

    private static String messageOrFallback(Context context, Exception exception, int fallbackId) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? context.getString(fallbackId)
                : message;
    }

    private static String getDisplayName(ContentResolver contentResolver, Uri destination) {
        try (Cursor cursor = contentResolver.query(
                destination,
                new String[]{OpenableColumns.DISPLAY_NAME},
                null,
                null,
                null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int displayNameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (displayNameColumn >= 0 && !cursor.isNull(displayNameColumn)) {
                    String displayName = cursor.getString(displayNameColumn);
                    if (displayName != null && !displayName.trim().isEmpty()) {
                        return displayName;
                    }
                }
            }
        } catch (Exception ignored) {
            // Some document providers do not expose metadata. The URI remains available below.
        }

        String lastPathSegment = destination.getLastPathSegment();
        return lastPathSegment == null || lastPathSegment.trim().isEmpty()
                ? destination.toString()
                : lastPathSegment;
    }
}
