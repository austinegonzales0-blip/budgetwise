package com.example.ui.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.R;
import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.FragmentBudgetManagementBinding;
import com.example.ui.BudgetWiseViewModel;
import com.example.ui.RecurringExpensesActivity;
import com.example.ui.adapters.BudgetAdapter;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class BudgetManagementFragment extends Fragment {

    private FragmentBudgetManagementBinding binding;
    private BudgetWiseViewModel viewModel;
    private BudgetAdapter adapter;

    private List<TransactionEntity> allTxs = Collections.emptyList();
    private List<BudgetEntity> monthBudgets = Collections.emptyList();
    private BudgetWiseViewModel.MonthYear currentMonthYear =
        new BudgetWiseViewModel.MonthYear(DateUtils.getCurrentMonth(), DateUtils.getCurrentYear());
    private String currencyCode = "PHP";

    @Nullable
    @Override
    public View onCreateView(
        @NonNull LayoutInflater inflater,
        @Nullable ViewGroup container,
        @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentBudgetManagementBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(BudgetWiseViewModel.class);

        adapter = new BudgetAdapter(row -> showSetBudgetDialog(row.category, row.budget));
        binding.rvCategoryBudgets.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvCategoryBudgets.setAdapter(adapter);

        binding.btnPrevMonth.setOnClickListener(v -> viewModel.shiftBudgetMonth(-1));
        binding.btnNextMonth.setOnClickListener(v -> viewModel.shiftBudgetMonth(1));
        binding.btnManageRecurring.setOnClickListener(v ->
            startActivity(new Intent(requireContext(), RecurringExpensesActivity.class))
        );

        binding.btnEditOverallBudget.setOnClickListener(v -> {
            BudgetEntity existing = null;
            for (BudgetEntity b : monthBudgets) {
                if (BudgetEntity.CATEGORY_OVERALL.equals(b.category)) {
                    existing = b;
                    break;
                }
            }
            showSetBudgetDialog(BudgetEntity.CATEGORY_OVERALL, existing);
        });

        viewModel.getCurrencyCode().observe(getViewLifecycleOwner(), code -> {
            currencyCode = code != null ? code : "PHP";
            renderBudgets();
        });
        viewModel.getSelectedBudgetMonth().observe(getViewLifecycleOwner(), my -> {
            if (my != null) {
                currentMonthYear = my;
                binding.tvBudgetMonthLabel.setText(DateUtils.formatMonthYear(my.month, my.year));
                renderBudgets();
            }
        });
        viewModel.getAllTransactions().observe(getViewLifecycleOwner(), list -> {
            allTxs = list != null ? list : Collections.emptyList();
            renderBudgets();
        });
        viewModel.getSelectedMonthBudgets().observe(getViewLifecycleOwner(), list -> {
            monthBudgets = list != null ? list : Collections.emptyList();
            renderBudgets();
        });
    }

    private void renderBudgets() {
        if (binding == null) return;

        long mStart = DateUtils.getMonthStartMillis(currentMonthYear.month, currentMonthYear.year);
        long mEnd = DateUtils.getMonthEndMillis(currentMonthYear.month, currentMonthYear.year);

        double totalSpent = 0;
        Map<String, Double> spentByCat = new HashMap<>();
        for (TransactionEntity tx : allTxs) {
            if (TransactionEntity.TYPE_EXPENSE.equals(tx.transactionType)
                && tx.transactionDate >= mStart
                && tx.transactionDate <= mEnd) {
                totalSpent += tx.amount;
                Double prev = spentByCat.get(tx.category);
                spentByCat.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
            }
        }

        Map<String, BudgetEntity> budgetMap = new HashMap<>();
        for (BudgetEntity b : monthBudgets) {
            budgetMap.put(b.category, b);
        }

        BudgetEntity overall = budgetMap.get(BudgetEntity.CATEGORY_OVERALL);
        if (overall != null && overall.budgetAmount > 0) {
            double remaining = overall.budgetAmount - totalSpent;
            double rawPct = (totalSpent / overall.budgetAmount) * 100.0;
            binding.tvOverallBudgetLimit.setText(CurrencyFormatter.format(overall.budgetAmount, currencyCode));
            binding.pbOverallBudget.setProgress((int) Math.min(100, Math.round(rawPct)));

            if (rawPct >= 100.0) {
                binding.pbOverallBudget.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_expense));
                binding.tvOverallBudgetDetail.setText(String.format(
                    Locale.US,
                    "Warning: Exceeded by %s (Spent %s)",
                    CurrencyFormatter.format(Math.abs(remaining), currencyCode),
                    CurrencyFormatter.format(totalSpent, currencyCode)
                ));
            } else if (rawPct >= 80.0) {
                binding.pbOverallBudget.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_warning));
                binding.tvOverallBudgetDetail.setText(String.format(
                    Locale.US,
                    "Approaching limit (%.0f%%) • %s remaining",
                    rawPct,
                    CurrencyFormatter.format(remaining, currencyCode)
                ));
            } else {
                binding.pbOverallBudget.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_secondary));
                binding.tvOverallBudgetDetail.setText(String.format(
                    Locale.US,
                    "Spent %s • %s remaining",
                    CurrencyFormatter.format(totalSpent, currencyCode),
                    CurrencyFormatter.format(remaining, currencyCode)
                ));
            }
        } else {
            binding.tvOverallBudgetLimit.setText("Not Set");
            binding.pbOverallBudget.setProgress(0);
            binding.pbOverallBudget.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_secondary));
            binding.tvOverallBudgetDetail.setText(
                "Total spent this month: " + CurrencyFormatter.format(totalSpent, currencyCode)
                    + ". Tap Set Limit to create an overall cap."
            );
        }

        List<BudgetAdapter.CategoryBudgetRow> rows = new ArrayList<>();
        for (String cat : CategoryCatalog.getExpenseCategories()) {
            double spent = spentByCat.containsKey(cat) ? spentByCat.get(cat) : 0.0;
            rows.add(new BudgetAdapter.CategoryBudgetRow(cat, spent, budgetMap.get(cat)));
        }
        adapter.submitList(rows, currencyCode);
    }

    private void showSetBudgetDialog(String category, @Nullable BudgetEntity existing) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout til = new TextInputLayout(requireContext());
        til.setHint("Monthly Limit (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText et = new TextInputEditText(requireContext());
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (existing != null && existing.budgetAmount > 0) {
            et.setText(String.valueOf(existing.budgetAmount));
        }
        til.addView(et);
        layout.addView(til);

        String displayTitle = BudgetEntity.CATEGORY_OVERALL.equals(category)
            ? "Overall Monthly Budget"
            : category + " Budget";

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
            .setTitle(displayTitle)
            .setMessage("Set spending limit for " + DateUtils.formatMonthYear(currentMonthYear.month, currentMonthYear.year))
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                String raw = et.getText() != null ? et.getText().toString().trim() : "";
                double amt;
                try {
                    amt = Double.parseDouble(raw);
                } catch (NumberFormatException e) {
                    Toast.makeText(requireContext(), "Enter a valid positive amount.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (amt <= 0) {
                    Toast.makeText(requireContext(), "Budget limit must be greater than zero.", Toast.LENGTH_SHORT).show();
                    return;
                }
                viewModel.getRepository().saveBudget(
                    viewModel.getUserId(),
                    category,
                    amt,
                    currentMonthYear.month,
                    currentMonthYear.year,
                    () -> Toast.makeText(requireContext(), "Budget saved!", Toast.LENGTH_SHORT).show()
                );
            });

        if (existing != null) {
            builder.setNeutralButton("Remove", (d, w) ->
                viewModel.getRepository().deleteBudget(existing, () ->
                    Toast.makeText(requireContext(), "Budget limit removed.", Toast.LENGTH_SHORT).show()
                )
            );
        }

        builder.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
