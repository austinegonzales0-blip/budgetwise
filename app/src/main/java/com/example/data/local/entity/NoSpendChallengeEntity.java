package com.example.data.local.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "no_spend_challenges",
    indices = {@Index(value = {"user_id", "is_active"})}
)
public class NoSpendChallengeEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "challenge_id")
    public long challengeId;

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "target_days")
    public int targetDays;

    @ColumnInfo(name = "start_date")
    public long startDate;

    @ColumnInfo(name = "end_date")
    public long endDate;

    @ColumnInfo(name = "is_active")
    public boolean isActive;

    public NoSpendChallengeEntity() {
    }

    @androidx.room.Ignore
    public NoSpendChallengeEntity(
        long userId,
        String title,
        int targetDays,
        long startDate,
        long endDate,
        boolean isActive
    ) {
        this.userId = userId;
        this.title = title;
        this.targetDays = targetDays;
        this.startDate = startDate;
        this.endDate = endDate;
        this.isActive = isActive;
    }
}
