package com.example.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.example.data.local.entity.SavingsGoalEntity;
import java.util.List;

@Dao
public interface SavingsGoalDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertGoal(SavingsGoalEntity goal);

    @Update
    void updateGoal(SavingsGoalEntity goal);

    @Delete
    void deleteGoal(SavingsGoalEntity goal);

    @Query("SELECT * FROM savings_goals WHERE user_id = :userId ORDER BY target_date ASC, goal_id DESC")
    LiveData<List<SavingsGoalEntity>> getAllGoals(long userId);

    @Query("SELECT * FROM savings_goals WHERE user_id = :userId ORDER BY target_date ASC, goal_id DESC")
    List<SavingsGoalEntity> getAllGoalsSync(long userId);

    @Query("SELECT * FROM savings_goals WHERE goal_id = :goalId AND user_id = :userId LIMIT 1")
    SavingsGoalEntity getGoalByIdSync(long goalId, long userId);

    @Query("DELETE FROM savings_goals WHERE user_id = :userId")
    void deleteAllForUser(long userId);

    @Query("UPDATE savings_goals SET user_id = :newUserId WHERE user_id = 0")
    void migrateGuestGoals(long newUserId);
}
