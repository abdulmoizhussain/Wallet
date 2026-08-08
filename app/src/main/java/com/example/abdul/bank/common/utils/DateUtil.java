package com.example.abdul.bank.common.utils;

import android.content.Context;

import com.example.abdul.bank.SPManager;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class DateUtil {
    /**
     * Returns time stamp against the provided date instance with format: yyyy-MM-dd-HH.mm.ss. Cannot put colon in the name, as windows file system does not support it.
     *
     * @param date java.util.Date instance
     * @return returns the formatted time in string.
     */
    public static String formatForFileNameTimeStamp(Date date) {
        return formatter("yyyy-MM-dd-HH.mm.ss").format(date);
    }

    /**
     * Formats date from the calendar instance in the format: dd-MMM-yyyy
     *
     * @param calendar The calendar instance.
     * @return Returns the formatted date string.
     */
    public static String formatAsDateMonthYear(Calendar calendar) {
        return formatter("dd-MMM-yyyy").format(new Date(calendar.getTimeInMillis()));
    }

    public static String formatDateTime(Context context, Calendar calendar) {
        return formatDateTime(context, calendar.getTimeInMillis());
    }

    public static String formatDateTime(Context context, long milliseconds) {
        String pattern = new SPManager(context).isUse24HourTime()
                ? "dd-MMM-yyyy HH:mm"
                : "dd-MMM-yyyy hh:mm a";
        return formatter(pattern).format(new Date(milliseconds));
    }

    private static SimpleDateFormat formatter(String pattern) {
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, Locale.US);
        // Resolve the current timezone for every call so a runtime timezone
        // change is reflected without requiring the app process to restart.
        formatter.setTimeZone(TimeZone.getDefault());
        return formatter;
    }
}
