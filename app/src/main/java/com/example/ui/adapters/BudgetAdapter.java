package com.example.ui.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.data.local.entity.BudgetEntity;
import com.example.databinding.ItemBudgetBinding;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.ViewHolder> {

    public static class CategoryBudgetRow {
        public final String category;
        public final double spent;
        public final BudgetEntity budget; // null if not yet set

        public CategoryBudgetRow(String category, double spent, BudgetEntity budget) {
            this.category = category;
            this.spent = spent;
            this.budget = budget;
        }
    }

    public interface OnBudgetClickListener {
        void onConfigureBudget(CategoryBudgetRow row);
    }

    private final List<CategoryBudgetRow> rows = new ArrayList<>();
    private final OnBudgetClickListener listener;
    private String currencyCode = "PHP";

    public BudgetAdapter(OnBudgetClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<CategoryBudgetRow> newRows, String currencyCode) {
        this.rows.clear();
        if (newRows != null) this.rows.addAll(newRows);
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBudgetBinding binding = ItemBudgetBinding.inflate(
            LayoutInflater.from(parent.getContext()), parent, false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(rows.get(position));
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemBudgetBinding binding;

        ViewHolder(ItemBudgetBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(CategoryBudgetRow row) {
            Context ctx = binding.getRoot().getContext();
            int catColor = CategoryCatalog.getCategoryColor(row.category);
            binding.tvBudgetCategory.setText(row.category);
            binding.ivBudgetCatIcon.setImageResource(CategoryCatalog.getCategoryIcon(row.category));
            binding.ivBudgetCatIcon.setImageTintList(ColorStateList.valueOf(catColor));
            binding.badgeBudgetCat.setBackgroundTintList(
                ColorStateList.valueOf((catColor & 0x00FFFFFF) | 0x22000000)
            );

            if (row.budget == null || row.budget.budgetAmount <= 0) {
                binding.tvBudgetSpentVsLimit.setText(
                    "Spent: " + CurrencyFormatter.format(row.spent, currencyCode)
                );
                binding.tvBudgetStatusPill.setText("Set Limit");
                binding.tvBudgetStatusPill.setTextColor(ContextCompat.getColor(ctx, R.color.bw_secondary));
                binding.tvBudgetStatusPill.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.bw_secondary_container))
                );
                binding.pbBudgetCategory.setVisibility(View.GONE);
                binding.tvBudgetRemaining.setText("Tap to set monthly category limit");
                binding.tvBudgetRemaining.setTextColor(ContextCompat.getColor(ctx, R.color.bw_text_secondary));
            } else {
                double limit = row.budget.budgetAmount;
                double remaining = limit - row.spent;
                int pct = (int) Math.min(100, Math.round((row.spent / limit) * 100.0));
                double rawPct = (row.spent / limit) * 100.0;

                binding.pbBudgetCategory.setVisibility(View.VISIBLE);
                binding.pbBudgetCategory.setProgress(pct);
                binding.tvBudgetSpentVsLimit.setText(
                    CurrencyFormatter.format(row.spent, currencyCode)
                        + " / " + CurrencyFormatter.format(limit, currencyCode)
                );

                if (rawPct >= 100.0) {
                    int red = ContextCompat.getColor(ctx, R.color.bw_expense);
                    binding.pbBudgetCategory.setIndicatorColor(red);
                    binding.tvBudgetStatusPill.setText(String.format(Locale.US, "Exceeded %.0f%%", rawPct));
                    binding.tvBudgetStatusPill.setTextColor(red);
                    binding.tvBudgetStatusPill.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.bw_expense_bg))
                    );
                    binding.tvBudgetRemaining.setText(
                        "Over by " + CurrencyFormatter.format(Math.abs(remaining), currencyCode)
                    );
                    binding.tvBudgetRemaining.setTextColor(red);
                } else if (rawPct >= 80.0) {
                    int orange = ContextCompat.getColor(ctx, R.color.bw_warning);
                    binding.pbBudgetCategory.setIndicatorColor(orange);
                    binding.tvBudgetStatusPill.setText(String.format(Locale.US, "Near Limit %.0f%%", rawPct));
                    binding.tvBudgetStatusPill.setTextColor(orange);
                    binding.tvBudgetStatusPill.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.bw_warning_bg))
                    );
                    binding.tvBudgetRemaining.setText(
                        CurrencyFormatter.format(remaining, currencyCode) + " left"
                    );
                    binding.tvBudgetRemaining.setTextColor(orange);
                } else {
                    int green = ContextCompat.getColor(ctx, R.color.bw_secondary);
                    binding.pbBudgetCategory.setIndicatorColor(green);
                    binding.tvBudgetStatusPill.setText(String.format(Locale.US, "%.0f%% used", rawPct));
                    binding.tvBudgetStatusPill.setTextColor(green);
                    binding.tvBudgetStatusPill.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.bw_secondary_container))
                    );
                    binding.tvBudgetRemaining.setText(
                        CurrencyFormatter.format(remaining, currencyCode) + " remaining"
                    );
                    binding.tvBudgetRemaining.setTextColor(ContextCompat.getColor(ctx, R.color.bw_text_secondary));
                }
            }

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onConfigureBudget(row);
            });
        }
    }
}
