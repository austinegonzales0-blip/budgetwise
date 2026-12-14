package com.example.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.example.data.local.entity.UserEntity;

@Dao
public interface UserDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertUser(UserEntity user);

    @Update
    void updateUser(UserEntity user);

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    UserEntity getUserByEmailSync(String email);

    @Query("SELECT * FROM users WHERE user_id = :userId LIMIT 1")
    UserEntity getUserByIdSync(long userId);

    @Query("SELECT * FROM users WHERE user_id = :userId LIMIT 1")
    LiveData<UserEntity> getUserById(long userId);

    @Query("UPDATE users SET password_hash = :newPasswordHash WHERE user_id = :userId")
    void updatePasswordHash(long userId, String newPasswordHash);
}
