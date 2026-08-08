package com.example.abdul.bank;

import android.content.Context;
import android.database.Cursor;
import android.widget.EditText;

import androidx.sqlite.db.SimpleSQLiteQuery;

import com.example.abdul.bank.common.constants.Constants;
import com.example.abdul.bank.data.WalletDao;
import com.example.abdul.bank.data.WalletDatabase;
import com.example.abdul.bank.data.WalletEntity;
import com.example.abdul.bank.modelscore.WalletCore;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Compatibility facade around Room.
 * Keeping this API stable limits the Room conversion to the persistence layer;
 * existing activities, cursor adapters, import and export code continue to use
 * the same methods as before.
 */
public class DBHelper {
    public static final String[] SELECTED_COLUMNS = new String[]{"_id", "DateLong", "Amount", "Details"};

    private final WalletDao walletDao;

    public DBHelper(Context context) {
        walletDao = WalletDatabase.getInstance(context).walletDao();
    }

    boolean insertOne(String date, long dateLong, String amount, String details) {
        WalletEntity entry = new WalletEntity();
        entry.date = date;
        entry.dateLong = dateLong;
        entry.amount = Long.parseLong(amount);
        entry.details = details;
        return walletDao.insert(entry) != -1L;
    }

    boolean updateOne(String id, String date, long dateLong, String amount, String details) {
        return walletDao.update(
                Long.parseLong(id),
                date,
                dateLong,
                Long.parseLong(amount),
                details) > 0;
    }

    void insertMany(List<WalletCore> walletCoreList) {
        List<WalletEntity> entries = new ArrayList<>(walletCoreList.size());
        for (WalletCore walletCore : walletCoreList) {
            WalletEntity entry = new WalletEntity();
            // Deliberately do not copy _id. Imported entries receive new IDs,
            // preserving the app's existing "add to current data" behavior.
            entry.date = walletCore.dateString;
            entry.dateLong = walletCore.dateLong;
            entry.amount = walletCore.amount;
            entry.details = walletCore.details;
            entries.add(entry);
        }
        if (!entries.isEmpty()) {
            walletDao.insertAll(entries);
        }
    }

    public WalletCore getOneById(String id) {
        WalletEntity entry = walletDao.getById(Long.parseLong(id));
        if (entry == null) {
            return null;
        }

        WalletCore walletCore = new WalletCore();
        walletCore.id = entry.id == null ? 0L : entry.id;
        walletCore.dateString = entry.date;
        walletCore.dateLong = entry.dateLong == null ? 0L : entry.dateLong;
        walletCore.amount = entry.amount == null ? 0L : entry.amount;
        walletCore.details = entry.details;
        return walletCore;
    }

    public Cursor searchInDescOrder(EditText editTextSearchTerm, String searchType,
                                    String orderType, Calendar startDateMillis,
                                    Calendar endDateMillis) {
        QuerySpec query = generateFilterQuery(
                editTextSearchTerm,
                searchType,
                orderType,
                startDateMillis,
                endDateMillis,
                false);
        Cursor cursor = walletDao.query(new SimpleSQLiteQuery(query.sql, query.arguments));
        cursor.moveToFirst();
        return cursor;
    }

    public long getTotalAmount(EditText editTextSearchTerm, String searchType,
                               Calendar startDateMillis, Calendar endDateMillis) {
        QuerySpec query = generateFilterQuery(
                editTextSearchTerm,
                searchType,
                null,
                startDateMillis,
                endDateMillis,
                true);
        try (Cursor cursor = walletDao.query(new SimpleSQLiteQuery(query.sql, query.arguments))) {
            return cursor.moveToFirst() && !cursor.isNull(0) ? cursor.getLong(0) : 0L;
        }
    }

    public int getEntryCount() {
        return walletDao.count();
    }

    public String getAllSerialized() throws JSONException {
        JSONArray jsonArray = new JSONArray();
        for (WalletEntity entry : walletDao.getAllForExport()) {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("_id", entry.id == null ? JSONObject.NULL : entry.id);
            jsonObject.put("date_string", entry.date == null ? JSONObject.NULL : entry.date);
            jsonObject.put("date_long", entry.dateLong == null ? JSONObject.NULL : entry.dateLong);
            jsonObject.put("amount", entry.amount == null ? JSONObject.NULL : entry.amount);
            jsonObject.put("details", entry.details == null ? JSONObject.NULL : entry.details);
            jsonArray.put(jsonObject);
        }
        return jsonArray.toString();
    }

    public void deleteOneById(String autoIncrementId) {
        walletDao.deleteById(Long.parseLong(autoIncrementId));
    }

    public void deleteAllEntriesFromWallet() {
        walletDao.deleteAll();
    }

