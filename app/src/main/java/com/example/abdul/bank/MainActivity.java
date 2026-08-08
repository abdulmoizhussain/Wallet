package com.example.abdul.bank;

import android.Manifest;
import android.app.TimePickerDialog;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.cursoradapter.widget.SimpleCursorAdapter;

import com.example.abdul.bank.common.constants.ActivityRequestCode;
import com.example.abdul.bank.common.constants.Constants;
import com.example.abdul.bank.common.utils.DateUtil;
import com.example.abdul.bank.modelscore.WalletCore;
import com.example.abdul.bank.views.Views;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private final Calendar startDate = Calendar.getInstance(), endDate = Calendar.getInstance();
    private static final DecimalFormat decimalFormat = new DecimalFormat("##,##,##,##,###.##");
    private static final int[] TO_VIEW_IDs = new int[]{R.id.id_field, R.id.date_field, R.id.amount_field, R.id.details_field};
    private EditText editTextSearchTerm;
    private DBHelper dbHelper;
    private SPManager spManager;
    private SimpleCursorAdapter cursorAdapterWalletEntries;
    private Button buttonStartDate, buttonEndDate;
    private ImageButton buttonToggleTotalAmount, buttonOrderEntries;
    private ListView listViewWalletEntries;
    private TextView textViewTotalAmount, textViewResultSummary, textViewSearchMode, textViewEmptyMessage;

    @Override
    protected void onStop() {
        super.onStop();
        dbHelper.close();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        dbHelper.close();
    }

    @Override
    protected void onResume() {
        setTextStartDate();
        setTextEndDate();
        searchForTheTermAndUpdateListView();
        super.onResume();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        /// TODO -
        // Edit feature.
        // Floating button for an entry.
        // Google drive backup if possible.

        dbHelper = new DBHelper(this);
        spManager = new SPManager(this);

        listViewWalletEntries = findViewById(R.id.listViewWalletEntries);
        listViewWalletEntries.setEmptyView(findViewById(R.id.emptyWalletState));
        buttonStartDate = findViewById(R.id.buttonStartDate);
        buttonEndDate = findViewById(R.id.buttonEndDate);
        buttonToggleTotalAmount = findViewById(R.id.buttonToggleTotalAmount);
        buttonOrderEntries = findViewById(R.id.buttonOrderEntries);

        editTextSearchTerm = findViewById(R.id.editTextSearchTerm);
        textViewTotalAmount = findViewById(R.id.textViewTotalAmount);
        textViewResultSummary = findViewById(R.id.textViewResultSummary);
        textViewSearchMode = findViewById(R.id.textViewSearchMode);
        textViewEmptyMessage = findViewById(R.id.textViewEmptyMessage);

        buttonToggleTotalAmount.setOnClickListener(view -> {
            spManager.setTotalAmountHidden(!spManager.isTotalAmountHidden());
            setTotalAmount();
        });

        // min/max values of Calendar.MILLISECOND (check java-doc of Example 4):
        // https://www.programcreek.com/java-api-examples/?class=java.util.Calendar&method=MILLISECOND
        startDate.set(Calendar.HOUR_OF_DAY, 0);
        startDate.set(Calendar.MINUTE, 0);
        startDate.set(Calendar.SECOND, 0);
        startDate.set(Calendar.MILLISECOND, 0);

        endDate.set(Calendar.HOUR_OF_DAY, 23);
        endDate.set(Calendar.MINUTE, 59);
        endDate.set(Calendar.SECOND, 59);
        endDate.set(Calendar.MILLISECOND, 999);

        long startDateLong = spManager.getStartDate();
        if (startDateLong == 0) {
            startDate.add(Calendar.YEAR, -1);
        } else {
            startDate.setTime(new Date(startDateLong));
        }

        long endDateLong = spManager.getEndDate();
        if (endDateLong != 0) {
            endDate.setTime(new Date(endDateLong));
        }

        setTextStartDate();
        setTextEndDate();

        populateListViewItems();

        // Attaching listeners:
        editTextSearchTerm.setOnEditorActionListener(new EditText.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    searchForTheTermAndUpdateListView();
                    shiftFocusFromEditTextAndHideSoftKeyboard();
                    return true;
                }
                return false;
            }
        });

        findViewById(R.id.buttonClearSearchTerm).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editTextSearchTerm.getText().clear();
                searchForTheTermAndUpdateListView();
                shiftFocusFromEditTextAndHideSoftKeyboard();
            }
        });

        findViewById(R.id.buttonSearch).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchForTheTermAndUpdateListView();
                shiftFocusFromEditTextAndHideSoftKeyboard();
            }
        });
        findViewById(R.id.buttonSearchOptions).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Views.showSearchOptionsPopUp(MainActivity.this, new Runnable() {
                    @Override
                    public void run() {
                        updateSearchModeText();
                        searchForTheTermAndUpdateListView();
                    }
                });
            }
        });

        textViewSearchMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                findViewById(R.id.buttonSearchOptions).performClick();
            }
        });

        buttonOrderEntries.setOnClickListener(view ->
                Views.showOrderOptionsPopUp(MainActivity.this, () -> {
                    updateSearchModeText();
                    searchForTheTermAndUpdateListView();
                }));

        updateSearchModeText();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == ActivityRequestCode.IMPORT_FILE && resultCode == RESULT_OK) {
            importDataStep2_ReadFromUri(data);
        } else if (requestCode == ActivityRequestCode.CREATE_EXPORT_FILE && resultCode == RESULT_OK) {
            ExportData.exportData_ToUserSelectedDirectory(this, data, dbHelper);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater menuInflater = getMenuInflater();
        menuInflater.inflate(R.menu.options_menu, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem timeFormatItem = menu.findItem(R.id.option_24_hour_time);
        if (timeFormatItem != null) {
            timeFormatItem.setChecked(spManager.isUse24HourTime());
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int item_id = item.getItemId();

        if (R.id.option_export_data == item_id && PermissionManager.checkWriteStoragePermission(this, ActivityRequestCode.WRITE_STORAGE)) {
            ExportData.exportData_Step1(this, dbHelper);
            return true;
        } else if (R.id.option_import_data == item_id && PermissionManager.checkReadStoragePermission(this, ActivityRequestCode.READ_STORAGE)) {
            importDataStep1_OpenFilePicker();
            return true;
        } else if (R.id.option_delete_all == item_id) {
            askAndDeleteAllWalletEntries();
        } else if (R.id.option_24_hour_time == item_id) {
            boolean use24HourTime = !spManager.isUse24HourTime();
            spManager.setUse24HourTime(use24HourTime);
            item.setChecked(use24HourTime);
            setTextStartDate();
            setTextEndDate();
            searchForTheTermAndUpdateListView();
            return true;
        } else if (R.id.option_about_app == item_id) {
            // something here
            AboutApp.showAsAlertPopUp(this);
        }
        return super.onOptionsItemSelected(item);
    }


    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == ActivityRequestCode.WRITE_STORAGE) {
            ExportData.exportData_Step1(this, dbHelper);
        } else if (requestCode == ActivityRequestCode.READ_STORAGE) {
            importDataStep1_OpenFilePicker();
        } else if (Arrays.asList(permissions).contains(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            AlertMessage.show("Permission Denied!", "Please provide WRITE-storage permission to export data.", this, false);
        } else if (Arrays.asList(permissions).contains(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            AlertMessage.show("Permission Denied!", "Please provide READ-storage permission to import data from backup file.", this, false);
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private void setTextStartDate() {
        buttonStartDate.setText(getString(
                R.string.from_date, DateUtil.formatDateTime(this, startDate)));
    }

    private void setTextEndDate() {
        buttonEndDate.setText(getString(
                R.string.to_date, DateUtil.formatDateTime(this, endDate)));
    }

    public void onClickStartDate(View v) {
        showDateTimePicker(startDate, true);
    }

    public void onClickEndDate(View v) {
        showDateTimePicker(endDate, false);
    }

    private void showDateTimePicker(Calendar target, boolean isStart) {
        Calendar working = (Calendar) target.clone();
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    working.set(Calendar.YEAR, year);
                    working.set(Calendar.MONTH, month);
                    working.set(Calendar.DAY_OF_MONTH, dayOfMonth);

                    TimePickerDialog timePickerDialog = new TimePickerDialog(
                            MainActivity.this,
                            (timeView, hourOfDay, minute) -> {
                                working.set(Calendar.HOUR_OF_DAY, hourOfDay);
                                working.set(Calendar.MINUTE, minute);
                                working.set(Calendar.SECOND, isStart ? 0 : 59);
                                working.set(Calendar.MILLISECOND, isStart ? 0 : 999);
                                target.setTimeInMillis(working.getTimeInMillis());

                                if (isStart) {
                                    spManager.setStartDate(target.getTimeInMillis());
                                    setTextStartDate();
                                } else {
                                    spManager.setEndDate(target.getTimeInMillis());
                                    setTextEndDate();
                                }
                                searchForTheTermAndUpdateListView();
                            },
                            working.get(Calendar.HOUR_OF_DAY),
                            working.get(Calendar.MINUTE),
                            spManager.isUse24HourTime());
                    timePickerDialog.show();
                },
                working.get(Calendar.YEAR),
                working.get(Calendar.MONTH),
                working.get(Calendar.DAY_OF_MONTH));
        datePickerDialog.show();
    }

    public void addOrSubtract(View v) {
        startActivity(new Intent(this, AddOrSubtract.class));
    }

    private static final int columnIndexOfDateLongColumn = 1;
    private static final int columnIndexOfAmountColumn = 2;
    private static final int columnIndexOfDetailsColumn = 3;
    private final SimpleCursorAdapter.ViewBinder viewBinderWalletEntries = new SimpleCursorAdapter.ViewBinder() {
        @Override
        public boolean setViewValue(View view, Cursor cursor, int columnIndex) {
            if (columnIndex == columnIndexOfDateLongColumn) {
                long dateLong = cursor.getLong(columnIndexOfDateLongColumn);
                ((TextView) view).setText(DateUtil.formatDateTime(MainActivity.this, dateLong));
                return true;
            } else if (columnIndex == columnIndexOfAmountColumn) {
                long amount = cursor.getLong(columnIndexOfAmountColumn);
                TextView amountView = (TextView) view;
                amountView.setText(decimalFormat.format(amount));
                int color = amount > 0 ? R.color.amountPositive : amount < 0 ? R.color.amountNegative : R.color.textPrimary;
                amountView.setTextColor(ContextCompat.getColor(MainActivity.this, color));
                return true;
            } else if (columnIndex == columnIndexOfDetailsColumn) {
                String details = cursor.getString(columnIndexOfDetailsColumn);
                ((TextView) view).setText(details == null || details.trim().isEmpty()
                        ? getString(R.string.no_details)
                        : details);
                return true;
            }
            return false;
        }
    };

    private final AdapterView.OnItemLongClickListener onItemLongClickListener = new AdapterView.OnItemLongClickListener() {
        @Override
        public boolean onItemLongClick(AdapterView<?> arg0, View view, int position, long id) {
            String dbId = ((TextView) view.findViewById(R.id.id_field)).getText().toString();
            String date = ((TextView) view.findViewById(R.id.date_field)).getText().toString();
            String amount = ((TextView) view.findViewById(R.id.amount_field)).getText().toString();
            String description = ((TextView) view.findViewById(R.id.details_field)).getText().toString();

            askUserToDeleteThisEntry(dbId, date, amount, description);
            return true;
        }
    };

    private final AdapterView.OnItemClickListener onItemClickListener = new AdapterView.OnItemClickListener() {
        @Override
        public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
            String rowId = ((TextView) view.findViewById(R.id.id_field)).getText().toString();
            String date = ((TextView) view.findViewById(R.id.date_field)).getText().toString();
            String amount = ((TextView) view.findViewById(R.id.amount_field)).getText().toString();
            String description = ((TextView) view.findViewById(R.id.details_field)).getText().toString();

            displayEditOrViewDialogue(rowId, date, amount, description);
        }
    };

    private void populateListViewItems() {
        cursorAdapterWalletEntries = new SimpleCursorAdapter(
                this,
                R.layout.list_view_single_wallet_entry_layout,
                dbHelper.searchInDescOrder(
                        editTextSearchTerm,
                        spManager.getSearchType(),
                        spManager.getOrderType(),
                        startDate,
                        endDate),
                DBHelper.SELECTED_COLUMNS,
                TO_VIEW_IDs,
                0
        );
        cursorAdapterWalletEntries.setViewBinder(viewBinderWalletEntries);

        listViewWalletEntries.setAdapter(cursorAdapterWalletEntries);
        listViewWalletEntries.setLongClickable(true);
        listViewWalletEntries.setClickable(true);
        listViewWalletEntries.setOnItemClickListener(onItemClickListener);
        listViewWalletEntries.setOnItemLongClickListener(onItemLongClickListener);

        setTotalAmount();
    }

    private void searchForTheTermAndUpdateListView() {
        cursorAdapterWalletEntries.changeCursor(dbHelper.searchInDescOrder(
                editTextSearchTerm,
                spManager.getSearchType(),
                spManager.getOrderType(),
                startDate,
                endDate));
        setTotalAmount();
    }

    private void setTotalAmount() {
        long totalAmount = dbHelper.getTotalAmount(editTextSearchTerm, spManager.getSearchType(), startDate, endDate);
        int visibleEntries = cursorAdapterWalletEntries == null ? 0 : cursorAdapterWalletEntries.getCount();

        boolean totalAmountHidden = spManager.isTotalAmountHidden();
        textViewTotalAmount.setText(totalAmountHidden ? "••••" : decimalFormat.format(totalAmount));
        textViewTotalAmount.setContentDescription(totalAmountHidden
                ? getString(R.string.total_amount_hidden)
                : decimalFormat.format(totalAmount));
        int balanceColor = totalAmountHidden
                ? R.color.textPrimary
                : totalAmount > 0
                ? R.color.amountPositive
                : totalAmount < 0 ? R.color.amountNegative : R.color.textPrimary;
        textViewTotalAmount.setTextColor(ContextCompat.getColor(this, balanceColor));
        buttonToggleTotalAmount.setImageResource(totalAmountHidden
                ? R.drawable.ic_visibility_off_24
                : R.drawable.ic_visibility_24);
        buttonToggleTotalAmount.setContentDescription(totalAmountHidden
                ? getString(R.string.show_total_amount)
                : getString(R.string.hide_total_amount));
        textViewResultSummary.setText(getResources().getQuantityString(
                R.plurals.result_summary,
                visibleEntries,
                visibleEntries,
                DateUtil.formatDateTime(this, startDate),
                DateUtil.formatDateTime(this, endDate)));

        textViewEmptyMessage.setText(dbHelper.getEntryCount() == 0
                ? R.string.no_entries_message
                : R.string.no_results_message);
    }

    private void updateSearchModeText() {
        String searchType = spManager.getSearchType();
        int labelId;
        if (Constants.SearchTypes.MatchAmount.equals(searchType)) {
            labelId = R.string.search_mode_amount;
        } else if (Constants.SearchTypes.KeywordsIncludeAll.equals(searchType)) {
            labelId = R.string.search_mode_all_keywords;
        } else if (Constants.SearchTypes.KeywordsAny.equals(searchType)) {
            labelId = R.string.search_mode_any_keyword;
        } else if (Constants.SearchTypes.SearchAmountAndKeywordsAny.equals(searchType)) {
            labelId = R.string.search_mode_amount_or_keyword;
        } else {
            labelId = R.string.search_mode_phrase;
        }
        String orderType = spManager.getOrderType();
        int orderLabelId;
        if (Constants.OrderByTypes.DateOldest.equals(orderType)) {
            orderLabelId = R.string.order_oldest;
        } else if (Constants.OrderByTypes.AmountHighest.equals(orderType)) {
            orderLabelId = R.string.order_amount_highest;
        } else if (Constants.OrderByTypes.AmountLowest.equals(orderType)) {
            orderLabelId = R.string.order_amount_lowest;
        } else if (Constants.OrderByTypes.AmountLargestMagnitude.equals(orderType)) {
            orderLabelId = R.string.order_amount_largest_magnitude;
        } else if (Constants.OrderByTypes.AmountSmallestMagnitude.equals(orderType)) {
            orderLabelId = R.string.order_amount_smallest_magnitude;
        } else {
            orderLabelId = R.string.order_newest;
        }
        String smText = getString(R.string.search_mode, getString(labelId))
                + "\n" + getString(R.string.order_by, getString(orderLabelId));
        textViewSearchMode.setText(smText);
    }

    private void askUserToDeleteThisEntry(final String id, String date, String amount, String description) {
        String msg = String.format(Locale.US,
                "%s\n%s\n%s",
                date, amount, description);

        new AlertDialog.Builder(MainActivity.this)
                .setTitle(R.string.delete_entry_title)
                .setMessage(msg)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dbHelper.deleteOneById(id);
                        searchForTheTermAndUpdateListView();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void displayEditOrViewDialogue(final String id, final String date, final String amount, final String description) {
        // sources:
        // https://stackoverflow.com/a/18799229/8075004
        // https://stackoverflow.com/a/9470361/8075004
        // https://stackoverflow.com/a/45964439/8075004
        // https://stackoverflow.com/a/16998245/8075004

        WalletCore walletCore = dbHelper.getOneById(id);
        String detailsToDisplay = walletCore == null || walletCore.details == null
                || walletCore.details.trim().isEmpty()
                ? getString(R.string.no_details)
                : walletCore.details;
        String detailsToCopy = walletCore == null || walletCore.details == null
                ? ""
                : walletCore.details;

        View dialogView = getLayoutInflater().inflate(R.layout.entry_actions_dialog, null);
        ((TextView) dialogView.findViewById(R.id.textViewDialogAmount)).setText(amount);
        ((TextView) dialogView.findViewById(R.id.textViewDialogDetails)).setText(detailsToDisplay);

        AlertDialog dialog = new AlertDialog.Builder(MainActivity.this)
                .setTitle(date)
                .setView(dialogView)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        dialog.setOnShowListener(ignored -> {
            dialogView.findViewById(R.id.buttonDialogEdit).setOnClickListener(view -> {
                Intent intent = new Intent(MainActivity.this, AddOrSubtract.class);
                intent.putExtra(Constants.WALLET_ID, id);
                startActivity(intent);
                dialog.dismiss();
            });
            dialogView.findViewById(R.id.buttonDialogClone).setOnClickListener(view -> {
                Intent intent = new Intent(MainActivity.this, AddOrSubtract.class);
                intent.putExtra(Constants.WALLET_ID, id);
                intent.putExtra(Constants.WALLET_IS_CLONE, true);
                startActivity(intent);
                dialog.dismiss();
            });
            dialogView.findViewById(R.id.buttonDialogCopyDetails).setOnClickListener(view -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("Wallet details", detailsToCopy));
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    android.widget.Toast.makeText(
                            MainActivity.this,
                            R.string.details_copied,
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
            dialogView.findViewById(R.id.buttonDialogDelete).setOnClickListener(view -> {
                dialog.dismiss();
                askUserToDeleteThisEntry(id, date, amount, description);
            });
        });
        dialog.show();
    }

    private void importDataStep1_OpenFilePicker() {
        // code sources:
        // https://stackoverflow.com/a/36558378/8075004
        // https://stackoverflow.com/a/67639241/8075004
        // https://commonsware.com/blog/2016/03/15/how-consume-content-uri.html
        // https://stackoverflow.com/a/61343993/8075004
        // https://developer.android.com/training/data-storage/shared/documents-files#java

        // String action = Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT ? Intent.ACTION_OPEN_DOCUMENT : Intent.ACTION_GET_CONTENT;
        String action = Intent.ACTION_OPEN_DOCUMENT;

        Intent intent = new Intent(action);
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        // why not directly selecting JSON files?
        // reason: https://stackoverflow.com/a/34402101/8075004
        intent.setType("text/plain"); // application/json

        // When need to pass multiple mime-types:
        // https://stackoverflow.com/a/33117677/8075004
        // https://stackoverflow.com/a/23426753/8075004
        // https://stackoverflow.com/q/28978581/8075004

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Uri uri = Uri.fromFile(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, uri);
        }

        startActivityForResult(Intent.createChooser(intent, "Select the backup file"), ActivityRequestCode.IMPORT_FILE);
    }

    private void importDataStep2_ReadFromUri(Intent intent) {
        try {
            ContentResolver contentResolver = getContentResolver();

            Uri uri = intent.getData();
            assert uri != null;

            String scheme = uri.getScheme();
            assert scheme != null;

            long fileSizeInBytes = 0;

            switch (scheme) {
                case "file":
                    String filePath = uri.getPath();
                    filePath = filePath == null ? "" : filePath;

                    String extension = "";
                    int index = filePath.lastIndexOf('.');
                    if (index > -1) {
                        extension = filePath.substring(index);
                    }
                    if (!extension.equals(".txt")) {
                        AlertMessage.show("Error", "Please select a \".txt\" file.", this, false);
                        return;
                    }

                    File file = new File(filePath);
                    fileSizeInBytes = file.length();
                    break;
                case "content":
                    Cursor cursor = contentResolver.query(uri, new String[]{OpenableColumns.SIZE}, null, null, null);
                    assert cursor != null;
                    int columnIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (columnIndex != -1 && cursor.moveToFirst() /* cursor.getCount() */) {
                        fileSizeInBytes = cursor.getLong(columnIndex);
                    }
                    cursor.close();
                    break;
                default:
                    AlertMessage.show("Error!", "Unhandled Uri scheme: " + scheme, this, false);
                    break;
            }

            if (fileSizeInBytes > (10 * 1000000)) {
                AlertMessage.show("Error!", "File size is greater than 10 MB. Please select correct file.", this, false);
                return;
            }

            InputStream inputStream = contentResolver.openInputStream(uri);
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
            StringBuilder stringBuilder = new StringBuilder();

            for (String line; (line = reader.readLine()) != null; ) {
                stringBuilder.append(line).append('\n');
            }
            String serializedData = stringBuilder.toString();

            JSONArray jsonArray = new JSONArray(serializedData);
            int jsonArrayLength = jsonArray.length();

            List<WalletCore> walletCoreList = new ArrayList<>();

            for (int index = 0; index < jsonArrayLength; index++) {
                JSONObject jsonObject = jsonArray.getJSONObject(index);
                WalletCore walletCore = new WalletCore();

                walletCore.dateString = jsonObject.getString("date_string");
                walletCore.dateLong = jsonObject.getLong("date_long");
                walletCore.amount = jsonObject.getLong("amount");
                walletCore.details = jsonObject.getString("details");

                walletCoreList.add(walletCore);
            }

            dbHelper.insertMany(walletCoreList);

            searchForTheTermAndUpdateListView();

            AlertMessage.show("Success!", "Backup has been restored successfully.", this, false);

        } catch (NullPointerException ex) {
            AlertMessage.show("Null Error", ex.toString(), this, false);
        } catch (Exception ex) {
            AlertMessage.show("Error", ex.toString(), this, false);
        }
    }

    private void shiftFocusFromEditTextAndHideSoftKeyboard() {
        // source: https://stackoverflow.com/a/39884008/8075004
        editTextSearchTerm.clearFocus();

        // source: https://stackoverflow.com/a/54759383/8075004
        // https://stackoverflow.com/q/4165414/8075004
        InputMethodManager inputMethodManager = (InputMethodManager) (MainActivity.this.getSystemService(Context.INPUT_METHOD_SERVICE));
        inputMethodManager.hideSoftInputFromWindow(editTextSearchTerm.getWindowToken(), 0);

        findViewById(R.id.linearLayoutParent).requestFocus();
    }

    private void askAndDeleteAllWalletEntries() {
        new AlertDialog.Builder(MainActivity.this)
                .setTitle(R.string.delete_all_title)
                .setMessage(R.string.delete_all_message)
                .setPositiveButton(R.string.delete_all, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dbHelper.deleteAllEntriesFromWallet();
                        searchForTheTermAndUpdateListView();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
