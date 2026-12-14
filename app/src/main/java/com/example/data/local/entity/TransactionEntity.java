package com.example.data.local.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "transactions",
    indices = {@Index(value = {"user_id", "transaction_date"})}
)
public class TransactionEntity {

    public static final String TYPE_INCOME = "INCOME";
    public static final String TYPE_EXPENSE = "EXPENSE";

    public static final String NW_NEEDS = "NEEDS";
    public static final String NW_WANTS = "WANTS";
    public static final String NW_NONE = "NONE";

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "transaction_id")
    public long transactionId;

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "amount")
    public double amount;

    @ColumnInfo(name = "category")
    public String category;

    @ColumnInfo(name = "transaction_type")
    public String transactionType;

    @ColumnInfo(name = "transaction_date")
    public long transactionDate;

    @ColumnInfo(name = "description")
    public String description;

    @ColumnInfo(name = "needs_or_wants")
    public String needsOrWants;

    public TransactionEntity() {
    }

    @androidx.room.Ignore
    public TransactionEntity(
        long userId,
        String title,
        double amount,
        String category,
        String transactionType,
        long transactionDate,
        String description,
        String needsOrWants
    ) {
        this.userId = userId;
        this.title = title;
        this.amount = amount;
        this.category = category;
        this.transactionType = transactionType;
        this.transactionDate = transactionDate;
        this.description = description;
        this.needsOrWants = needsOrWants;
    }
}
