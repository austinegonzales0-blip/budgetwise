package com.example.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.R;
import com.example.data.BudgetWiseRepository;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.ActivityAddEditTransactionBinding;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

public class AddEditTransactionActivity extends AppCompatActivity {

    public static final String EXTRA_TX_ID = "extra_tx_id";
    public static final String EXTRA_INITIAL_TYPE = "extra_initial_type";

    private ActivityAddEditTransactionBinding binding;
    private BudgetWiseRepository repository;
    private long userId;
    private long editingTxId = -1L;
    private TransactionEntity editingTx = null;

    private String selectedType = TransactionEntity.TYPE_EXPENSE;
    private String selectedNeedsWants = TransactionEntity.NW_NEEDS;
    private long selectedDateTimeMs = System.currentTimeMillis();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityAddEditTransactionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.addTxRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        repository = BudgetWiseRepository.getInstance(this);
        userId = Math.max(0L, repository.getPreferenceManager().getCurrentUserId());

        binding.toolbarAddTx.setNavigationOnClickListener(v -> finish());

        String currencySymbol = CurrencyFormatter.getSymbol(repository.getPreferenceManager().getCurrencyCode());
        binding.tilTxAmount.setPrefixText(currencySymbol + " ");

        setupCategoryDropdown(CategoryCatalog.getExpenseCategories());
        binding.actvTxCategory.setText(CategoryCatalog.FOOD_AND_DRINKS, false);
        binding.etTxDatetime.setText(DateUtils.formatDateTime(selectedDateTimeMs));

