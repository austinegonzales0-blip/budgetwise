package com.example.data.local;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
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

@Database(
    entities = {
        UserEntity.class,
        TransactionEntity.class,
        BudgetEntity.class,
        SavingsGoalEntity.class,
        RecurringExpenseEntity.class,
        NoSpendChallengeEntity.class
    },
    version = 1,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase INSTANCE;

    public abstract UserDao userDao();
    public abstract TransactionDao transactionDao();
    public abstract BudgetDao budgetDao();
    public abstract SavingsGoalDao savingsGoalDao();
    public abstract RecurringExpenseDao recurringExpenseDao();
    public abstract NoSpendChallengeDao noSpendChallengeDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            "budgetwise_db"
                        )
                        .fallbackToDestructiveMigration(true)
                        .build();
                }
            }
        }
        return INSTANCE;
    }
}
