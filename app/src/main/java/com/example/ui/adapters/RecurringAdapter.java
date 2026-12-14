package com.example.ui.adapters;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.databinding.ItemRecurringBinding;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import java.util.ArrayList;
import java.util.List;

public class RecurringAdapter extends RecyclerView.Adapter<RecurringAdapter.ViewHolder> {

    public interface OnRecurringListener {
        void onEdit(RecurringExpenseEntity item);
        void onRecordNow(RecurringExpenseEntity item);
        void onDelete(RecurringExpenseEntity item);
    }

    private final List<RecurringExpenseEntity> items = new ArrayList<>();
    private final OnRecurringListener listener;
    private String currencyCode = "PHP";

    public RecurringAdapter(OnRecurringListener listener) {
        this.listener = listener;
    }

    public void submitList(List<RecurringExpenseEntity> newItems, String currencyCode) {
        this.items.clear();
        if (newItems != null) this.items.addAll(newItems);
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecurringBinding binding = ItemRecurringBinding.inflate(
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
        private final ItemRecurringBinding binding;

        ViewHolder(ItemRecurringBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(RecurringExpenseEntity item) {
            int color = CategoryCatalog.getCategoryColor(item.category);
            binding.ivRecurringCat.setImageResource(CategoryCatalog.getCategoryIcon(item.category));
            binding.ivRecurringCat.setImageTintList(ColorStateList.valueOf(color));
            binding.badgeRecurringCat.setBackgroundTintList(
                ColorStateList.valueOf((color & 0x00FFFFFF) | 0x22000000)
            );

            binding.tvRecurringName.setText(item.expenseName);
            binding.tvRecurringMeta.setText(
                item.frequency + " • Next due: " + DateUtils.formatShortDate(item.nextDueDate)
            );
            binding.tvRecurringAmount.setText(CurrencyFormatter.format(item.amount, currencyCode));

            binding.getRoot().setOnClickListener(v -> listener.onEdit(item));
            binding.btnRecordNow.setOnClickListener(v -> listener.onRecordNow(item));
            binding.btnDeleteRecurring.setOnClickListener(v -> listener.onDelete(item));
        }
    }
}
