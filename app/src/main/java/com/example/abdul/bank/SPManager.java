package com.example.abdul.bank;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.text.format.DateFormat;

/**
 * android.content.SharedPreferences manager class.
 */
public class SPManager {
    private final SharedPreferences sharedPreferences;
    private final boolean system24HourDefault;

    public SPManager(Context context) {
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        system24HourDefault = DateFormat.is24HourFormat(context);
    }

    public void setStartDate(long startDateLong) {
        sharedPreferences.edit().putLong("START_DATE", startDateLong).apply();
    }

    public long getStartDate() {
        return sharedPreferences.getLong("START_DATE", 0);
    }

    public void setEndDate(long startDateLong) {
        sharedPreferences.edit().putLong("END_DATE", startDateLong).apply();
    }

    public long getEndDate() {
        return sharedPreferences.getLong("END_DATE", 0);
    }

    public void setSearchType(String searchTypeConstant) {
        sharedPreferences.edit().putString("SEARCH_TYPE_CONSTANT", searchTypeConstant).apply();
    }

    public String getSearchType() {
        return sharedPreferences.getString("SEARCH_TYPE_CONSTANT", null);
    }

    public void setOrderType(String orderType) {
        sharedPreferences.edit().putString("ORDER_TYPE", orderType).apply();
    }

    public String getOrderType() {
        return sharedPreferences.getString("ORDER_TYPE", null);
    }

    public void setTotalAmountHidden(boolean hidden) {
        sharedPreferences.edit().putBoolean("TOTAL_AMOUNT_HIDDEN", hidden).apply();
    }

    public boolean isTotalAmountHidden() {
        return sharedPreferences.getBoolean("TOTAL_AMOUNT_HIDDEN", false);
    }

    public void setUse24HourTime(boolean use24HourTime) {
        sharedPreferences.edit().putBoolean("USE_24_HOUR_TIME", use24HourTime).apply();
    }

    public boolean isUse24HourTime() {
        return sharedPreferences.getBoolean("USE_24_HOUR_TIME", system24HourDefault);
    }
}
