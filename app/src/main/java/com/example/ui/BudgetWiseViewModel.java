package com.example.ui;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import com.example.data.BudgetWiseRepository;
import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.NoSpendChallengeEntity;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.data.local.entity.UserEntity;
import com.example.utils.DateUtils;
import java.util.List;

public class BudgetWiseViewModel extends AndroidViewModel {

    public static class MonthYear {
        public final int month;
        public final int year;

        public MonthYear(int month, int year) {
            this.month = month;
            this.year = year;
        }
    }

    private final BudgetWiseRepository repository;
    private final long userId;

    private final MutableLiveData<MonthYear> selectedBudgetMonth = new MutableLiveData<>(
        new MonthYear(DateUtils.getCurrentMonth(), DateUtils.getCurrentYear())
    );
    private final MutableLiveData<String> currencyCode = new MutableLiveData<>();

    private final LiveData<List<TransactionEntity>> allTransactions;
    private final LiveData<List<BudgetEntity>> currentMonthBudgets;
    private final LiveData<List<BudgetEntity>> selectedMonthBudgets;
    private final LiveData<List<SavingsGoalEntity>> savingsGoals;
    private final LiveData<List<RecurringExpenseEntity>> recurringExpenses;
    private final LiveData<NoSpendChallengeEntity> activeChallenge;
    private final LiveData<UserEntity> user;

    public BudgetWiseViewModel(@NonNull Application application) {
        super(application);
        repository = BudgetWiseRepository.getInstance(application);
        userId = Math.max(0L, repository.getPreferenceManager().getCurrentUserId());
        currencyCode.setValue(repository.getPreferenceManager().getCurrencyCode());

        allTransactions = repository.getAllTransactions(userId);
        currentMonthBudgets = repository.getBudgetsForMonth(
            userId, DateUtils.getCurrentMonth(), DateUtils.getCurrentYear()
        );
        selectedMonthBudgets = Transformations.switchMap(
            selectedBudgetMonth,
            my -> repository.getBudgetsForMonth(userId, my.month, my.year)
        );
        savingsGoals = repository.getSavingsGoals(userId);
        recurringExpenses = repository.getRecurringExpenses(userId);
        activeChallenge = repository.getActiveChallenge(userId);
        user = repository.getUser(userId);
    }

    public BudgetWiseRepository getRepository() {
        return repository;
    }

    public long getUserId() {
        return userId;
    }

    public boolean isGuest() {
        return repository.getPreferenceManager().isGuest();
    }

    public LiveData<String> getCurrencyCode() {
        return currencyCode;
    }

    public void refreshCurrency() {
        currencyCode.setValue(repository.getPreferenceManager().getCurrencyCode());
    }

    public LiveData<List<TransactionEntity>> getAllTransactions() {
        return allTransactions;
    }

    public LiveData<List<BudgetEntity>> getCurrentMonthBudgets() {
        return currentMonthBudgets;
    }

    public LiveData<MonthYear> getSelectedBudgetMonth() {
        return selectedBudgetMonth;
    }

    public void shiftBudgetMonth(int deltaMonths) {
        MonthYear cur = selectedBudgetMonth.getValue();
        if (cur == null) cur = new MonthYear(DateUtils.getCurrentMonth(), DateUtils.getCurrentYear());
        int m = cur.month + deltaMonths;
        int y = cur.year;
        while (m > 12) {
            m -= 12;
            y++;
        }
        while (m < 1) {
            m += 12;
            y--;
        }
        selectedBudgetMonth.setValue(new MonthYear(m, y));
    }

    public LiveData<List<BudgetEntity>> getSelectedMonthBudgets() {
        return selectedMonthBudgets;
    }

    public LiveData<List<SavingsGoalEntity>> getSavingsGoals() {
        return savingsGoals;
    }

    public LiveData<List<RecurringExpenseEntity>> getRecurringExpenses() {
        return recurringExpenses;
    }

    public LiveData<NoSpendChallengeEntity> getActiveChallenge() {
        return activeChallenge;
    }

    public LiveData<UserEntity> getUser() {
        return user;
    }
}
