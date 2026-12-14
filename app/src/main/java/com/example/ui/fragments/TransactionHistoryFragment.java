package com.example.ui.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.R;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.FragmentTransactionHistoryBinding;
import com.example.ui.AddEditTransactionActivity;
import com.example.ui.BudgetWiseViewModel;
import com.example.ui.adapters.TransactionAdapter;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class TransactionHistoryFragment extends Fragment {

    private static final String DATE_ALL = "All Time";
    private static final String DATE_WEEK = "This Week";
    private static final String DATE_MONTH = "This Month";
    private static final String DATE_CUSTOM = "Custom Range";

    private FragmentTransactionHistoryBinding binding;
    private BudgetWiseViewModel viewModel;
    private TransactionAdapter adapter;

    private List<TransactionEntity> allTxs = Collections.emptyList();
    private String currencyCode = "PHP";
    private String queryText = "";
    private String typeFilter = "ALL";
    private String categoryFilter = "All Categories";
    private String dateFilter = DATE_ALL;
    private long customStartMs = 0L;
    private long customEndMs = Long.MAX_VALUE;

    @Nullable
    @Override
    public View onCreateView(
        @NonNull LayoutInflater inflater,
        @Nullable ViewGroup container,
        @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentTransactionHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(BudgetWiseViewModel.class);

        adapter = new TransactionAdapter(true, new TransactionAdapter.OnTransactionListener() {
            @Override
            public void onEdit(TransactionEntity tx) {
                Intent i = new Intent(requireContext(), AddEditTransactionActivity.class);
                i.putExtra(AddEditTransactionActivity.EXTRA_TX_ID, tx.transactionId);
                startActivity(i);
            }

            @Override
            public void onDelete(TransactionEntity tx) {
                new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Delete Transaction")
                    .setMessage("Delete \"" + tx.title + "\"?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, w) ->
                        viewModel.getRepository().deleteTransaction(tx, () -> {
                            if (binding == null) return;
                            Snackbar.make(binding.getRoot(), "Deleted \"" + tx.title + "\"", Snackbar.LENGTH_LONG)
                                .setAction("Undo", v -> viewModel.getRepository().restoreTransaction(tx, null))
                                .show();
                        })
                    )
                    .show();
            }
        });

        binding.rvHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHistory.setAdapter(adapter);

        setupFilters();

        viewModel.getCurrencyCode().observe(getViewLifecycleOwner(), code -> {
            currencyCode = code != null ? code : "PHP";
            applyFilters();
        });

        viewModel.getAllTransactions().observe(getViewLifecycleOwner(), list -> {
            allTxs = list != null ? list : Collections.emptyList();
            applyFilters();
        });
    }

    private void setupFilters() {
        List<String> cats = new ArrayList<>();
        cats.add("All Categories");
        cats.addAll(CategoryCatalog.getAllCategories());
        binding.actvFilterCategory.setAdapter(
            new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, cats)
        );
        binding.actvFilterCategory.setText("All Categories", false);
        binding.actvFilterCategory.setOnItemClickListener((parent, v, pos, id) -> {
            categoryFilter = cats.get(pos);
            applyFilters();
        });

        String[] dateOptions = new String[]{DATE_ALL, DATE_WEEK, DATE_MONTH, DATE_CUSTOM};
        binding.actvFilterDate.setAdapter(
            new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, dateOptions)
        );
        binding.actvFilterDate.setText(DATE_ALL, false);
        binding.actvFilterDate.setOnItemClickListener((parent, v, pos, id) -> {
            String picked = dateOptions[pos];
            if (DATE_CUSTOM.equals(picked)) {
                openCustomDateRangePicker();
            } else {
                dateFilter = picked;
                applyFilters();
            }
        });

        binding.chipGroupType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_income) {
                typeFilter = TransactionEntity.TYPE_INCOME;
            } else if (id == R.id.chip_expense) {
                typeFilter = TransactionEntity.TYPE_EXPENSE;
            } else {
                typeFilter = "ALL";
            }
            applyFilters();
        });

        binding.etSearchHistory.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                queryText = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void openCustomDateRangePicker() {
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Select Date Range")
            .build();
        picker.addOnPositiveButtonClickListener(range -> {
            if (range.first != null && range.second != null) {
                customStartMs = DateUtils.getDayStartMillis(range.first);
                customEndMs = DateUtils.getDayEndMillis(range.second);
                dateFilter = DATE_CUSTOM;
                binding.actvFilterDate.setText(
                    DateUtils.formatShortDate(customStartMs) + " - " + DateUtils.formatShortDate(customEndMs),
                    false
                );
                applyFilters();
            }
        });
        picker.show(getParentFragmentManager(), "history_range_picker");
    }

    private void applyFilters() {
        if (binding == null) return;

        long startBound = 0L;
        long endBound = Long.MAX_VALUE;
        if (DATE_WEEK.equals(dateFilter)) {
            startBound = DateUtils.getWeekStartMillis();
        } else if (DATE_MONTH.equals(dateFilter)) {
            startBound = DateUtils.getMonthStartMillis(DateUtils.getCurrentMonth(), DateUtils.getCurrentYear());
            endBound = DateUtils.getMonthEndMillis(DateUtils.getCurrentMonth(), DateUtils.getCurrentYear());
        } else if (DATE_CUSTOM.equals(dateFilter)) {
            startBound = customStartMs;
            endBound = customEndMs;
        }

        List<TransactionEntity> filtered = new ArrayList<>();
        double netSum = 0;
        for (TransactionEntity tx : allTxs) {
            if (!"ALL".equals(typeFilter) && !typeFilter.equals(tx.transactionType)) continue;
            if (!"All Categories".equals(categoryFilter) && !categoryFilter.equals(tx.category)) continue;
            if (tx.transactionDate < startBound || tx.transactionDate > endBound) continue;
            if (!queryText.isEmpty()) {
                String title = tx.title != null ? tx.title.toLowerCase(Locale.US) : "";
                String desc = tx.description != null ? tx.description.toLowerCase(Locale.US) : "";
                String cat = tx.category != null ? tx.category.toLowerCase(Locale.US) : "";
                if (!title.contains(queryText) && !desc.contains(queryText) && !cat.contains(queryText)) {
                    continue;
                }
            }
            filtered.add(tx);
            if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) {
                netSum += tx.amount;
            } else {
                netSum -= tx.amount;
            }
        }

        adapter.submitList(filtered, currencyCode);
        binding.tvHistorySummary.setText(
            filtered.size() + " transaction(s) • Net: " + CurrencyFormatter.format(netSum, currencyCode)
        );
        boolean empty = filtered.isEmpty();
        binding.emptyHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
