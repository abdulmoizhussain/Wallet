package com.example.abdul.bank;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.abdul.bank.common.constants.Constants;
import com.example.abdul.bank.common.utils.CalendarUtil;
import com.example.abdul.bank.common.utils.DateUtil;
import com.example.abdul.bank.modelscore.WalletCore;

import java.util.Calendar;
import java.util.Date;

public class AddOrSubtract extends AppCompatActivity {
    private String walletIdToEdit;
    private EditText editTextAmount, editTextDetails;
    private TextView textViewDate;
    private Calendar calendar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_or_subtract);
        setTitle(R.string.add_or_subtract);

        textViewDate = findViewById(R.id.textViewDate);
        editTextAmount = findViewById(R.id.editTextAmount);
        editTextDetails = findViewById(R.id.editTextDetails);

        calendar = Calendar.getInstance();

        populateFieldsIfThisIsAnEditCall();
        formatAndSetDateTime();
    }

    private void populateFieldsIfThisIsAnEditCall() {
        walletIdToEdit = getIntent().getStringExtra(Constants.WALLET_ID);

        if (walletIdToEdit == null) {
            calendar.setTime(new Date());
            return;
        }

        DBHelper dbHelper = new DBHelper(this);
        WalletCore walletCore = dbHelper.getOneById(walletIdToEdit);
        dbHelper.close();

        boolean isCloneEntry = getIntent().getBooleanExtra(Constants.WALLET_IS_CLONE, false);
        if (isCloneEntry) {
            // when its a clone entry, make the wallet ID null,
            // so a new entry is sent to DB instead of modifying an old one.
            walletIdToEdit = null;
        }

        editTextAmount.setText(walletCore.amountString().replace("-", ""));
        editTextDetails.setText(walletCore.details);
        calendar.setTime(new Date(walletCore.dateLong));
    }

    private void formatAndSetDateTime() {
        String timeStamp = DateUtil.formatDateTime(this, calendar);
        textViewDate.setText(timeStamp);
    }

    public void onClickAdd(View v) {
        addOrSubtract(true);
    }

    public void onClickSubtract(View v) {
        addOrSubtract(false);
    }

    private void addOrSubtract(boolean add) {
        String amountStr = editTextAmount.getText().toString();

        if (amountStr.isEmpty()) {
            editTextAmount.setError(getString(R.string.amount_required));
            editTextAmount.requestFocus();
            return;
        }

        String amountStrToInsert = (add ? "" : "-") + amountStr;
        boolean dbResult;

        DBHelper dbHelper = new DBHelper(this);
        if (walletIdToEdit == null) {
            dbResult = dbHelper.insertOne(
                    textViewDate.getText().toString(),
                    CalendarUtil.trimSeconds(calendar).getTimeInMillis(),
                    amountStrToInsert,
                    editTextDetails.getText().toString()
            );
        } else {
            dbResult = dbHelper.updateOne(
                    walletIdToEdit,
                    textViewDate.getText().toString(),
                    CalendarUtil.trimSeconds(calendar).getTimeInMillis(),
                    amountStrToInsert,
                    editTextDetails.getText().toString()
            );
        }

        dbHelper.close();

        String msg;
        if (!dbResult) {
            msg = getString(R.string.entry_save_failed);
        } else if (amountStr.matches("0+")) {
            // Adding and subtracting zero have the same result; avoid the
            // misleading "+0" / "-0" confirmation.
            msg = getString(R.string.entry_saved);
        } else {
            msg = (add ? "+" : "-") + amountStr;
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();

        editTextAmount.setText(null);
        editTextDetails.setText(null);
        goBack();
    }


    public void onClickTextViewDate(View view) {
        final TimePickerDialog.OnTimeSetListener timeListener = new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker timePicker, int hour, int minute) {
                calendar.set(Calendar.HOUR_OF_DAY, hour);
                calendar.set(Calendar.MINUTE, minute);
                calendar.set(Calendar.SECOND, 0);
                calendar.set(Calendar.MILLISECOND, 0);

                formatAndSetDateTime();
            }
        };

        DatePickerDialog.OnDateSetListener dateListener = new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                calendar.set(Calendar.YEAR, year);
                calendar.set(Calendar.MONTH, month);
                calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);

                formatAndSetDateTime();

                TimePickerDialog timePickerDialog = new TimePickerDialog(
                        AddOrSubtract.this,
                        timeListener,
                        calendar.get(Calendar.HOUR_OF_DAY),
                        calendar.get(Calendar.MINUTE),
                        new SPManager(AddOrSubtract.this).isUse24HourTime()
                );
                timePickerDialog.show();
            }
        };

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                dateListener,
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    private void goBack() {
        finish();
    }

    public void onClickRefreshDate(View view) {
        calendar = Calendar.getInstance();
        formatAndSetDateTime();
    }
}
