package com.example.ui;

import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.data.BudgetWiseRepository;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.ActivityRecurringExpensesBinding;
import com.example.ui.adapters.RecurringAdapter;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Calendar;
import java.util.TimeZone;

public class RecurringExpensesActivity extends AppCompatActivity {

    private ActivityRecurringExpensesBinding binding;
    private BudgetWiseRepository repository;
    private RecurringAdapter adapter;
    private long userId;
    private String currencyCode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityRecurringExpensesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.recurringRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        repository = BudgetWiseRepository.getInstance(this);
        userId = Math.max(0L, repository.getPreferenceManager().getCurrentUserId());
        currencyCode = repository.getPreferenceManager().getCurrencyCode();

        binding.toolbarRecurring.setNavigationOnClickListener(v -> finish());

        adapter = new RecurringAdapter(new RecurringAdapter.OnRecurringListener() {
            @Override
            public void onEdit(RecurringExpenseEntity item) {
                showAddEditDialog(item);
            }

            @Override
            public void onRecordNow(RecurringExpenseEntity item) {
                repository.recordRecurringNow(item, alert -> {
                    String msg = alert != null ? alert : ("Recorded " + item.expenseName + "!");
                    Toast.makeText(RecurringExpensesActivity.this, msg, Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onDelete(RecurringExpenseEntity item) {
                new MaterialAlertDialogBuilder(RecurringExpensesActivity.this)
                    .setTitle("Delete Recurring Expense")
                    .setMessage("Remove \"" + item.expenseName + "\"?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, w) ->
                        repository.deleteRecurringExpense(item, () ->
                            Toast.makeText(RecurringExpensesActivity.this, "Recurring expense deleted.", Toast.LENGTH_SHORT).show()
                        )
                    )
                    .show();
            }
        });

        binding.rvRecurring.setLayoutManager(new LinearLayoutManager(this));
        binding.rvRecurring.setAdapter(adapter);

        binding.fabAddRecurring.setOnClickListener(v -> showAddEditDialog(null));

        repository.getRecurringExpenses(userId).observe(this, list -> {
            boolean empty = list == null || list.isEmpty();
            binding.emptyRecurring.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvRecurring.setVisibility(empty ? View.GONE : View.VISIBLE);
            adapter.submitList(list, currencyCode);
        });
    }

    private void showAddEditDialog(@Nullable RecurringExpenseEntity existing) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout nameTil = new TextInputLayout(this);
        nameTil.setHint("Expense Name (e.g., Rent, Internet, Netflix)");
        TextInputEditText nameEt = new TextInputEditText(this);
        if (existing != null) nameEt.setText(existing.expenseName);
        nameTil.addView(nameEt);

        TextInputLayout amtTil = new TextInputLayout(this);
        amtTil.setHint("Amount (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText amtEt = new TextInputEditText(this);
        amtEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (existing != null) amtEt.setText(String.valueOf(existing.amount));
        amtTil.addView(amtEt);

        TextInputLayout catTil = new TextInputLayout(
            this, null, com.google.android.material.R.style.Widget_Material3_TextInputLayout_OutlinedBox_ExposedDropdownMenu
        );
        catTil.setHint("Category");
        AutoCompleteTextView catActv = new AutoCompleteTextView(this);
        catActv.setInputType(InputType.TYPE_NULL);
        catActv.setAdapter(new ArrayAdapter<>(
            this, android.R.layout.simple_dropdown_item_1line, CategoryCatalog.getExpenseCategories()
        ));
        catActv.setText(existing != null ? existing.category : CategoryCatalog.BILLS_AND_UTILITIES, false);
        catTil.addView(catActv);

        TextInputLayout freqTil = new TextInputLayout(
            this, null, com.google.android.material.R.style.Widget_Material3_TextInputLayout_OutlinedBox_ExposedDropdownMenu
        );
        freqTil.setHint("Frequency");
        AutoCompleteTextView freqActv = new AutoCompleteTextView(this);
        freqActv.setInputType(InputType.TYPE_NULL);
        String[] freqs = new String[]{
            RecurringExpenseEntity.FREQ_WEEKLY,
            RecurringExpenseEntity.FREQ_MONTHLY,
            RecurringExpenseEntity.FREQ_YEARLY
        };
        freqActv.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, freqs));
        freqActv.setText(existing != null ? existing.frequency : RecurringExpenseEntity.FREQ_MONTHLY, false);
        freqTil.addView(freqActv);

        final long[] dueDateHolder = new long[]{
            existing != null ? existing.nextDueDate : DateUtils.getDayStartMillis(System.currentTimeMillis())
        };

        TextInputLayout dateTil = new TextInputLayout(this);
        dateTil.setHint("Next Due Date");
        TextInputEditText dateEt = new TextInputEditText(this);
        dateEt.setFocusable(false);
        dateEt.setClickable(true);
        dateEt.setText(DateUtils.formatDate(dueDateHolder[0]));
        dateEt.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Next Due Date")
                .setSelection(dueDateHolder[0])
                .build();
            picker.addOnPositiveButtonClickListener(sel -> {
                Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                utc.setTimeInMillis(sel);
                Calendar local = Calendar.getInstance();
                local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 9, 0, 0);
                dueDateHolder[0] = local.getTimeInMillis();
                dateEt.setText(DateUtils.formatDate(dueDateHolder[0]));
            });
            picker.show(getSupportFragmentManager(), "rec_due_date");
        });
        dateTil.addView(dateEt);

        container.addView(nameTil);
        container.addView(amtTil);
        container.addView(catTil);
        container.addView(freqTil);
        container.addView(dateTil);

        new MaterialAlertDialogBuilder(this)
            .setTitle(existing != null ? "Edit Recurring Bill" : "Add Recurring Bill")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                String name = nameEt.getText() != null ? nameEt.getText().toString().trim() : "";
                String amtStr = amtEt.getText() != null ? amtEt.getText().toString().trim() : "";
                String cat = catActv.getText().toString().trim();
                String freq = freqActv.getText().toString().trim();

                if (TextUtils.isEmpty(name)) {
                    Toast.makeText(this, "Enter an expense name.", Toast.LENGTH_SHORT).show();
                    return;
                }
                double amt;
                try {
                    amt = Double.parseDouble(amtStr);
                } catch (NumberFormatException e) {
                    Toast.makeText(this, "Enter a valid amount.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (amt <= 0) {
                    Toast.makeText(this, "Amount must be greater than zero.", Toast.LENGTH_SHORT).show();
                    return;
                }

                RecurringExpenseEntity item = existing != null ? existing : new RecurringExpenseEntity();
                item.userId = userId;
                item.expenseName = name;
                item.amount = amt;
                item.category = TextUtils.isEmpty(cat) ? CategoryCatalog.BILLS_AND_UTILITIES : cat;
                item.frequency = TextUtils.isEmpty(freq) ? RecurringExpenseEntity.FREQ_MONTHLY : freq;
                item.nextDueDate = dueDateHolder[0];
                item.needsOrWants = TransactionEntity.NW_NEEDS;
                item.isActive = true;

                repository.saveRecurringExpense(item, () ->
                    Toast.makeText(this, "Recurring expense saved!", Toast.LENGTH_SHORT).show()
                );
            })
            .show();
    }
}
