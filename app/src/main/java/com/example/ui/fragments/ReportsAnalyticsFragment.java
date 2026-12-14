package com.example.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.R;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.FragmentReportsAnalyticsBinding;
import com.example.ui.BudgetWiseViewModel;
import com.example.ui.charts.ExpensePieChartView;
import com.example.ui.charts.IncomeExpenseBarChartView;
import com.example.ui.charts.SpendingTrendLineChartView;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReportsAnalyticsFragment extends Fragment {

    private FragmentReportsAnalyticsBinding binding;
    private BudgetWiseViewModel viewModel;

    private List<TransactionEntity> allTxs = Collections.emptyList();
    private String currencyCode = "PHP";
    private boolean isWeekly = false;

    @Nullable
    @Override
    public View onCreateView(
        @NonNull LayoutInflater inflater,
        @Nullable ViewGroup container,
        @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentReportsAnalyticsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(BudgetWiseViewModel.class);

        binding.toggleReportPeriod.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            isWeekly = (checkedId == R.id.btn_period_weekly);
            renderAnalytics();
        });

        viewModel.getCurrencyCode().observe(getViewLifecycleOwner(), code -> {
            currencyCode = code != null ? code : "PHP";
            renderAnalytics();
        });

        viewModel.getAllTransactions().observe(getViewLifecycleOwner(), list -> {
            allTxs = list != null ? list : Collections.emptyList();
            renderAnalytics();
        });
    }

    private void renderAnalytics() {
        if (binding == null) return;

        long periodStart;
        long periodEnd;
        if (isWeekly) {
            periodStart = DateUtils.getWeekStartMillis();
            periodEnd = System.currentTimeMillis();
        } else {
            int m = DateUtils.getCurrentMonth();
            int y = DateUtils.getCurrentYear();
            periodStart = DateUtils.getMonthStartMillis(m, y);
            periodEnd = DateUtils.getMonthEndMillis(m, y);
        }

        double periodIncome = 0;
        double periodExpense = 0;
        double needsSum = 0;
        double wantsSum = 0;
        Map<String, Double> catTotals = new HashMap<>();

        for (TransactionEntity tx : allTxs) {
            if (tx.transactionDate < periodStart || tx.transactionDate > periodEnd) continue;
            if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) {
                periodIncome += tx.amount;
            } else {
                periodExpense += tx.amount;
                Double prev = catTotals.get(tx.category);
                catTotals.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
                if (TransactionEntity.NW_NEEDS.equals(tx.needsOrWants)) {
                    needsSum += tx.amount;
                } else if (TransactionEntity.NW_WANTS.equals(tx.needsOrWants)) {
                    wantsSum += tx.amount;
                }
            }
        }

        double netSavings = periodIncome - periodExpense;
        binding.tvReportNetSavings.setText(CurrencyFormatter.format(netSavings, currencyCode));
        binding.tvReportNetSavings.setTextColor(
            ContextCompat.getColor(requireContext(), netSavings >= 0 ? R.color.bw_income : R.color.bw_expense)
        );
        binding.tvReportIncVsExp.setText(
            "In " + CurrencyFormatter.formatCompact(periodIncome, currencyCode)
                + " • Out " + CurrencyFormatter.formatCompact(periodExpense, currencyCode)
        );

        String topCat = "None";
        double topAmt = 0;
        for (Map.Entry<String, Double> e : catTotals.entrySet()) {
            if (e.getValue() > topAmt) {
                topAmt = e.getValue();
                topCat = e.getKey();
            }
        }
        binding.tvReportTopCat.setText(topCat);
        binding.tvReportTopCatAmount.setText(CurrencyFormatter.format(topAmt, currencyCode));

        // Needs vs Wants bar
        double nwTotal = needsSum + wantsSum;
        int needsPct = nwTotal > 0 ? (int) Math.round((needsSum / nwTotal) * 100.0) : 50;
        binding.pbNeedsRatio.setProgress(needsPct);
        binding.tvNeedsWantsSummary.setText(String.format(
            Locale.US,
            "Needs: %s (%d%%) • Wants: %s (%d%%)",
            CurrencyFormatter.format(needsSum, currencyCode),
            nwTotal > 0 ? needsPct : 0,
            CurrencyFormatter.format(wantsSum, currencyCode),
            nwTotal > 0 ? (100 - needsPct) : 0
        ));

        // Pie Chart
        List<ExpensePieChartView.Slice> slices = new ArrayList<>();
        for (Map.Entry<String, Double> e : catTotals.entrySet()) {
            slices.add(new ExpensePieChartView.Slice(
                e.getKey(), e.getValue(), CategoryCatalog.getCategoryColor(e.getKey())
            ));
        }
        slices.sort((a, b) -> Double.compare(b.value, a.value));
        binding.analyticsPieChart.setData(slices, currencyCode);

        // Bar Chart & Trend Chart
        if (isWeekly) {
            renderWeeklyCharts();
        } else {
            renderMonthlyCharts();
        }
    }

    private void renderWeeklyCharts() {
        // Last 4 weeks bar chart
        List<IncomeExpenseBarChartView.BarGroup> bars = new ArrayList<>();
        SimpleDateFormat weekFmt = new SimpleDateFormat("MMM d", Locale.getDefault());
        for (int w = 3; w >= 0; w--) {
            Calendar start = Calendar.getInstance();
            start.set(Calendar.DAY_OF_WEEK, start.getFirstDayOfWeek());
            start.add(Calendar.WEEK_OF_YEAR, -w);
            long sMs = DateUtils.getDayStartMillis(start.getTimeInMillis());
            Calendar end = (Calendar) start.clone();
            end.add(Calendar.DAY_OF_YEAR, 6);
            long eMs = DateUtils.getDayEndMillis(end.getTimeInMillis());

            double inc = 0;
            double exp = 0;
            for (TransactionEntity tx : allTxs) {
                if (tx.transactionDate >= sMs && tx.transactionDate <= eMs) {
                    if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) inc += tx.amount;
                    else exp += tx.amount;
                }
            }
            bars.add(new IncomeExpenseBarChartView.BarGroup(weekFmt.format(start.getTime()), inc, exp));
        }
        binding.analyticsBarChart.setData(bars, currencyCode);

        // Last 7 days daily spending trend
        List<SpendingTrendLineChartView.Point> trend = new ArrayList<>();
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEE", Locale.getDefault());
        for (int d = 6; d >= 0; d--) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, -d);
            long sMs = DateUtils.getDayStartMillis(cal.getTimeInMillis());
            long eMs = DateUtils.getDayEndMillis(cal.getTimeInMillis());
            double exp = 0;
            for (TransactionEntity tx : allTxs) {
                if (!TransactionEntity.TYPE_INCOME.equals(tx.transactionType)
                    && tx.transactionDate >= sMs && tx.transactionDate <= eMs) {
                    exp += tx.amount;
                }
            }
            trend.add(new SpendingTrendLineChartView.Point(dayFmt.format(cal.getTime()), exp));
        }
        binding.analyticsTrendChart.setData(trend, currencyCode);
    }

    private void renderMonthlyCharts() {
        // Last 4 months bar chart & 6 months trend
        List<IncomeExpenseBarChartView.BarGroup> bars = new ArrayList<>();
        List<SpendingTrendLineChartView.Point> trend = new ArrayList<>();
        SimpleDateFormat monthFmt = new SimpleDateFormat("MMM", Locale.getDefault());

        for (int i = 5; i >= 0; i--) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.MONTH, -i);
            int m = cal.get(Calendar.MONTH) + 1;
            int y = cal.get(Calendar.YEAR);
            long sMs = DateUtils.getMonthStartMillis(m, y);
            long eMs = DateUtils.getMonthEndMillis(m, y);

            double inc = 0;
            double exp = 0;
            for (TransactionEntity tx : allTxs) {
                if (tx.transactionDate >= sMs && tx.transactionDate <= eMs) {
                    if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) inc += tx.amount;
                    else exp += tx.amount;
                }
            }
            String label = monthFmt.format(cal.getTime());
            trend.add(new SpendingTrendLineChartView.Point(label, exp));
            if (i <= 3) {
                bars.add(new IncomeExpenseBarChartView.BarGroup(label, inc, exp));
            }
        }
        binding.analyticsBarChart.setData(bars, currencyCode);
        binding.analyticsTrendChart.setData(trend, currencyCode);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
