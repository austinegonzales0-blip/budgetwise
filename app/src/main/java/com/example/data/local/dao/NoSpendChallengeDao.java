package com.example.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.example.data.local.entity.NoSpendChallengeEntity;
import java.util.List;

@Dao
public interface NoSpendChallengeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertChallenge(NoSpendChallengeEntity challenge);

    @Update
    void updateChallenge(NoSpendChallengeEntity challenge);

    @Query("SELECT * FROM no_spend_challenges WHERE user_id = :userId AND is_active = 1 ORDER BY challenge_id DESC LIMIT 1")
    LiveData<NoSpendChallengeEntity> getActiveChallenge(long userId);

    @Query("SELECT * FROM no_spend_challenges WHERE user_id = :userId AND is_active = 1 ORDER BY challenge_id DESC LIMIT 1")
    NoSpendChallengeEntity getActiveChallengeSync(long userId);

    @Query("SELECT * FROM no_spend_challenges WHERE user_id = :userId ORDER BY challenge_id DESC")
    List<NoSpendChallengeEntity> getAllChallengesSync(long userId);

    @Query("UPDATE no_spend_challenges SET is_active = 0 WHERE user_id = :userId AND is_active = 1")
    void deactivateActiveChallenges(long userId);

    @Query("DELETE FROM no_spend_challenges WHERE user_id = :userId")
    void deleteAllForUser(long userId);

    @Query("UPDATE no_spend_challenges SET user_id = :newUserId WHERE user_id = 0")
    void migrateGuestChallenges(long newUserId);
}
