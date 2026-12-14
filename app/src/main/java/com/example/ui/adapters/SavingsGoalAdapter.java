package com.example.ui.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.databinding.ItemSavingsGoalBinding;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SavingsGoalAdapter extends RecyclerView.Adapter<SavingsGoalAdapter.ViewHolder> {

    public interface OnGoalListener {
        void onEdit(SavingsGoalEntity goal);
        void onAddFunds(SavingsGoalEntity goal);
        void onDelete(SavingsGoalEntity goal);
    }

    private final List<SavingsGoalEntity> items = new ArrayList<>();
    private final OnGoalListener listener;
    private String currencyCode = "PHP";

    public SavingsGoalAdapter(OnGoalListener listener) {
        this.listener = listener;
    }

    public void submitList(List<SavingsGoalEntity> newItems, String currencyCode) {
        this.items.clear();
        if (newItems != null) this.items.addAll(newItems);
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSavingsGoalBinding binding = ItemSavingsGoalBinding.inflate(
            LayoutInflater.from(parent.getContext()), parent, false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSavingsGoalBinding binding;

        ViewHolder(ItemSavingsGoalBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SavingsGoalEntity goal) {
            Context ctx = binding.getRoot().getContext();
            binding.tvGoalName.setText(goal.goalName);

            int daysLeft = DateUtils.daysBetween(System.currentTimeMillis(), goal.targetDate);
            String dateLabel = "Target: " + DateUtils.formatDate(goal.targetDate)
                + (daysLeft >= 0 ? " (" + daysLeft + "d left)" : " (Past target)");
            binding.tvGoalTargetDate.setText(dateLabel);

            double pctRaw = goal.targetAmount > 0 ? (goal.currentAmount / goal.targetAmount) * 100.0 : 0.0;
            int pct = (int) Math.min(100, Math.round(pctRaw));
            binding.pbGoal.setProgress(pct);
            binding.tvGoalPct.setText(String.format(Locale.US, "%.0f%%", Math.min(100.0, pctRaw)));

            boolean completed = goal.targetAmount > 0 && goal.currentAmount >= goal.targetAmount;
            int color = ContextCompat.getColor(ctx, completed ? R.color.bw_income : R.color.bw_secondary);
            binding.pbGoal.setIndicatorColor(color);
            binding.tvGoalPct.setTextColor(color);
            binding.tvGoalPct.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(
                    ctx, completed ? R.color.bw_income_bg : R.color.bw_secondary_container
                ))
            );

            binding.tvGoalAmounts.setText(
                CurrencyFormatter.format(goal.currentAmount, currencyCode)
                    + " / " + CurrencyFormatter.format(goal.targetAmount, currencyCode)
            );

            binding.getRoot().setOnClickListener(v -> listener.onEdit(goal));
            binding.btnGoalAddFunds.setOnClickListener(v -> listener.onAddFunds(goal));
            binding.btnGoalDelete.setOnClickListener(v -> listener.onDelete(goal));
        }
    }
}
