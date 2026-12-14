package com.example.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.R;
import com.example.data.PreferenceManager;
import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.databinding.ActivityMainBinding;
import com.example.ui.fragments.BudgetManagementFragment;
import com.example.ui.fragments.DashboardFragment;
import com.example.ui.fragments.ReportsAnalyticsFragment;
import com.example.ui.fragments.SavingsGoalsFragment;
import com.example.ui.fragments.TransactionHistoryFragment;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private BudgetWiseViewModel viewModel;
    private int currentTabId = R.id.nav_home;

    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private List<TransactionEntity> latestTxs = Collections.emptyList();
    private List<BudgetEntity> latestCurrentBudgets = Collections.emptyList();
    private List<RecurringExpenseEntity> latestRecurring = Collections.emptyList();
    private List<SavingsGoalEntity> latestGoals = Collections.emptyList();
    private final List<String> activeAlerts = new ArrayList<>();
    private String currentAlertsSignature = "";

    private final ActivityResultLauncher<String> notificationPermLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) {
                Snackbar.make(binding.mainCoordinator,
                    "Notification permission denied. In-app alerts remain active.",
                    Snackbar.LENGTH_LONG).show();
            }
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PreferenceManager pref = new PreferenceManager(this);
        PreferenceManager.applyThemeMode(pref.getThemeMode());
        super.onCreate(savedInstanceState);

        if (!pref.hasActiveSession()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applyEdgeToEdgeInsets();

        viewModel = new ViewModelProvider(this).get(BudgetWiseViewModel.class);

        binding.bottomNavigation.setItemActiveIndicatorColor(
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.bw_secondary_container))
        );

        viewModel.getUser().observe(this, user -> {
            if (viewModel.isGuest()) {
                binding.tvToolbarGreeting.setText("Guest Mode • Local Data");
            } else if (user != null) {
                binding.tvToolbarGreeting.setText(getTimeGreeting() + ", " + user.username);
            } else {
                binding.tvToolbarGreeting.setText(getTimeGreeting());
            }
        });

        binding.btnNotifications.setOnClickListener(v -> showNotificationsDialog());
        binding.btnProfileSettings.setOnClickListener(v ->
            startActivity(new Intent(this, ProfileSettingsActivity.class))
        );

        binding.fabAddTransaction.setOnClickListener(v ->
            startActivity(new Intent(this, AddEditTransactionActivity.class))
        );

        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == currentTabId && getSupportFragmentManager().findFragmentById(R.id.fragment_container) != null) {
                return true;
            }
            navigateToTab(itemId);
            return true;
        });

        if (savedInstanceState == null) {
            navigateToTab(R.id.nav_home);
        } else {
            currentTabId = savedInstanceState.getInt("tab_id", R.id.nav_home);
            updateToolbarForTab(currentTabId);
        }

        // Observe real user financial data for unread notification badge
        viewModel.getAllTransactions().observe(this, list -> {
            latestTxs = list != null ? list : Collections.emptyList();
            recomputeAlerts();
        });
        viewModel.getCurrentMonthBudgets().observe(this, list -> {
            latestCurrentBudgets = list != null ? list : Collections.emptyList();
            recomputeAlerts();
        });
        viewModel.getRecurringExpenses().observe(this, list -> {
            latestRecurring = list != null ? list : Collections.emptyList();
            recomputeAlerts();
        });
        viewModel.getSavingsGoals().observe(this, list -> {
            latestGoals = list != null ? list : Collections.emptyList();
            recomputeAlerts();
        });

        setupConnectivityMonitor();

        // Process any due recurring bills on launch
        viewModel.getRepository().processDueRecurringExpenses(viewModel.getUserId(), processed -> {
            if (processed != null && processed > 0) {
                Snackbar.make(binding.mainCoordinator,
                    "Auto-recorded " + processed + " due recurring bill(s).",
                    Snackbar.LENGTH_LONG).show();
            }
        });

        requestNotificationPermissionIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshCurrency();
            recomputeAlerts();
        }
        updateSyncIndicator(isDeviceOnline());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab_id", currentTabId);
    }

    private String getTimeGreeting() {
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    private void setupConnectivityMonitor() {
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        updateSyncIndicator(isDeviceOnline());
        if (connectivityManager == null) return;

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                runOnUiThread(() -> updateSyncIndicator(true));
            }

            @Override
            public void onLost(@NonNull Network network) {
                runOnUiThread(() -> updateSyncIndicator(isDeviceOnline()));
            }
        };

        try {
            NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
        } catch (Exception ignored) {
        }
    }

    private boolean isDeviceOnline() {
        if (connectivityManager == null) return false;
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) return false;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void updateSyncIndicator(boolean online) {
        if (binding == null) return;
        if (online) {
            binding.tvSyncStatus.setText(R.string.sync_online);
            int color = ContextCompat.getColor(this, R.color.bw_secondary);
            binding.tvSyncStatus.setTextColor(color);
            binding.viewSyncDot.setBackgroundTintList(ColorStateList.valueOf(color));
        } else {
            binding.tvSyncStatus.setText(R.string.sync_offline);
            int color = ContextCompat.getColor(this, R.color.bw_warning);
            binding.tvSyncStatus.setTextColor(color);
            binding.viewSyncDot.setBackgroundTintList(ColorStateList.valueOf(color));
        }
    }

    private void recomputeAlerts() {
        if (binding == null || viewModel == null) return;
        activeAlerts.clear();

        String currency = viewModel.getRepository().getPreferenceManager().getCurrencyCode();
        int curMonth = DateUtils.getCurrentMonth();
        int curYear = DateUtils.getCurrentYear();
        long mStart = DateUtils.getMonthStartMillis(curMonth, curYear);
        long mEnd = DateUtils.getMonthEndMillis(curMonth, curYear);

        double monthExpense = 0;
        Map<String, Double> catExpenses = new HashMap<>();
        for (TransactionEntity tx : latestTxs) {
            if (TransactionEntity.TYPE_EXPENSE.equals(tx.transactionType)
                && tx.transactionDate >= mStart && tx.transactionDate <= mEnd) {
                monthExpense += tx.amount;
                Double prev = catExpenses.get(tx.category);
                catExpenses.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
            }
        }

        for (BudgetEntity b : latestCurrentBudgets) {
            if (b.budgetAmount <= 0) continue;
            double spent = BudgetEntity.CATEGORY_OVERALL.equals(b.category)
                ? monthExpense
                : (catExpenses.containsKey(b.category) ? catExpenses.get(b.category) : 0.0);
            double pct = (spent / b.budgetAmount) * 100.0;
            String label = BudgetEntity.CATEGORY_OVERALL.equals(b.category) ? "Monthly Budget" : b.category;
            if (pct >= 100.0) {
                activeAlerts.add(String.format(
                    Locale.US,
                    "• Budget Exceeded: %s is at %.0f%% (%s / %s).",
                    label,
                    pct,
                    CurrencyFormatter.format(spent, currency),
                    CurrencyFormatter.format(b.budgetAmount, currency)
                ));
            } else if (pct >= 80.0) {
                activeAlerts.add(String.format(
                    Locale.US,
                    "• Budget Warning: %s reached %.0f%% (%s left).",
                    label,
                    pct,
                    CurrencyFormatter.format(b.budgetAmount - spent, currency)
                ));
            }
        }

        long now = System.currentTimeMillis();
        long sevenDaysAhead = now + 7L * 24L * 60L * 60L * 1000L;
        for (RecurringExpenseEntity r : latestRecurring) {
            if (!r.isActive) continue;
            if (r.nextDueDate <= sevenDaysAhead) {
                activeAlerts.add(String.format(
                    Locale.US,
                    "• Upcoming Bill: %s (%s) due %s.",
                    r.expenseName,
                    CurrencyFormatter.format(r.amount, currency),
                    DateUtils.formatShortDate(r.nextDueDate)
                ));
            }
        }

        for (SavingsGoalEntity g : latestGoals) {
            if (g.targetAmount > 0 && g.currentAmount >= g.targetAmount) {
                activeAlerts.add(String.format(
                    Locale.US,
                    "• Goal Reached: %s hit %s!",
                    g.goalName,
                    CurrencyFormatter.format(g.targetAmount, currency)
                ));
            }
        }

        currentAlertsSignature = activeAlerts.isEmpty() ? "" : String.join("|", activeAlerts);
        String seenSig = viewModel.getRepository().getPreferenceManager().getLastSeenAlertsSignature();
        boolean hasUnread = !activeAlerts.isEmpty() && !currentAlertsSignature.equals(seenSig);

        if (hasUnread) {
            binding.tvNotifBadge.setVisibility(View.VISIBLE);
            binding.tvNotifBadge.setText(activeAlerts.size() > 9 ? "9+" : String.valueOf(activeAlerts.size()));
        } else {
            binding.tvNotifBadge.setVisibility(View.GONE);
        }
    }

    private void showNotificationsDialog() {
        viewModel.getRepository().getPreferenceManager().setLastSeenAlertsSignature(currentAlertsSignature);
        binding.tvNotifBadge.setVisibility(View.GONE);

        String message = activeAlerts.isEmpty()
            ? "You're all caught up! No budget warnings or urgent bills due in the next 7 days."
            : String.join("\n\n", activeAlerts);

        new MaterialAlertDialogBuilder(this)
            .setTitle("Notifications & Alerts")
            .setMessage(message)
            .setNeutralButton("Manage Bills", (d, w) ->
                startActivity(new Intent(this, RecurringExpensesActivity.class))
            )
            .setNegativeButton("View Budgets", (d, w) -> switchToTab(R.id.nav_budgets))
            .setPositiveButton("Dismiss", null)
            .show();
    }

    private void applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.topAppBar, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int baseBottom = (int) (8 * getResources().getDisplayMetrics().density);
            v.setPadding(v.getPaddingLeft(), bars.top + 4, v.getPaddingRight(), baseBottom);
            return insets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bars.bottom);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) binding.fabAddTransaction.getLayoutParams();
            int baseMargin = (int) (92 * getResources().getDisplayMetrics().density);
            lp.bottomMargin = baseMargin + bars.bottom;
            binding.fabAddTransaction.setLayoutParams(lp);
            return insets;
        });
    }

    public void switchToTab(int navItemId) {
        binding.bottomNavigation.setSelectedItemId(navItemId);
    }

    private void navigateToTab(int itemId) {
        currentTabId = itemId;
        Fragment target;
        if (itemId == R.id.nav_history) {
            target = new TransactionHistoryFragment();
        } else if (itemId == R.id.nav_budgets) {
            target = new BudgetManagementFragment();
        } else if (itemId == R.id.nav_analytics) {
            target = new ReportsAnalyticsFragment();
        } else if (itemId == R.id.nav_goals) {
            target = new SavingsGoalsFragment();
        } else {
            target = new DashboardFragment();
        }
        updateToolbarForTab(itemId);
        getSupportFragmentManager()
            .beginTransaction()
            .replace(R.id.fragment_container, target)
            .commit();
    }

    private void updateToolbarForTab(int itemId) {
        if (itemId == R.id.nav_history) {
            binding.tvToolbarTitle.setText(R.string.title_transaction_history);
        } else if (itemId == R.id.nav_budgets) {
            binding.tvToolbarTitle.setText(R.string.title_budget_management);
        } else if (itemId == R.id.nav_analytics) {
            binding.tvToolbarTitle.setText(R.string.title_reports_analytics);
        } else if (itemId == R.id.nav_goals) {
            binding.tvToolbarTitle.setText(R.string.title_savings_goals);
        } else {
            binding.tvToolbarTitle.setText(R.string.app_name);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && viewModel.getRepository().getPreferenceManager().areNotificationsEnabled()) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }
}
