package com.example.ui.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.ItemTransactionBinding;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import java.util.ArrayList;
import java.util.List;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {

    public interface OnTransactionListener {
        void onEdit(TransactionEntity tx);
        void onDelete(TransactionEntity tx);
    }

    private final List<TransactionEntity> items = new ArrayList<>();
    private final OnTransactionListener listener;
    private final boolean showDeleteButton;
    private String currencyCode = "PHP";

    public TransactionAdapter(boolean showDeleteButton, OnTransactionListener listener) {
        this.showDeleteButton = showDeleteButton;
        this.listener = listener;
    }

    public void submitList(List<TransactionEntity> newItems, String currencyCode) {
        this.items.clear();
        if (newItems != null) this.items.addAll(newItems);
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTransactionBinding binding = ItemTransactionBinding.inflate(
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
        private final ItemTransactionBinding binding;

        ViewHolder(ItemTransactionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(TransactionEntity tx) {
            Context ctx = binding.getRoot().getContext();
            binding.tvTxTitle.setText(tx.title);
            binding.tvTxMeta.setText(tx.category + " • " + DateUtils.formatShortDate(tx.transactionDate));

            if (!TextUtils.isEmpty(tx.description)) {
                binding.tvTxDesc.setVisibility(View.VISIBLE);
                binding.tvTxDesc.setText(tx.description);
            } else {
                binding.tvTxDesc.setVisibility(View.GONE);
            }

            boolean isIncome = TransactionEntity.TYPE_INCOME.equals(tx.transactionType);
            int catColor = CategoryCatalog.getCategoryColor(tx.category);
            binding.ivCategoryIcon.setImageResource(CategoryCatalog.getCategoryIcon(tx.category));
            binding.ivCategoryIcon.setImageTintList(ColorStateList.valueOf(catColor));
            binding.badgeBg.setBackgroundTintList(
                ColorStateList.valueOf((catColor & 0x00FFFFFF) | 0x22000000)
            );

            String formatted = CurrencyFormatter.format(tx.amount, currencyCode);
            if (isIncome) {
                binding.tvTxAmount.setText("+" + formatted);
                binding.tvTxAmount.setTextColor(ContextCompat.getColor(ctx, R.color.bw_income));
                binding.tvTxNwBadge.setVisibility(View.GONE);
            } else {
                binding.tvTxAmount.setText("-" + formatted);
                binding.tvTxAmount.setTextColor(ContextCompat.getColor(ctx, R.color.bw_expense));

                if (TransactionEntity.NW_NEEDS.equals(tx.needsOrWants)) {
                    binding.tvTxNwBadge.setVisibility(View.VISIBLE);
                    binding.tvTxNwBadge.setText("Need");
                    binding.tvTxNwBadge.setTextColor(ContextCompat.getColor(ctx, R.color.bw_needs));
                    binding.tvTxNwBadge.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.bw_needs_bg))
                    );
                } else if (TransactionEntity.NW_WANTS.equals(tx.needsOrWants)) {
                    binding.tvTxNwBadge.setVisibility(View.VISIBLE);
                    binding.tvTxNwBadge.setText("Want");
                    binding.tvTxNwBadge.setTextColor(ContextCompat.getColor(ctx, R.color.bw_wants));
                    binding.tvTxNwBadge.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.bw_wants_bg))
                    );
                } else {
                    binding.tvTxNwBadge.setVisibility(View.GONE);
                }
            }

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onEdit(tx);
            });

            if (showDeleteButton) {
                binding.btnTxDelete.setVisibility(View.VISIBLE);
                binding.btnTxDelete.setOnClickListener(v -> {
                    if (listener != null) listener.onDelete(tx);
                });
            } else {
                binding.btnTxDelete.setVisibility(View.GONE);
            }
        }
    }
}
