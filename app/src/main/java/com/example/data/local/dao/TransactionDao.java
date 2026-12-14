package com.example.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.example.data.local.entity.TransactionEntity;
import java.util.List;

@Dao
public interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertTransaction(TransactionEntity transaction);

    @Update
    void updateTransaction(TransactionEntity transaction);

    @Delete
    void deleteTransaction(TransactionEntity transaction);

    @Query("DELETE FROM transactions WHERE transaction_id = :transactionId AND user_id = :userId")
    void deleteById(long transactionId, long userId);

    @Query("SELECT * FROM transactions WHERE transaction_id = :transactionId AND user_id = :userId LIMIT 1")
    TransactionEntity getByIdSync(long transactionId, long userId);

    @Query("SELECT * FROM transactions WHERE user_id = :userId ORDER BY transaction_date DESC, transaction_id DESC")
    LiveData<List<TransactionEntity>> getAllTransactions(long userId);

    @Query("SELECT * FROM transactions WHERE user_id = :userId ORDER BY transaction_date DESC, transaction_id DESC")
    List<TransactionEntity> getAllTransactionsSync(long userId);

    @Query("SELECT * FROM transactions WHERE user_id = :userId AND transaction_date BETWEEN :startMs AND :endMs ORDER BY transaction_date DESC, transaction_id DESC")
    LiveData<List<TransactionEntity>> getTransactionsBetween(long userId, long startMs, long endMs);

    @Query("SELECT * FROM transactions WHERE user_id = :userId AND transaction_date BETWEEN :startMs AND :endMs ORDER BY transaction_date DESC, transaction_id DESC")
    List<TransactionEntity> getTransactionsBetweenSync(long userId, long startMs, long endMs);

    @Query("DELETE FROM transactions WHERE user_id = :userId")
    void deleteAllForUser(long userId);

    @Query("UPDATE transactions SET user_id = :newUserId WHERE user_id = 0")
    void migrateGuestTransactions(long newUserId);
}
