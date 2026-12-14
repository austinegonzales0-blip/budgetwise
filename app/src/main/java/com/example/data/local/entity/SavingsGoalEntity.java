package com.example.data.local.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "savings_goals",
    indices = {@Index(value = {"user_id"})}
)
public class SavingsGoalEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "goal_id")
    public long goalId;

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "goal_name")
    public String goalName;

    @ColumnInfo(name = "target_amount")
    public double targetAmount;

    @ColumnInfo(name = "current_amount")
    public double currentAmount;

    @ColumnInfo(name = "target_date")
    public long targetDate;

    @ColumnInfo(name = "notified_reached")
    public boolean notifiedReached;

    public SavingsGoalEntity() {
    }

    @androidx.room.Ignore
    public SavingsGoalEntity(
        long userId,
        String goalName,
        double targetAmount,
        double currentAmount,
        long targetDate,
        boolean notifiedReached
    ) {
        this.userId = userId;
        this.goalName = goalName;
        this.targetAmount = targetAmount;
        this.currentAmount = currentAmount;
        this.targetDate = targetDate;
        this.notifiedReached = notifiedReached;
    }
}
