package com.example.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.example.data.local.entity.BudgetEntity;
import java.util.List;

@Dao
public interface BudgetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertOrReplaceBudget(BudgetEntity budget);

    @Update
    void updateBudget(BudgetEntity budget);

    @Delete
    void deleteBudget(BudgetEntity budget);

    @Query("SELECT * FROM budgets WHERE user_id = :userId AND month = :month AND year = :year ORDER BY category ASC")
    LiveData<List<BudgetEntity>> getBudgetsForMonth(long userId, int month, int year);

    @Query("SELECT * FROM budgets WHERE user_id = :userId AND month = :month AND year = :year ORDER BY category ASC")
    List<BudgetEntity> getBudgetsForMonthSync(long userId, int month, int year);

    @Query("SELECT * FROM budgets WHERE user_id = :userId AND category = :category AND month = :month AND year = :year LIMIT 1")
    BudgetEntity getBudgetSync(long userId, String category, int month, int year);

    @Query("SELECT * FROM budgets WHERE user_id = :userId")
    List<BudgetEntity> getAllBudgetsSync(long userId);

    @Query("DELETE FROM budgets WHERE user_id = :userId")
    void deleteAllForUser(long userId);

    @Query("UPDATE budgets SET user_id = :newUserId WHERE user_id = 0")
    void migrateGuestBudgets(long newUserId);
}