    /**
     * Room owns one process-wide database instance, so activity lifecycle calls
     * must not close it. Retained for source compatibility with existing code.
     */
    public void close() {
        // No-op by design.
    }

    private static QuerySpec generateFilterQuery(EditText editTextSearchTerm,
                                                 String searchType,
                                                 String orderType,
                                                 Calendar startDate,
                                                 Calendar endDate,
                                                 boolean isSumQuery) {
        if (searchType == null) {
            searchType = Constants.SearchTypes.ExactMatch;
        }

        String searchText = editTextSearchTerm.getText().toString().trim();
        String[] terms = searchText.isEmpty() ? new String[]{""} : searchText.split("\\s+");
        List<String> matches = new ArrayList<>();
        List<Object> arguments = new ArrayList<>();

        switch (searchType) {
            case Constants.SearchTypes.KeywordsAny:
                addDetailsMatches(matches, arguments, terms);
                break;
            case Constants.SearchTypes.KeywordsIncludeAll:
                for (String term : terms) {
                    matches.add("Details LIKE ?");
                    arguments.add("%" + term + "%");
                }
                break;
            case Constants.SearchTypes.SearchAmountAndKeywordsAny:
                for (String term : terms) {
                    matches.add("Amount LIKE ?");
                    arguments.add("%" + term + "%");
                    matches.add("Details LIKE ?");
                    arguments.add("%" + term + "%");
                }
                break;
            case Constants.SearchTypes.MatchAmount:
                matches.add("Amount LIKE ?");
                arguments.add("%" + searchText + "%");
                break;
            case Constants.SearchTypes.ExactMatch:
            default:
                matches.add("Details LIKE ?");
                arguments.add("%" + searchText + "%");
                break;
        }

        String separator = Constants.SearchTypes.KeywordsIncludeAll.equals(searchType) ? " AND " : " OR ";
        String whereClause = join(separator, matches);

        // A plain numeric search is useful even when the selected mode is a
        // details mode. Reuse the app's existing "amount contains" behavior,
        // so searching 123 finds both 123 and -123.
        Long numericSearch = parseLongOrNull(searchText);
        boolean alreadySearchesAmount = Constants.SearchTypes.MatchAmount.equals(searchType)
                || Constants.SearchTypes.SearchAmountAndKeywordsAny.equals(searchType);
        if (numericSearch != null && !alreadySearchesAmount) {
            whereClause = "(" + whereClause + ") OR Amount LIKE ?";
            // Normalize valid forms such as +123 or 00123 to the way SQLite
            // represents the stored INTEGER value.
            arguments.add("%" + numericSearch + "%");
        }

        arguments.add(startDate.getTimeInMillis());
        arguments.add(endDate.getTimeInMillis());

        String select = isSumQuery
                ? "SELECT SUM(Amount) AS Total"
                : "SELECT _id, DateLong, Amount, Details";
        String order = isSumQuery ? "" : getOrderClause(orderType);
        String sql = select + " FROM Wallet WHERE (" + whereClause
                + ") AND DateLong >= ? AND DateLong <= ?" + order;

        return new QuerySpec(sql, arguments.toArray());
    }

    private static Long parseLongOrNull(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String getOrderClause(String orderByType) {
        if (Constants.OrderByTypes.DateOldest.equals(orderByType)) {
            return " ORDER BY DateLong ASC, _id ASC";
        }
        if (Constants.OrderByTypes.AmountHighest.equals(orderByType)) {
            return " ORDER BY Amount DESC, DateLong DESC, _id DESC";
        }
        if (Constants.OrderByTypes.AmountLowest.equals(orderByType)) {
            return " ORDER BY Amount ASC, DateLong DESC, _id DESC";
        }
        if (Constants.OrderByTypes.AmountLargestMagnitude.equals(orderByType)) {
            return " ORDER BY ABS(Amount) DESC, DateLong DESC, _id DESC";
        }
        if (Constants.OrderByTypes.AmountSmallestMagnitude.equals(orderByType)) {
            return " ORDER BY ABS(Amount) ASC, DateLong DESC, _id DESC";
        }
        return " ORDER BY DateLong DESC, _id DESC";
    }

    private static void addDetailsMatches(List<String> matches, List<Object> arguments,
                                          String[] terms) {
        for (String term : terms) {
            matches.add("Details LIKE ?");
            arguments.add("%" + term + "%");
        }
    }

    private static String join(String separator, List<String> values) {
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                result.append(separator);
            }
            result.append(values.get(index));
        }
        return result.toString();
    }

    private static final class QuerySpec {
        final String sql;
        final Object[] arguments;

        QuerySpec(String sql, Object[] arguments) {
            this.sql = sql;
            this.arguments = arguments;
        }
    }
}
