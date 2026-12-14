package com.example.data.local.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "recurring_expenses",
    indices = {@Index(value = {"user_id", "next_due_date"})}
)
public class RecurringExpenseEntity {

    public static final String FREQ_WEEKLY = "WEEKLY";
    public static final String FREQ_MONTHLY = "MONTHLY";
    public static final String FREQ_YEARLY = "YEARLY";

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "recurring_id")
    public long recurringId;

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "expense_name")
    public String expenseName;

    @ColumnInfo(name = "amount")
    public double amount;

    @ColumnInfo(name = "category")
    public String category;

    @ColumnInfo(name = "frequency")
    public String frequency;

    @ColumnInfo(name = "next_due_date")
    public long nextDueDate;

    @ColumnInfo(name = "needs_or_wants")
    public String needsOrWants;

    @ColumnInfo(name = "is_active")
    public boolean isActive;

    public RecurringExpenseEntity() {
    }

    @androidx.room.Ignore
    public RecurringExpenseEntity(
        long userId,
        String expenseName,
        double amount,
        String category,
        String frequency,
        long nextDueDate,
        String needsOrWants,
        boolean isActive
    ) {
        this.userId = userId;
        this.expenseName = expenseName;
        this.amount = amount;
        this.category = category;
        this.frequency = frequency;
        this.nextDueDate = nextDueDate;
        this.needsOrWants = needsOrWants;
        this.isActive = isActive;
    }
}
