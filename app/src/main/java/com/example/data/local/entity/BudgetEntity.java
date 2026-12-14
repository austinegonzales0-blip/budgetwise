package com.example.data.local.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "budgets",
    indices = {@Index(value = {"user_id", "category", "month", "year"}, unique = true)}
)
public class BudgetEntity {

    public static final String CATEGORY_OVERALL = "OVERALL";

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "budget_id")
    public long budgetId;

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "category")
    public String category;

    @ColumnInfo(name = "budget_amount")
    public double budgetAmount;

    @ColumnInfo(name = "month")
    public int month;

    @ColumnInfo(name = "year")
    public int year;

    public BudgetEntity() {
    }

    @androidx.room.Ignore
    public BudgetEntity(long userId, String category, double budgetAmount, int month, int year) {
        this.userId = userId;
        this.category = category;
        this.budgetAmount = budgetAmount;
        this.month = month;
        this.year = year;
    }
}
