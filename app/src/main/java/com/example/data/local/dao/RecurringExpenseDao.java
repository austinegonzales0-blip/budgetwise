package com.example.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.example.data.local.entity.RecurringExpenseEntity;
import java.util.List;

@Dao
public interface RecurringExpenseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertRecurring(RecurringExpenseEntity item);

    @Update
    void updateRecurring(RecurringExpenseEntity item);

    @Delete
    void deleteRecurring(RecurringExpenseEntity item);

    @Query("SELECT * FROM recurring_expenses WHERE user_id = :userId ORDER BY next_due_date ASC")
    LiveData<List<RecurringExpenseEntity>> getAllRecurring(long userId);

    @Query("SELECT * FROM recurring_expenses WHERE user_id = :userId ORDER BY next_due_date ASC")
    List<RecurringExpenseEntity> getAllRecurringSync(long userId);

    @Query("SELECT * FROM recurring_expenses WHERE user_id = :userId AND is_active = 1 AND next_due_date <= :nowMs")
    List<RecurringExpenseEntity> getDueRecurringSync(long userId, long nowMs);

    @Query("DELETE FROM recurring_expenses WHERE user_id = :userId")
    void deleteAllForUser(long userId);

    @Query("UPDATE recurring_expenses SET user_id = :newUserId WHERE user_id = 0")
    void migrateGuestRecurring(long newUserId);
}
