package com.example.ui.fragments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.R;
import com.example.data.PreferenceManager;
import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.NoSpendChallengeEntity;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.FragmentDashboardBinding;
import com.example.ui.AddEditTransactionActivity;
import com.example.ui.BudgetWiseViewModel;
import com.example.ui.LoginActivity;
import com.example.ui.MainActivity;
import com.example.ui.RecurringExpensesActivity;
import com.example.ui.adapters.TransactionAdapter;
import com.example.ui.charts.ExpensePieChartView;
import com.example.ui.charts.IncomeExpenseBarChartView;
import com.example.utils.CategoryCatalog;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.example.utils.FinancialHealthCalculator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DashboardFragment extends Fragment {

    private static final String MASKED_AMOUNT = "••••••";

    private FragmentDashboardBinding binding;
    private BudgetWiseViewModel viewModel;
    private TransactionAdapter recentAdapter;
    private PreferenceManager pref;

    private List<TransactionEntity> cachedTxs = Collections.emptyList();
    private List<BudgetEntity> cachedSelectedBudgets = Collections.emptyList();
    private List<SavingsGoalEntity> cachedGoals = Collections.emptyList();
    private List<RecurringExpenseEntity> cachedRecurring = Collections.emptyList();
    private NoSpendChallengeEntity cachedChallenge = null;

    private BudgetWiseViewModel.MonthYear selectedMonth =
        new BudgetWiseViewModel.MonthYear(DateUtils.getCurrentMonth(), DateUtils.getCurrentYear());
    private String currencyCode = "PHP";
    private boolean balanceHidden = false;
    private boolean overviewWeekly = false;
    private FinancialHealthCalculator.FinancialHealthReport lastHealthReport;

    @Nullable
    @Override
    public View onCreateView(
        @NonNull LayoutInflater inflater,
        @Nullable ViewGroup container,
        @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(BudgetWiseViewModel.class);
        pref = viewModel.getRepository().getPreferenceManager();
        balanceHidden = pref.isBalanceHidden();
        updateBalanceVisibilityIcon();

        recentAdapter = new TransactionAdapter(false, new TransactionAdapter.OnTransactionListener() {
            @Override
            public void onEdit(TransactionEntity tx) {
                Intent i = new Intent(requireContext(), AddEditTransactionActivity.class);
                i.putExtra(AddEditTransactionActivity.EXTRA_TX_ID, tx.transactionId);
                startActivity(i);
            }

            @Override
            public void onDelete(TransactionEntity tx) {
            }
        });

        binding.rvRecentTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRecentTransactions.setAdapter(recentAdapter);

        // Month selector & balance privacy toggle
        binding.btnToggleBalance.setOnClickListener(v -> {
            balanceHidden = !balanceHidden;
            pref.setBalanceHidden(balanceHidden);
            updateBalanceVisibilityIcon();
            renderDashboard();
        });
        binding.btnPrevMonth.setOnClickListener(v -> viewModel.shiftBudgetMonth(-1));
        binding.btnNextMonth.setOnClickListener(v -> viewModel.shiftBudgetMonth(1));

        // Daily limit quick setup
        binding.btnSetDailyBudget.setOnClickListener(v -> showQuickSetMonthlyBudgetDialog());

        // 4 Quick Actions
        binding.btnQuickAddIncome.setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), AddEditTransactionActivity.class);
            i.putExtra(AddEditTransactionActivity.EXTRA_INITIAL_TYPE, TransactionEntity.TYPE_INCOME);
            startActivity(i);
        });
        binding.btnQuickAddExpense.setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), AddEditTransactionActivity.class);
            i.putExtra(AddEditTransactionActivity.EXTRA_INITIAL_TYPE, TransactionEntity.TYPE_EXPENSE);
            startActivity(i);
        });
        binding.btnQuickTransfer.setOnClickListener(v -> showTransferMoneyDialog());
        binding.btnQuickReports.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.nav_analytics);
            }
        });

        // Weekly vs Monthly Financial Overview toggle
        binding.toggleOverviewPeriod.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                overviewWeekly = (checkedId == R.id.btn_overview_weekly);
                renderFinancialOverview();
            }
        });

        // Recurring & Recent Transactions navigation
        binding.btnManageRecurring.setOnClickListener(v ->
            startActivity(new Intent(requireContext(), RecurringExpensesActivity.class))
        );
        binding.btnSeeAllTransactions.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.nav_history);
            }
        });

        binding.cardHealthScore.setOnClickListener(v -> showHealthExplanationDialog());
        binding.cardNoSpend.setOnClickListener(v -> showNoSpendChallengeDialog());

        if (viewModel.isGuest()) {
            binding.cardGuestBanner.setVisibility(View.VISIBLE);
            binding.btnGuestCreateAccount.setOnClickListener(v -> {
                Intent i = new Intent(requireContext(), LoginActivity.class);
                i.putExtra(LoginActivity.EXTRA_UPGRADE_GUEST, true);
                startActivity(i);
            });
        } else {
            binding.cardGuestBanner.setVisibility(View.GONE);
        }

        // LiveData observers
        viewModel.getCurrencyCode().observe(getViewLifecycleOwner(), code -> {
            currencyCode = code != null ? code : "PHP";
            renderDashboard();
        });
        viewModel.getSelectedBudgetMonth().observe(getViewLifecycleOwner(), my -> {
            if (my != null) {
                selectedMonth = my;
                binding.tvMonthBadge.setText(
                    DateUtils.formatShortMonth(my.month, my.year) + " " + my.year
                );
                renderDashboard();
            }
        });
        viewModel.getAllTransactions().observe(getViewLifecycleOwner(), list -> {
            cachedTxs = list != null ? list : Collections.emptyList();
            if (binding != null) binding.pbDashboardLoading.setVisibility(View.GONE);
            renderDashboard();
        });
        viewModel.getSelectedMonthBudgets().observe(getViewLifecycleOwner(), list -> {
            cachedSelectedBudgets = list != null ? list : Collections.emptyList();
            renderDashboard();
        });
        viewModel.getSavingsGoals().observe(getViewLifecycleOwner(), list -> {
            cachedGoals = list != null ? list : Collections.emptyList();
            renderDashboard();
        });
        viewModel.getRecurringExpenses().observe(getViewLifecycleOwner(), list -> {
            cachedRecurring = list != null ? list : Collections.emptyList();
            renderRecurringSection();
        });
        viewModel.getActiveChallenge().observe(getViewLifecycleOwner(), challenge -> {
            cachedChallenge = challenge;
            renderChallenge();
            renderHealthScore();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            renderRecurringSection();
        }
    }

    private void updateBalanceVisibilityIcon() {
        if (binding == null) return;
        binding.btnToggleBalance.setImageResource(
            balanceHidden ? R.drawable.ic_visibility_off : R.drawable.ic_visibility
        );
    }

    private String displayMoney(double amount) {
        return balanceHidden ? MASKED_AMOUNT : CurrencyFormatter.format(amount, currencyCode);
    }

    private void renderDashboard() {
        if (binding == null) return;

        int selMonth = selectedMonth.month;
        int selYear = selectedMonth.year;
        int prevMonth = DateUtils.getPreviousMonth(selMonth);
        int prevYear = DateUtils.getPreviousYear(selMonth, selYear);

        long selStart = DateUtils.getMonthStartMillis(selMonth, selYear);
        long selEnd = DateUtils.getMonthEndMillis(selMonth, selYear);
        long prevStart = DateUtils.getMonthStartMillis(prevMonth, prevYear);
        long prevEnd = DateUtils.getMonthEndMillis(prevMonth, prevYear);
        long todayStart = DateUtils.getDayStartMillis(System.currentTimeMillis());
        long todayEnd = DateUtils.getDayEndMillis(System.currentTimeMillis());

        double totalAllIncome = 0;
        double totalAllExpense = 0;
        double selIncome = 0;
        double selExpense = 0;
        double prevIncome = 0;
        double prevExpense = 0;
        double todayExpense = 0;

        List<TransactionEntity> selMonthTxs = new ArrayList<>();
        Map<String, Double> selCatExpenses = new HashMap<>();

        for (TransactionEntity tx : cachedTxs) {
            boolean isIncome = TransactionEntity.TYPE_INCOME.equals(tx.transactionType);
            if (isIncome) {
                totalAllIncome += tx.amount;
            } else {
                totalAllExpense += tx.amount;
            }

            if (tx.transactionDate >= selStart && tx.transactionDate <= selEnd) {
                selMonthTxs.add(tx);
                if (isIncome) {
                    selIncome += tx.amount;
                } else {
                    selExpense += tx.amount;
                    Double prev = selCatExpenses.get(tx.category);
                    selCatExpenses.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
                }
            }

            if (tx.transactionDate >= prevStart && tx.transactionDate <= prevEnd) {
                if (isIncome) {
                    prevIncome += tx.amount;
                } else {
                    prevExpense += tx.amount;
                }
            }

            if (!isIncome && tx.transactionDate >= todayStart && tx.transactionDate <= todayEnd) {
                todayExpense += tx.amount;
            }
        }

        double availableBalance = totalAllIncome - totalAllExpense;
        binding.tvTotalBalance.setText(displayMoney(availableBalance));
        binding.tvMonthlyIncome.setText(displayMoney(selIncome));
        binding.tvMonthlyExpenses.setText(displayMoney(selExpense));

        // Previous month comparison badge
        String prevShort = DateUtils.formatShortMonth(prevMonth, prevYear);
        if (prevExpense <= 0 && prevIncome <= 0) {
            binding.tvPrevMonthComparison.setText("No prior " + prevShort + " activity to compare");
            binding.tvPrevMonthComparison.setTextColor(ContextCompat.getColor(requireContext(), R.color.bw_text_on_primary_muted));
            binding.tvPrevMonthComparison.setBackgroundTintList(ColorStateList.valueOf(0x22FFFFFF));
        } else if (prevExpense > 0) {
            double diffPct = ((selExpense - prevExpense) / prevExpense) * 100.0;
            String arrow = diffPct <= 0 ? "▼ " : "▲ ";
            binding.tvPrevMonthComparison.setText(String.format(
                Locale.US,
                "%sSpending %.1f%% vs %s",
                arrow,
                Math.abs(diffPct),
                prevShort
            ));
            boolean improved = diffPct <= 0;
            binding.tvPrevMonthComparison.setTextColor(
                ContextCompat.getColor(requireContext(), improved ? R.color.auth_accent_green : R.color.bw_warning)
            );
            binding.tvPrevMonthComparison.setBackgroundTintList(
                ColorStateList.valueOf(improved ? 0x2620C997 : 0x26FBBF24)
            );
        } else {
            double netSel = selIncome - selExpense;
            double netPrev = prevIncome - prevExpense;
            double delta = netSel - netPrev;
            String prefix = delta >= 0 ? "▲ +" : "▼ ";
            binding.tvPrevMonthComparison.setText(
                prefix + CurrencyFormatter.formatCompact(Math.abs(delta), currencyCode) + " net vs " + prevShort
            );
        }

        // Monthly budget & Daily Spending Limit
        double overallBudget = 0;
        double categorySum = 0;
        for (BudgetEntity b : cachedSelectedBudgets) {
            if (BudgetEntity.CATEGORY_OVERALL.equals(b.category)) {
                overallBudget = b.budgetAmount;
            } else {
                categorySum += b.budgetAmount;
            }
        }
        double effectiveBudget = overallBudget > 0 ? overallBudget : categorySum;
        boolean isCurrentMonth = (selMonth == DateUtils.getCurrentMonth() && selYear == DateUtils.getCurrentYear());
        int divisorDays = isCurrentMonth
            ? DateUtils.getDaysRemainingInCurrentMonth()
            : DateUtils.getDaysInMonth(selMonth, selYear);

        if (effectiveBudget > 0) {
            double remaining = effectiveBudget - selExpense;
            binding.tvRemainingBudget.setText(balanceHidden ? MASKED_AMOUNT : CurrencyFormatter.format(remaining, currencyCode));
            binding.tvRemainingBudget.setTextColor(
                remaining < 0
                    ? ContextCompat.getColor(requireContext(), R.color.bw_expense)
                    : ContextCompat.getColor(requireContext(), R.color.white)
            );

            double dailyLimit = isCurrentMonth
                ? Math.max(0.0, (remaining + todayExpense) / divisorDays)
                : (effectiveBudget / divisorDays);
            double remainingToday = Math.max(0.0, dailyLimit - todayExpense);
            int dailyPct = dailyLimit > 0
                ? (int) Math.min(100, Math.round((todayExpense / dailyLimit) * 100.0))
                : (todayExpense > 0 ? 100 : 0);

            binding.tvDailyLimitValue.setText(
                balanceHidden ? MASKED_AMOUNT : (CurrencyFormatter.format(dailyLimit, currencyCode) + " / day")
            );
            binding.pbDailyLimit.setProgress(dailyPct);
            binding.tvDailyLimitSub.setText(String.format(
                Locale.US,
                "Remaining today: %s • Spent today: %s",
                balanceHidden ? MASKED_AMOUNT : CurrencyFormatter.format(remainingToday, currencyCode),
                balanceHidden ? MASKED_AMOUNT : CurrencyFormatter.format(todayExpense, currencyCode)
            ));

            if (dailyLimit <= 0 || todayExpense >= dailyLimit) {
                binding.pbDailyLimit.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_expense));
                binding.tvDailyWarningBadge.setVisibility(View.VISIBLE);
                binding.tvDailyWarningBadge.setText("Limit Reached");
                binding.tvDailyWarningBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.bw_expense));
                binding.tvDailyWarningBadge.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.bw_expense_bg))
                );
            } else if (dailyPct >= 80) {
                binding.pbDailyLimit.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_warning));
                binding.tvDailyWarningBadge.setVisibility(View.VISIBLE);
                binding.tvDailyWarningBadge.setText("Near Limit (" + dailyPct + "%)");
                binding.tvDailyWarningBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.bw_warning));
                binding.tvDailyWarningBadge.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.bw_warning_bg))
                );
            } else {
                binding.pbDailyLimit.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_secondary));
                binding.tvDailyWarningBadge.setVisibility(View.GONE);
            }
        } else {
            binding.tvRemainingBudget.setText("Not Set");
            binding.tvRemainingBudget.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            binding.tvDailyLimitValue.setText("Set a monthly budget to unlock");
            binding.pbDailyLimit.setProgress(0);
            binding.pbDailyLimit.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.bw_secondary));
            binding.tvDailyLimitSub.setText("Spent today: " + displayMoney(todayExpense));
            binding.tvDailyWarningBadge.setVisibility(View.GONE);
        }

        // Smart Alert Banner
        renderSmartAlertBanner(selExpense, selCatExpenses);

        // Financial Overview (Bar + Category Pie)
        renderFinancialOverview();

        // Recent transactions (top 5)
        List<TransactionEntity> recent = cachedTxs.size() > 5 ? cachedTxs.subList(0, 5) : cachedTxs;
        recentAdapter.submitList(recent, currencyCode);
        binding.cardEmptyRecent.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);

        // Health Score & No-Spend Challenge
        lastHealthReport = FinancialHealthCalculator.calculate(
            selIncome, selExpense, selMonthTxs, cachedSelectedBudgets, cachedGoals, cachedChallenge
        );
        renderHealthScore();
        renderChallenge();
        renderRecurringSection();
    }

    private void renderFinancialOverview() {
        if (binding == null) return;

        double periodIncome = 0;
        double periodExpense = 0;
        Map<String, Double> catExpenses = new HashMap<>();
        List<IncomeExpenseBarChartView.BarGroup> barGroups = new ArrayList<>();

        if (overviewWeekly) {
            // Rolling 7 days grouped day-by-day
            long weekStart = DateUtils.getRollingDaysStartMillis(7);
            long weekEnd = DateUtils.getDayEndMillis(System.currentTimeMillis());

            Map<Long, double[]> dailyTotals = new HashMap<>();
            for (TransactionEntity tx : cachedTxs) {
                if (tx.transactionDate >= weekStart && tx.transactionDate <= weekEnd) {
                    long dayKey = DateUtils.getDayStartMillis(tx.transactionDate);
                    double[] pair = dailyTotals.get(dayKey);
                    if (pair == null) {
                        pair = new double[]{0.0, 0.0};
                        dailyTotals.put(dayKey, pair);
                    }
                    if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) {
                        periodIncome += tx.amount;
                        pair[0] += tx.amount;
                    } else {
                        periodExpense += tx.amount;
                        pair[1] += tx.amount;
                        Double prev = catExpenses.get(tx.category);
                        catExpenses.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
                    }
                }
            }

            SimpleDateFormat dayFmt = new SimpleDateFormat("EEE", Locale.getDefault());
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(weekStart);
            for (int i = 0; i < 7; i++) {
                long dayKey = DateUtils.getDayStartMillis(cal.getTimeInMillis());
                double[] pair = dailyTotals.get(dayKey);
                barGroups.add(new IncomeExpenseBarChartView.BarGroup(
                    dayFmt.format(new Date(dayKey)),
                    pair != null ? pair[0] : 0.0,
                    pair != null ? pair[1] : 0.0
                ));
                cal.add(Calendar.DAY_OF_YEAR, 1);
            }
        } else {
            // Selected month + previous 3 months comparison
            int m = selectedMonth.month;
            int y = selectedMonth.year;
            long selStart = DateUtils.getMonthStartMillis(m, y);
            long selEnd = DateUtils.getMonthEndMillis(m, y);

            for (TransactionEntity tx : cachedTxs) {
                if (tx.transactionDate >= selStart && tx.transactionDate <= selEnd) {
                    if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) {
                        periodIncome += tx.amount;
                    } else {
                        periodExpense += tx.amount;
                        Double prev = catExpenses.get(tx.category);
                        catExpenses.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
                    }
                }
            }

            // Build 4-month bars ending at selectedMonth
            int[] months = new int[4];
            int[] years = new int[4];
            int cm = m;
            int cy = y;
            for (int i = 3; i >= 0; i--) {
                months[i] = cm;
                years[i] = cy;
                int pm = DateUtils.getPreviousMonth(cm);
                int py = DateUtils.getPreviousYear(cm, cy);
                cm = pm;
                cy = py;
            }
            for (int i = 0; i < 4; i++) {
                long ms = DateUtils.getMonthStartMillis(months[i], years[i]);
                long me = DateUtils.getMonthEndMillis(months[i], years[i]);
                double mInc = 0;
                double mExp = 0;
                for (TransactionEntity tx : cachedTxs) {
                    if (tx.transactionDate >= ms && tx.transactionDate <= me) {
                        if (TransactionEntity.TYPE_INCOME.equals(tx.transactionType)) {
                            mInc += tx.amount;
                        } else {
                            mExp += tx.amount;
                        }
                    }
                }
                barGroups.add(new IncomeExpenseBarChartView.BarGroup(
                    DateUtils.formatShortMonth(months[i], years[i]),
                    mInc,
                    mExp
                ));
            }
        }

        double netFlow = periodIncome - periodExpense;
        binding.tvOverviewIncome.setText(displayMoney(periodIncome));
        binding.tvOverviewExpense.setText(displayMoney(periodExpense));
        binding.tvOverviewNet.setText(displayMoney(netFlow));
        binding.tvOverviewNet.setTextColor(
            ContextCompat.getColor(requireContext(), netFlow >= 0 ? R.color.bw_secondary : R.color.bw_expense)
        );

        binding.barChartOverview.setData(barGroups, currencyCode);

        List<ExpensePieChartView.Slice> slices = new ArrayList<>();
        for (Map.Entry<String, Double> entry : catExpenses.entrySet()) {
            slices.add(new ExpensePieChartView.Slice(
                entry.getKey(),
                entry.getValue(),
                CategoryCatalog.getCategoryColor(entry.getKey())
            ));
        }
        slices.sort((a, b) -> Double.compare(b.value, a.value));
        binding.pieChartDashboard.setData(slices, currencyCode);
    }

    private void renderSmartAlertBanner(double monthExpense, Map<String, Double> catExpenses) {
        String exceededTitle = null;
        String exceededMsg = null;
        String warnTitle = null;
        String warnMsg = null;

        for (BudgetEntity b : cachedSelectedBudgets) {
            if (b.budgetAmount <= 0) continue;
            double spent = BudgetEntity.CATEGORY_OVERALL.equals(b.category)
                ? monthExpense
                : (catExpenses.containsKey(b.category) ? catExpenses.get(b.category) : 0.0);
            double pct = (spent / b.budgetAmount) * 100.0;
            String label = BudgetEntity.CATEGORY_OVERALL.equals(b.category) ? "Monthly Budget" : b.category;

            if (pct >= 100.0) {
                exceededTitle = label + " Exceeded (" + Math.round(pct) + "%)";
                exceededMsg = "Spent " + CurrencyFormatter.format(spent, currencyCode)
                    + " of " + CurrencyFormatter.format(b.budgetAmount, currencyCode) + " limit.";
                break;
            } else if (pct >= 80.0 && warnTitle == null) {
                warnTitle = "Approaching " + label + " Limit (" + Math.round(pct) + "%)";
                warnMsg = CurrencyFormatter.format(b.budgetAmount - spent, currencyCode) + " remaining for this month.";
            }
        }

        if (exceededTitle != null) {
            binding.cardSmartAlert.setVisibility(View.VISIBLE);
            binding.cardSmartAlert.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bw_expense_bg));
            binding.cardSmartAlert.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.bw_expense));
            binding.ivAlertIcon.setImageTintList(
                ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.bw_expense))
            );
            binding.tvAlertTitle.setText(exceededTitle);
            binding.tvAlertMessage.setText(exceededMsg);
        } else if (warnTitle != null) {
            binding.cardSmartAlert.setVisibility(View.VISIBLE);
            binding.cardSmartAlert.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bw_warning_bg));
            binding.cardSmartAlert.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.bw_warning));
            binding.ivAlertIcon.setImageTintList(
                ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.bw_warning))
            );
            binding.tvAlertTitle.setText(warnTitle);
            binding.tvAlertMessage.setText(warnMsg);
        } else {
            binding.cardSmartAlert.setVisibility(View.GONE);
        }
    }

    private void renderHealthScore() {
        if (binding == null || lastHealthReport == null) return;
        binding.tvHealthScoreNum.setText(String.valueOf(lastHealthReport.totalScore));
        binding.pbHealthScore.setProgress(lastHealthReport.totalScore);
        binding.tvHealthGrade.setText(lastHealthReport.gradeLabel);

        int colorRes = lastHealthReport.totalScore >= 75
            ? R.color.bw_income
            : (lastHealthReport.totalScore >= 50 ? R.color.bw_warning : R.color.bw_expense);
        int bgRes = lastHealthReport.totalScore >= 75
            ? R.color.bw_secondary_container
            : (lastHealthReport.totalScore >= 50 ? R.color.bw_warning_bg : R.color.bw_expense_bg);

        int color = ContextCompat.getColor(requireContext(), colorRes);
        binding.tvHealthScoreNum.setTextColor(color);
        binding.pbHealthScore.setIndicatorColor(color);
        binding.tvHealthGrade.setTextColor(color);
        binding.tvHealthGrade.setBackgroundTintList(
            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), bgRes))
        );

        binding.tvHealthExplanationShort.setText(String.format(
            Locale.US,
            "Savings %d/30 • Budgets %d/30 • Needs/Wants %d/20 • Goals %d/20",
            lastHealthReport.savingsScore,
            lastHealthReport.budgetScore,
            lastHealthReport.needsWantsScore,
            lastHealthReport.goalsHabitScore
        ));

        if (!lastHealthReport.recommendations.isEmpty()) {
            binding.tvHealthRecommendation.setText(lastHealthReport.recommendations.get(0));
        }
    }

    private void renderChallenge() {
        if (binding == null) return;
        if (cachedChallenge == null || !cachedChallenge.isActive) {
            binding.tvChallengeTitle.setText(R.string.no_spend_challenge);
            binding.tvChallengeProgress.setText("Start a challenge to avoid impulse 'Wants' buys");
            binding.tvChallengeStreakBadge.setText("0d Streak");
            binding.pbChallenge.setProgress(0);
            binding.tvChallengeSub.setText("Tap to set target days (3d, 7d, 14d, or 30d)");
            updateMilestoneChips(0);
            return;
        }

        long now = System.currentTimeMillis();
        long startDay = DateUtils.getDayStartMillis(cachedChallenge.startDate);
        long todayDay = DateUtils.getDayStartMillis(now);
        int elapsedDays = Math.max(1, DateUtils.daysBetween(startDay, todayDay) + 1);
        int target = Math.max(1, cachedChallenge.targetDays);
        int cappedDays = Math.min(target, elapsedDays);

        // Identify days since challenge start that had a "Wants" expense
        Set<Long> wantDays = new HashSet<>();
        int wantsCount = 0;
        for (TransactionEntity tx : cachedTxs) {
            if (TransactionEntity.TYPE_EXPENSE.equals(tx.transactionType)
                && TransactionEntity.NW_WANTS.equals(tx.needsOrWants)
                && tx.transactionDate >= startDay
                && tx.transactionDate <= now) {
                wantsCount++;
                wantDays.add(DateUtils.getDayStartMillis(tx.transactionDate));
            }
        }

        // Compute consecutive clean days backwards from today up to startDay
        int consecutiveClean = 0;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(todayDay);
        while (cal.getTimeInMillis() >= startDay) {
            long dKey = DateUtils.getDayStartMillis(cal.getTimeInMillis());
            if (wantDays.contains(dKey)) {
                break;
            }
            consecutiveClean++;
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }

        int pct = Math.min(100, (int) Math.round((consecutiveClean * 100.0) / target));
        binding.tvChallengeTitle.setText(cachedChallenge.title);
        binding.pbChallenge.setProgress(pct);
        binding.tvChallengeStreakBadge.setText(consecutiveClean + "d Streak");

        if (consecutiveClean >= target) {
            binding.tvChallengeProgress.setText("Milestone Reached! " + cappedDays + " / " + target + " days");
            binding.tvChallengeSub.setText("Amazing discipline! Tap to renew or extend challenge");
        } else if (wantsCount > 0) {
            binding.tvChallengeProgress.setText("Day " + cappedDays + " of " + target + " • Current clean streak: " + consecutiveClean + "d");
            binding.tvChallengeSub.setText(wantsCount + " 'Want' expense(s) logged since start • Tap to manage");
        } else {
            binding.tvChallengeProgress.setText("Day " + cappedDays + " of " + target + " • Zero 'Wants' spent!");
            binding.tvChallengeSub.setText("Keep your clean streak going • Tap to customize");
        }

        updateMilestoneChips(consecutiveClean);
    }

    private void updateMilestoneChips(int streakDays) {
        styleMilestoneChip(binding.tvMilestone3, streakDays >= 3);
        styleMilestoneChip(binding.tvMilestone7, streakDays >= 7);
        styleMilestoneChip(binding.tvMilestone14, streakDays >= 14);
        styleMilestoneChip(binding.tvMilestone30, streakDays >= 30);
    }

    private void styleMilestoneChip(TextView chip, boolean unlocked) {
        if (unlocked) {
            chip.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.bw_secondary_container)));
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.bw_secondary));
        } else {
            chip.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.bw_surface_variant)));
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.bw_text_secondary));
        }
    }

    private void renderRecurringSection() {
        if (binding == null) return;
        binding.llUpcomingRecurring.removeAllViews();

        List<RecurringExpenseEntity> activeBills = new ArrayList<>();
        double monthlyEst = 0;
        for (RecurringExpenseEntity r : cachedRecurring) {
            if (!r.isActive) continue;
            activeBills.add(r);
            if (RecurringExpenseEntity.FREQ_WEEKLY.equals(r.frequency)) {
                monthlyEst += r.amount * 4.33;
            } else if (RecurringExpenseEntity.FREQ_YEARLY.equals(r.frequency)) {
                monthlyEst += r.amount / 12.0;
            } else {
                monthlyEst += r.amount;
            }
        }

        boolean alertsOn = pref != null && pref.areNotificationsEnabled();
        binding.tvRecurringReminderStatus.setText(
            (alertsOn ? "Reminders active" : "Reminders muted in Settings")
                + " • Auto-logs due bills on launch"
        );

        if (activeBills.isEmpty()) {
            binding.tvRecurringSummary.setText("Rent, internet, electricity & subscriptions");
            binding.tvEmptyRecurring.setVisibility(View.VISIBLE);
            return;
        }

        binding.tvEmptyRecurring.setVisibility(View.GONE);
        binding.tvRecurringSummary.setText(
            activeBills.size() + " active bill(s) • ~" + displayMoney(monthlyEst) + "/mo"
        );

        activeBills.sort((a, b) -> Long.compare(a.nextDueDate, b.nextDueDate));
        int limit = Math.min(3, activeBills.size());
        long now = System.currentTimeMillis();
        long threeDaysAhead = now + 3L * 24L * 60L * 60L * 1000L;
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (int i = 0; i < limit; i++) {
            RecurringExpenseEntity item = activeBills.get(i);
            View row = inflater.inflate(R.layout.item_dashboard_recurring, binding.llUpcomingRecurring, false);
            TextView tvName = row.findViewById(R.id.tv_rec_item_name);
            TextView tvDue = row.findViewById(R.id.tv_rec_item_due);
            TextView tvAmt = row.findViewById(R.id.tv_rec_item_amount);
            MaterialButton btnPay = row.findViewById(R.id.btn_rec_item_log);

            tvName.setText(item.expenseName);
            boolean dueSoon = item.nextDueDate <= threeDaysAhead;
            tvDue.setText("Due " + DateUtils.formatShortDate(item.nextDueDate) + " • " + item.frequency
                + (dueSoon ? " (Due Soon)" : ""));
            tvDue.setTextColor(ContextCompat.getColor(
                requireContext(),
                dueSoon ? R.color.bw_warning : R.color.bw_text_secondary
            ));
            tvAmt.setText(displayMoney(item.amount));

            btnPay.setOnClickListener(v ->
                viewModel.getRepository().recordRecurringNow(item, alert -> {
                    String msg = alert != null ? alert : ("Recorded " + item.expenseName + "!");
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                })
            );
            row.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), RecurringExpensesActivity.class))
            );
            binding.llUpcomingRecurring.addView(row);
        }
    }

    private void showQuickSetMonthlyBudgetDialog() {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        double currentOverall = 0;
        for (BudgetEntity b : cachedSelectedBudgets) {
            if (BudgetEntity.CATEGORY_OVERALL.equals(b.category)) {
                currentOverall = b.budgetAmount;
                break;
            }
        }

        TextInputLayout til = new TextInputLayout(requireContext());
        til.setHint("Overall Budget for " + DateUtils.formatMonthYear(selectedMonth.month, selectedMonth.year)
            + " (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText et = new TextInputEditText(requireContext());
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (currentOverall > 0) et.setText(String.valueOf(currentOverall));
        til.addView(et);
        container.addView(til);

        new MaterialAlertDialogBuilder(requireContext())
            .setTitle("Set Monthly Spending Limit")
            .setMessage("Your Daily Spending Limit is calculated automatically from this monthly budget.")
            .setView(container)
            .setNeutralButton("All Budgets", (d, w) -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).switchToTab(R.id.nav_budgets);
                }
            })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                String raw = et.getText() != null ? et.getText().toString().trim() : "";
                double amount;
                try {
                    amount = Double.parseDouble(raw);
                } catch (NumberFormatException e) {
                    Toast.makeText(requireContext(), "Enter a valid positive amount.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (amount <= 0) {
                    Toast.makeText(requireContext(), "Budget limit must be greater than zero.", Toast.LENGTH_SHORT).show();
                    return;
                }
                viewModel.getRepository().saveBudget(
                    viewModel.getUserId(),
                    BudgetEntity.CATEGORY_OVERALL,
                    amount,
                    selectedMonth.month,
                    selectedMonth.year,
                    () -> Toast.makeText(requireContext(), "Monthly budget limit saved!", Toast.LENGTH_SHORT).show()
                );
            })
            .show();
    }

    private void showTransferMoneyDialog() {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        List<String> destinations = new ArrayList<>();
        for (SavingsGoalEntity g : cachedGoals) {
            destinations.add("Goal: " + g.goalName);
        }
        destinations.add("Savings Account Transfer");
        destinations.add("Emergency Reserve");
        destinations.add("Wallet / Cash Transfer");

        TextInputLayout destTil = new TextInputLayout(
            requireContext(),
            null,
            com.google.android.material.R.style.Widget_Material3_TextInputLayout_OutlinedBox_ExposedDropdownMenu
        );
        destTil.setHint("Transfer Destination");
        AutoCompleteTextView destActv = new AutoCompleteTextView(requireContext());
        destActv.setInputType(InputType.TYPE_NULL);
        destActv.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, destinations));
        destActv.setText(destinations.get(0), false);
        destTil.addView(destActv);

        TextInputLayout amtTil = new TextInputLayout(requireContext());
        amtTil.setHint("Amount (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText amtEt = new TextInputEditText(requireContext());
        amtEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amtTil.addView(amtEt);

        TextInputLayout noteTil = new TextInputLayout(requireContext());
        noteTil.setHint("Note (Optional)");
        TextInputEditText noteEt = new TextInputEditText(requireContext());
        noteTil.addView(noteEt);

        CheckBox cbLogExpense = new CheckBox(requireContext());
        cbLogExpense.setText("Record as Savings transaction in ledger");
        cbLogExpense.setChecked(true);

        container.addView(destTil);
        container.addView(amtTil);
        container.addView(noteTil);
        container.addView(cbLogExpense);

        new MaterialAlertDialogBuilder(requireContext())
            .setTitle("Transfer Money")
            .setMessage("Move funds toward a Savings Goal or log an internal account transfer.")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Transfer", (d, w) -> {
                String amtStr = amtEt.getText() != null ? amtEt.getText().toString().trim() : "";
                double amount;
                try {
                    amount = Double.parseDouble(amtStr);
                } catch (NumberFormatException e) {
                    Toast.makeText(requireContext(), "Enter a valid transfer amount.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (amount <= 0) {
                    Toast.makeText(requireContext(), "Amount must be greater than zero.", Toast.LENGTH_SHORT).show();
                    return;
                }

                String selectedDest = destActv.getText().toString().trim();
                String note = noteEt.getText() != null ? noteEt.getText().toString().trim() : "";

                SavingsGoalEntity matchedGoal = null;
                if (selectedDest.startsWith("Goal: ")) {
                    String goalName = selectedDest.substring("Goal: ".length());
                    for (SavingsGoalEntity g : cachedGoals) {
                        if (g.goalName.equals(goalName)) {
                            matchedGoal = g;
                            break;
                        }
                    }
                }

                if (matchedGoal != null) {
                    final SavingsGoalEntity targetGoal = matchedGoal;
                    viewModel.getRepository().addFundsToGoal(targetGoal.goalId, viewModel.getUserId(), amount, reached -> {
                        if (Boolean.TRUE.equals(reached)) {
                            Toast.makeText(requireContext(), "Goal reached: " + targetGoal.goalName + "!", Toast.LENGTH_LONG).show();
                        }
                    });
                }

                if (matchedGoal == null || cbLogExpense.isChecked()) {
                    TransactionEntity tx = new TransactionEntity(
                        viewModel.getUserId(),
                        "Transfer → " + selectedDest.replace("Goal: ", ""),
                        amount,
                        CategoryCatalog.SAVINGS,
                        TransactionEntity.TYPE_EXPENSE,
                        System.currentTimeMillis(),
                        TextUtils.isEmpty(note) ? "Internal transfer" : note,
                        TransactionEntity.NW_NEEDS
                    );
                    viewModel.getRepository().saveTransaction(tx, alert -> {
                        String msg = alert != null ? alert : "Transfer completed!";
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                    });
                } else {
                    Toast.makeText(requireContext(), "Transferred to " + matchedGoal.goalName + "!", Toast.LENGTH_SHORT).show();
                }
            })
            .show();
    }

    private void showHealthExplanationDialog() {
        if (lastHealthReport == null) return;
        StringBuilder sb = new StringBuilder(lastHealthReport.explanation);
        if (!lastHealthReport.recommendations.isEmpty()) {
            sb.append("\n\nHow to Improve:\n");
            for (String tip : lastHealthReport.recommendations) {
                sb.append("• ").append(tip).append("\n");
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
            .setTitle("Financial Health: " + lastHealthReport.totalScore + "/100 (" + lastHealthReport.gradeLabel + ")")
            .setMessage(sb.toString().trim())
            .setPositiveButton("Got It", null)
            .show();
    }

    private void showNoSpendChallengeDialog() {
        if (cachedChallenge != null && cachedChallenge.isActive) {
            new MaterialAlertDialogBuilder(requireContext())
                .setTitle(cachedChallenge.title)
                .setMessage(
                    "Target: " + cachedChallenge.targetDays + " days avoiding non-essential 'Wants' purchases.\n"
                        + "Started: " + DateUtils.formatDate(cachedChallenge.startDate)
                        + "\n\nMilestones unlock at 3, 7, 14, and 30 consecutive clean days."
                )
                .setNegativeButton("Close", null)
                .setNeutralButton("End Challenge", (d, w) ->
                    viewModel.getRepository().endNoSpendChallenge(viewModel.getUserId(), () ->
                        Toast.makeText(requireContext(), "Challenge ended.", Toast.LENGTH_SHORT).show()
                    )
                )
                .setPositiveButton("Restart New", (d, w) -> showStartChallengeInputDialog())
                .show();
        } else {
            showStartChallengeInputDialog();
        }
    }

    private void showStartChallengeInputDialog() {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout titleTil = new TextInputLayout(requireContext());
        titleTil.setHint("Challenge Title (e.g., 7-Day No Impulse Buy)");
        TextInputEditText titleEt = new TextInputEditText(requireContext());
        titleEt.setText("No-Spend Challenge");
        titleTil.addView(titleEt);

        TextInputLayout daysTil = new TextInputLayout(requireContext());
        daysTil.setHint("Target Days (e.g., 3, 7, 14, 30)");
        TextInputEditText daysEt = new TextInputEditText(requireContext());
        daysEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        daysEt.setText("7");
        daysTil.addView(daysEt);

        layout.addView(titleTil);
        layout.addView(daysTil);

        new MaterialAlertDialogBuilder(requireContext())
            .setTitle("Start No-Spend Challenge")
            .setMessage("Commit to avoiding unnecessary 'Wants' expenses to unlock streak milestones.")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Start", (d, w) -> {
                String title = titleEt.getText() != null ? titleEt.getText().toString().trim() : "No-Spend Challenge";
                if (TextUtils.isEmpty(title)) title = "No-Spend Challenge";
                int days = 7;
                try {
                    days = Integer.parseInt(daysEt.getText() != null ? daysEt.getText().toString().trim() : "7");
                } catch (NumberFormatException ignored) {
                }
                if (days < 1 || days > 365) {
                    Toast.makeText(requireContext(), "Choose between 1 and 365 days.", Toast.LENGTH_SHORT).show();
                    return;
                }
                viewModel.getRepository().startNoSpendChallenge(viewModel.getUserId(), title, days, () ->
                    Toast.makeText(requireContext(), "No-Spend Challenge started!", Toast.LENGTH_SHORT).show()
                );
            })
            .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
