package com.example.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import com.example.data.local.AppDatabase;
import com.example.data.local.dao.BudgetDao;
import com.example.data.local.dao.NoSpendChallengeDao;
import com.example.data.local.dao.RecurringExpenseDao;
import com.example.data.local.dao.SavingsGoalDao;
import com.example.data.local.dao.TransactionDao;
import com.example.data.local.dao.UserDao;
import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.NoSpendChallengeEntity;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.data.local.entity.UserEntity;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BudgetWiseRepository {

    public interface Callback<T> {
        void onResult(T result);
    }

    public static class AuthResult {
        public final boolean success;
        public final long userId;
        public final String message;

        public AuthResult(boolean success, long userId, String message) {
            this.success = success;
            this.userId = userId;
            this.message = message;
        }
    }

    private static volatile BudgetWiseRepository INSTANCE;

    private final UserDao userDao;
    private final TransactionDao transactionDao;
    private final BudgetDao budgetDao;
    private final SavingsGoalDao savingsGoalDao;
    private final RecurringExpenseDao recurringExpenseDao;
    private final NoSpendChallengeDao challengeDao;
    private final PreferenceManager preferenceManager;
    private final NotificationHelper notificationHelper;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private BudgetWiseRepository(Context context) {
        Context appCtx = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(appCtx);
        this.userDao = db.userDao();
        this.transactionDao = db.transactionDao();
        this.budgetDao = db.budgetDao();
        this.savingsGoalDao = db.savingsGoalDao();
        this.recurringExpenseDao = db.recurringExpenseDao();
        this.challengeDao = db.noSpendChallengeDao();
        this.preferenceManager = new PreferenceManager(appCtx);
        this.notificationHelper = new NotificationHelper(appCtx);
    }

    public static BudgetWiseRepository getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (BudgetWiseRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new BudgetWiseRepository(context);
                }
            }
        }
        return INSTANCE;
    }

    public PreferenceManager getPreferenceManager() {
        return preferenceManager;
    }

    public NotificationHelper getNotificationHelper() {
        return notificationHelper;
    }

    private void postMain(Runnable runnable) {
        mainHandler.post(runnable);
    }

    // --- Authentication & Users ---

    public void registerUser(String username, String email, String password, Callback<AuthResult> cb) {
        registerUser(username, email, password, false, cb);
    }

    public void registerUser(
        String username,
        String email,
        String password,
        boolean migrateGuestData,
        Callback<AuthResult> cb
    ) {
        executor.execute(() -> {
            String normalizedEmail = email.trim().toLowerCase(Locale.US);
            UserEntity existing = userDao.getUserByEmailSync(normalizedEmail);
            if (existing != null) {
                postMain(() -> cb.onResult(new AuthResult(false, -1, "An account with this email already exists.")));
                return;
            }
            String hash = PasswordHasher.hashPassword(password);
            UserEntity user = new UserEntity(username.trim(), normalizedEmail, hash, System.currentTimeMillis());
            long newId = userDao.insertUser(user);
            if (migrateGuestData) {
                transactionDao.migrateGuestTransactions(newId);
                budgetDao.migrateGuestBudgets(newId);
                savingsGoalDao.migrateGuestGoals(newId);
                recurringExpenseDao.migrateGuestRecurring(newId);
                challengeDao.migrateGuestChallenges(newId);
            }
            preferenceManager.setUserSession(newId, false);
            String msg = migrateGuestData
                ? "Account created and guest data saved!"
                : "Account created successfully.";
            postMain(() -> cb.onResult(new AuthResult(true, newId, msg)));
        });
    }

    public void loginUser(String email, String password, Callback<AuthResult> cb) {
        executor.execute(() -> {
            String normalizedEmail = email.trim().toLowerCase(Locale.US);
            UserEntity user = userDao.getUserByEmailSync(normalizedEmail);
            if (user == null || !PasswordHasher.verifyPassword(password, user.passwordHash)) {
                postMain(() -> cb.onResult(new AuthResult(false, -1, "Invalid email or password.")));
                return;
            }
            preferenceManager.setUserSession(user.userId, false);
            postMain(() -> cb.onResult(new AuthResult(true, user.userId, "Welcome back, " + user.username + "!")));
        });
    }

    public void resetPassword(String email, String username, String newPassword, Callback<AuthResult> cb) {
        executor.execute(() -> {
            String normalizedEmail = email.trim().toLowerCase(Locale.US);
            UserEntity user = userDao.getUserByEmailSync(normalizedEmail);
            if (user == null || !user.username.equalsIgnoreCase(username.trim())) {
                postMain(() -> cb.onResult(new AuthResult(false, -1, "No account found matching that email and username.")));
                return;
            }
            String newHash = PasswordHasher.hashPassword(newPassword);
            userDao.updatePasswordHash(user.userId, newHash);
            postMain(() -> cb.onResult(new AuthResult(true, user.userId, "Password updated. You can sign in now.")));
        });
    }

    public LiveData<UserEntity> getUser(long userId) {
        return userDao.getUserById(userId);
    }

    public void updateUserProfile(long userId, String username, String email, Callback<AuthResult> cb) {
        executor.execute(() -> {
            UserEntity user = userDao.getUserByIdSync(userId);
            if (user == null) {
                postMain(() -> cb.onResult(new AuthResult(false, -1, "Guest profile cannot be saved to account table.")));
                return;
            }
            String normalizedEmail = email.trim().toLowerCase(Locale.US);
            UserEntity other = userDao.getUserByEmailSync(normalizedEmail);
            if (other != null && other.userId != userId) {
                postMain(() -> cb.onResult(new AuthResult(false, -1, "That email is already used by another account.")));
                return;
            }
            user.username = username.trim();
            user.email = normalizedEmail;
            userDao.updateUser(user);
            postMain(() -> cb.onResult(new AuthResult(true, userId, "Profile updated.")));
        });
    }

    // --- Transactions ---

    public LiveData<List<TransactionEntity>> getAllTransactions(long userId) {
        return transactionDao.getAllTransactions(userId);
    }

    public void getTransactionById(long txId, long userId, Callback<TransactionEntity> cb) {
        executor.execute(() -> {
            TransactionEntity tx = transactionDao.getByIdSync(txId, userId);
            postMain(() -> cb.onResult(tx));
        });
    }

    public void saveTransaction(TransactionEntity tx, Callback<String> alertCallback) {
        executor.execute(() -> {
            if (tx.transactionId > 0) {
                transactionDao.updateTransaction(tx);
            } else {
                transactionDao.insertTransaction(tx);
            }
            String alertMsg = null;
            if (TransactionEntity.TYPE_EXPENSE.equals(tx.transactionType)) {
                alertMsg = checkAndNotifyBudgets(tx.userId, tx.category, tx.transactionDate);
            }
            final String finalMsg = alertMsg;
            postMain(() -> {
                if (alertCallback != null) alertCallback.onResult(finalMsg);
            });
        });
    }

    public void deleteTransaction(TransactionEntity tx, Runnable onDone) {
        executor.execute(() -> {
            transactionDao.deleteTransaction(tx);
            if (onDone != null) postMain(onDone);
        });
    }

    public void restoreTransaction(TransactionEntity tx, Runnable onDone) {
        executor.execute(() -> {
            tx.transactionId = 0;
            transactionDao.insertTransaction(tx);
            if (onDone != null) postMain(onDone);
        });
    }

    private String checkAndNotifyBudgets(long userId, String category, long dateMs) {
        int month = DateUtils.getMonthFromMillis(dateMs);
        int year = DateUtils.getYearFromMillis(dateMs);
        long start = DateUtils.getMonthStartMillis(month, year);
        long end = DateUtils.getMonthEndMillis(month, year);

        List<TransactionEntity> monthTxs = transactionDao.getTransactionsBetweenSync(userId, start, end);
        double totalSpent = 0;
        double catSpent = 0;
        for (TransactionEntity t : monthTxs) {
            if (TransactionEntity.TYPE_EXPENSE.equals(t.transactionType)) {
                totalSpent += t.amount;
                if (category.equals(t.category)) {
                    catSpent += t.amount;
                }
            }
        }

        String currency = preferenceManager.getCurrencyCode();
        String bannerAlert = null;

        BudgetEntity catBudget = budgetDao.getBudgetSync(userId, category, month, year);
        if (catBudget != null && catBudget.budgetAmount > 0) {
            double pct = (catSpent / catBudget.budgetAmount) * 100.0;
            if (pct >= 100.0) {
                String title = "Budget Exceeded: " + category;
                String msg = String.format(
                    Locale.US,
                    "Spent %s of your %s %s budget (%.0f%%).",
                    CurrencyFormatter.format(catSpent, currency),
                    CurrencyFormatter.format(catBudget.budgetAmount, currency),
                    category,
                    pct
                );
                notificationHelper.sendBudgetAlert(category.hashCode(), title, msg);
                bannerAlert = title + " — " + msg;
            } else if (pct >= 80.0) {
                String title = "Smart Spending Alert: " + category;
                String msg = String.format(
                    Locale.US,
                    "You have used %.0f%% of your %s budget (%s left).",
                    pct,
                    category,
                    CurrencyFormatter.format(catBudget.budgetAmount - catSpent, currency)
                );
                notificationHelper.sendBudgetAlert(category.hashCode(), title, msg);
                bannerAlert = title + " — " + msg;
            }
        }

        BudgetEntity overallBudget = budgetDao.getBudgetSync(userId, BudgetEntity.CATEGORY_OVERALL, month, year);
        if (overallBudget != null && overallBudget.budgetAmount > 0) {
            double pct = (totalSpent / overallBudget.budgetAmount) * 100.0;
            if (pct >= 100.0) {
                String title = "Monthly Budget Exceeded";
                String msg = String.format(
                    Locale.US,
                    "Total monthly spending (%s) exceeded your %s limit.",
                    CurrencyFormatter.format(totalSpent, currency),
                    CurrencyFormatter.format(overallBudget.budgetAmount, currency)
                );
                notificationHelper.sendBudgetAlert(9991, title, msg);
                if (bannerAlert == null) bannerAlert = title + " — " + msg;
            } else if (pct >= 80.0) {
                String title = "Monthly Budget Warning";
                String msg = String.format(
                    Locale.US,
                    "You have used %.0f%% of your monthly budget.",
                    pct
                );
                notificationHelper.sendBudgetAlert(9991, title, msg);
                if (bannerAlert == null) bannerAlert = title + " — " + msg;
            }
        }
        return bannerAlert;
    }

    // --- Budgets ---

    public LiveData<List<BudgetEntity>> getBudgetsForMonth(long userId, int month, int year) {
        return budgetDao.getBudgetsForMonth(userId, month, year);
    }

    public void saveBudget(long userId, String category, double amount, int month, int year, Runnable onDone) {
        executor.execute(() -> {
            BudgetEntity existing = budgetDao.getBudgetSync(userId, category, month, year);
            if (existing != null) {
                existing.budgetAmount = amount;
                budgetDao.updateBudget(existing);
            } else {
                budgetDao.insertOrReplaceBudget(new BudgetEntity(userId, category, amount, month, year));
            }
            if (onDone != null) postMain(onDone);
        });
    }

    public void deleteBudget(BudgetEntity budget, Runnable onDone) {
        executor.execute(() -> {
            budgetDao.deleteBudget(budget);
            if (onDone != null) postMain(onDone);
        });
    }

    // --- Savings Goals ---

    public LiveData<List<SavingsGoalEntity>> getSavingsGoals(long userId) {
        return savingsGoalDao.getAllGoals(userId);
    }

    public void saveGoal(SavingsGoalEntity goal, Callback<Boolean> onGoalCompletedCallback) {
        executor.execute(() -> {
            boolean justCompleted = false;
            if (goal.targetAmount > 0 && goal.currentAmount >= goal.targetAmount && !goal.notifiedReached) {
                goal.notifiedReached = true;
                justCompleted = true;
            } else if (goal.targetAmount > 0 && goal.currentAmount < goal.targetAmount) {
                goal.notifiedReached = false;
            }

            if (goal.goalId > 0) {
                savingsGoalDao.updateGoal(goal);
            } else {
                savingsGoalDao.insertGoal(goal);
            }

            if (justCompleted) {
                String currency = preferenceManager.getCurrencyCode();
                notificationHelper.sendGoalReachedNotification(
                    (int) (5000 + Math.abs(goal.goalName.hashCode() % 1000)),
                    "Savings Goal Reached!",
                    "Congratulations! You reached your "
                        + CurrencyFormatter.format(goal.targetAmount, currency)
                        + " goal for " + goal.goalName + "."
                );
            }
            final boolean completed = justCompleted;
            postMain(() -> {
                if (onGoalCompletedCallback != null) onGoalCompletedCallback.onResult(completed);
            });
        });
    }

    public void addFundsToGoal(long goalId, long userId, double delta, Callback<Boolean> onGoalCompletedCallback) {
        executor.execute(() -> {
            SavingsGoalEntity goal = savingsGoalDao.getGoalByIdSync(goalId, userId);
            if (goal == null) {
                postMain(() -> {
                    if (onGoalCompletedCallback != null) onGoalCompletedCallback.onResult(false);
                });
                return;
            }
            goal.currentAmount = Math.max(0, goal.currentAmount + delta);
            boolean justCompleted = false;
            if (goal.targetAmount > 0 && goal.currentAmount >= goal.targetAmount && !goal.notifiedReached) {
                goal.notifiedReached = true;
                justCompleted = true;
            }
            savingsGoalDao.updateGoal(goal);
            if (justCompleted) {
                String currency = preferenceManager.getCurrencyCode();
                notificationHelper.sendGoalReachedNotification(
                    (int) (5000 + goal.goalId),
                    "Savings Goal Reached!",
                    "Congratulations! You reached your "
                        + CurrencyFormatter.format(goal.targetAmount, currency)
                        + " goal for " + goal.goalName + "."
                );
            }
            final boolean completed = justCompleted;
            postMain(() -> {
                if (onGoalCompletedCallback != null) onGoalCompletedCallback.onResult(completed);
            });
        });
    }

    public void deleteGoal(SavingsGoalEntity goal, Runnable onDone) {
        executor.execute(() -> {
            savingsGoalDao.deleteGoal(goal);
            if (onDone != null) postMain(onDone);
        });
    }

    // --- Recurring Expenses ---

    public LiveData<List<RecurringExpenseEntity>> getRecurringExpenses(long userId) {
        return recurringExpenseDao.getAllRecurring(userId);
    }

    public void saveRecurringExpense(RecurringExpenseEntity item, Runnable onDone) {
        executor.execute(() -> {
            if (item.recurringId > 0) {
                recurringExpenseDao.updateRecurring(item);
            } else {
                recurringExpenseDao.insertRecurring(item);
            }
            if (onDone != null) postMain(onDone);
        });
    }

    public void deleteRecurringExpense(RecurringExpenseEntity item, Runnable onDone) {
        executor.execute(() -> {
            recurringExpenseDao.deleteRecurring(item);
            if (onDone != null) postMain(onDone);
        });
    }

    public void recordRecurringNow(RecurringExpenseEntity item, Callback<String> onDone) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            TransactionEntity tx = new TransactionEntity(
                item.userId,
                item.expenseName,
                item.amount,
                item.category,
                TransactionEntity.TYPE_EXPENSE,
                now,
                "Recurring (" + item.frequency + ")",
                item.needsOrWants != null ? item.needsOrWants : TransactionEntity.NW_NEEDS
            );
            transactionDao.insertTransaction(tx);
            item.nextDueDate = DateUtils.advanceByFrequency(
                Math.max(item.nextDueDate, DateUtils.getDayStartMillis(now)),
                item.frequency
            );
            recurringExpenseDao.updateRecurring(item);
            String alert = checkAndNotifyBudgets(item.userId, item.category, now);
            postMain(() -> {
                if (onDone != null) onDone.onResult(alert);
            });
        });
    }

    public void processDueRecurringExpenses(long userId, Callback<Integer> onProcessed) {
        executor.execute(() -> {
            long nowEndOfDay = DateUtils.getDayEndMillis(System.currentTimeMillis());
            List<RecurringExpenseEntity> dueList = recurringExpenseDao.getDueRecurringSync(userId, nowEndOfDay);
            int count = 0;
            for (RecurringExpenseEntity item : dueList) {
                int guard = 0;
                while (item.nextDueDate <= nowEndOfDay && guard < 12) {
                    TransactionEntity tx = new TransactionEntity(
                        item.userId,
                        item.expenseName,
                        item.amount,
                        item.category,
                        TransactionEntity.TYPE_EXPENSE,
                        item.nextDueDate,
                        "Auto-recorded recurring (" + item.frequency + ")",
                        item.needsOrWants != null ? item.needsOrWants : TransactionEntity.NW_NEEDS
                    );
                    transactionDao.insertTransaction(tx);
                    item.nextDueDate = DateUtils.advanceByFrequency(item.nextDueDate, item.frequency);
                    count++;
                    guard++;
                }
                recurringExpenseDao.updateRecurring(item);
            }
            final int totalProcessed = count;
            if (onProcessed != null) {
                postMain(() -> onProcessed.onResult(totalProcessed));
            }
        });
    }

    // --- No-Spend Challenge ---

    public LiveData<NoSpendChallengeEntity> getActiveChallenge(long userId) {
        return challengeDao.getActiveChallenge(userId);
    }

    public void startNoSpendChallenge(long userId, String title, int targetDays, Runnable onDone) {
        executor.execute(() -> {
            challengeDao.deactivateActiveChallenges(userId);
            long start = DateUtils.getDayStartMillis(System.currentTimeMillis());
            long end = start + ((long) targetDays * 24L * 60L * 60L * 1000L);
            NoSpendChallengeEntity entity = new NoSpendChallengeEntity(
                userId, title, targetDays, start, end, true
            );
            challengeDao.insertChallenge(entity);
            if (onDone != null) postMain(onDone);
        });
    }

    public void endNoSpendChallenge(long userId, Runnable onDone) {
        executor.execute(() -> {
            challengeDao.deactivateActiveChallenges(userId);
            if (onDone != null) postMain(onDone);
        });
    }

    // --- Export & Backup ---

    public void exportCsvReport(long userId, OutputStream os, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                List<TransactionEntity> txs = transactionDao.getAllTransactionsSync(userId);
                ReportExporter.writeCsvReport(os, txs, preferenceManager.getCurrencyCode());
                postMain(() -> cb.onResult(true));
            } catch (Exception e) {
                postMain(() -> cb.onResult(false));
            }
        });
    }

    public void exportJsonBackup(long userId, OutputStream os, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                List<TransactionEntity> txs = transactionDao.getAllTransactionsSync(userId);
                List<BudgetEntity> budgets = budgetDao.getAllBudgetsSync(userId);
                List<SavingsGoalEntity> goals = savingsGoalDao.getAllGoalsSync(userId);
                List<RecurringExpenseEntity> recurring = recurringExpenseDao.getAllRecurringSync(userId);
                List<NoSpendChallengeEntity> challenges = challengeDao.getAllChallengesSync(userId);
                ReportExporter.writeJsonBackup(os, txs, budgets, goals, recurring, challenges);
                postMain(() -> cb.onResult(true));
            } catch (Exception e) {
                postMain(() -> cb.onResult(false));
            }
        });
    }

    public void restoreJsonBackup(long userId, InputStream is, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                ReportExporter.BackupData data = ReportExporter.readJsonBackup(is, userId);
                transactionDao.deleteAllForUser(userId);
                budgetDao.deleteAllForUser(userId);
                savingsGoalDao.deleteAllForUser(userId);
                recurringExpenseDao.deleteAllForUser(userId);
                challengeDao.deleteAllForUser(userId);

                for (TransactionEntity tx : data.transactions) transactionDao.insertTransaction(tx);
                for (BudgetEntity b : data.budgets) budgetDao.insertOrReplaceBudget(b);
                for (SavingsGoalEntity g : data.goals) savingsGoalDao.insertGoal(g);
                for (RecurringExpenseEntity r : data.recurring) recurringExpenseDao.insertRecurring(r);
                for (NoSpendChallengeEntity c : data.challenges) challengeDao.insertChallenge(c);
                postMain(() -> cb.onResult(true));
            } catch (Exception e) {
                postMain(() -> cb.onResult(false));
            }
        });
    }
}