        binding.toggleTxType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btn_type_income) {
                selectedType = TransactionEntity.TYPE_INCOME;
                binding.layoutNeedsWants.setVisibility(View.GONE);
                setupCategoryDropdown(CategoryCatalog.getAllCategories());
                if (CategoryCatalog.FOOD_AND_DRINKS.equals(binding.actvTxCategory.getText().toString())) {
                    binding.actvTxCategory.setText(CategoryCatalog.SALARY_INCOME, false);
                }
            } else {
                selectedType = TransactionEntity.TYPE_EXPENSE;
                binding.layoutNeedsWants.setVisibility(View.VISIBLE);
                setupCategoryDropdown(CategoryCatalog.getExpenseCategories());
                if (CategoryCatalog.SALARY_INCOME.equals(binding.actvTxCategory.getText().toString())) {
                    binding.actvTxCategory.setText(CategoryCatalog.FOOD_AND_DRINKS, false);
                }
            }
        });

        binding.toggleNeedsWants.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            selectedNeedsWants = (checkedId == R.id.btn_nw_want)
                ? TransactionEntity.NW_WANTS
                : TransactionEntity.NW_NEEDS;
        });

        binding.etTxDatetime.setOnClickListener(v -> openDateTimePicker());
        binding.tilTxDatetime.setEndIconOnClickListener(v -> openDateTimePicker());

        editingTxId = getIntent().getLongExtra(EXTRA_TX_ID, -1L);
        String initType = getIntent().getStringExtra(EXTRA_INITIAL_TYPE);
        if (TransactionEntity.TYPE_INCOME.equals(initType)) {
            binding.toggleTxType.check(R.id.btn_type_income);
        }

        if (editingTxId > 0) {
            binding.toolbarAddTx.setTitle(R.string.title_edit_transaction);
            binding.btnDeleteTx.setVisibility(View.VISIBLE);
            repository.getTransactionById(editingTxId, userId, tx -> {
                if (tx != null) {
                    editingTx = tx;
                    populateFromExisting(tx);
                }
            });
        }

        binding.btnSaveTx.setOnClickListener(v -> saveTransaction());
        binding.btnDeleteTx.setOnClickListener(v -> confirmDelete());
    }

    private void setupCategoryDropdown(List<String> categories) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this,
            android.R.layout.simple_dropdown_item_1line,
            categories
        );
        binding.actvTxCategory.setAdapter(adapter);
    }

    private void populateFromExisting(TransactionEntity tx) {
        if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) {
            binding.toggleTxType.check(R.id.btn_type_income);
        } else {
            binding.toggleTxType.check(R.id.btn_type_expense);
            if (TransactionEntity.NW_WANTS.equals(tx.needsOrWants)) {
                binding.toggleNeedsWants.check(R.id.btn_nw_want);
            } else {
                binding.toggleNeedsWants.check(R.id.btn_nw_need);
            }
        }
        binding.etTxTitle.setText(tx.title);
        binding.etTxAmount.setText(String.valueOf(tx.amount));
        binding.actvTxCategory.setText(tx.category, false);
        selectedDateTimeMs = tx.transactionDate;
        binding.etTxDatetime.setText(DateUtils.formatDateTime(selectedDateTimeMs));
        binding.etTxDescription.setText(tx.description != null ? tx.description : "");
    }

    private void openDateTimePicker() {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select Transaction Date")
            .setSelection(selectedDateTimeMs)
            .build();

        datePicker.addOnPositiveButtonClickListener(selectionUtc -> {
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.setTimeInMillis(selectionUtc);

            Calendar current = Calendar.getInstance();
            current.setTimeInMillis(selectedDateTimeMs);

            MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                .setTitleText("Select Time")
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(current.get(Calendar.HOUR_OF_DAY))
                .setMinute(current.get(Calendar.MINUTE))
                .build();

            timePicker.addOnPositiveButtonClickListener(v -> {
                Calendar combined = Calendar.getInstance();
                combined.set(
                    utc.get(Calendar.YEAR),
                    utc.get(Calendar.MONTH),
                    utc.get(Calendar.DAY_OF_MONTH),
                    timePicker.getHour(),
                    timePicker.getMinute(),
                    0
                );
                selectedDateTimeMs = combined.getTimeInMillis();
                binding.etTxDatetime.setText(DateUtils.formatDateTime(selectedDateTimeMs));
            });

            timePicker.show(getSupportFragmentManager(), "tx_time_picker");
        });

        datePicker.show(getSupportFragmentManager(), "tx_date_picker");
    }

    private void saveTransaction() {
        binding.tilTxTitle.setError(null);
        binding.tilTxAmount.setError(null);
        binding.tilTxCategory.setError(null);

        String title = binding.etTxTitle.getText() != null ? binding.etTxTitle.getText().toString().trim() : "";
        String amountStr = binding.etTxAmount.getText() != null ? binding.etTxAmount.getText().toString().trim() : "";
        String category = binding.actvTxCategory.getText() != null ? binding.actvTxCategory.getText().toString().trim() : "";
        String desc = binding.etTxDescription.getText() != null ? binding.etTxDescription.getText().toString().trim() : "";

        if (TextUtils.isEmpty(title)) {
            binding.tilTxTitle.setError("Enter a transaction title");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException e) {
            binding.tilTxAmount.setError("Enter a valid amount");
            return;
        }
        if (amount <= 0) {
            binding.tilTxAmount.setError("Amount must be greater than zero");
            return;
        }
        if (TextUtils.isEmpty(category)) {
            binding.tilTxCategory.setError("Select a category");
            return;
        }

        String nw = TransactionEntity.TYPE_INCOME.equals(selectedType)
            ? TransactionEntity.NW_NONE
            : selectedNeedsWants;

        TransactionEntity tx = editingTx != null ? editingTx : new TransactionEntity();
        tx.userId = userId;
        tx.title = title;
        tx.amount = amount;
        tx.category = category;
        tx.transactionType = selectedType;
        tx.transactionDate = selectedDateTimeMs;
        tx.description = desc;
        tx.needsOrWants = nw;

        binding.btnSaveTx.setEnabled(false);
        repository.saveTransaction(tx, alertMsg -> {
            if (alertMsg != null) {
                Toast.makeText(this, alertMsg, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Transaction saved!", Toast.LENGTH_SHORT).show();
            }
            finish();
        });
    }

    private void confirmDelete() {
        if (editingTx == null) return;
        new MaterialAlertDialogBuilder(this)
            .setTitle("Delete Transaction")
            .setMessage("Are you sure you want to delete \"" + editingTx.title + "\"?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete", (d, w) -> repository.deleteTransaction(editingTx, () -> {
                Toast.makeText(this, "Transaction deleted.", Toast.LENGTH_SHORT).show();
                finish();
            }))
            .show();
    }
}
