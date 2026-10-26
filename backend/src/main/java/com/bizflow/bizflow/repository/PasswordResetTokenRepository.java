package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.auth.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    /**
     * The user's current (newest unused) code with a row lock, so concurrent attempts cannot both redeem it
     * or slip past the failed-attempt limit.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordResetToken> findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(Long userId);

    // Used to throttle repeat reset emails to the same account.
    boolean existsByUserIdAndCreatedAtAfter(Long userId, Instant since);

    /**
     * Marks every still-unused code of the user as used, so only the newest code (or none) works.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE PasswordResetToken t SET t.usedAt = :now WHERE t.userId = :userId AND t.usedAt IS NULL")
    void invalidateUnusedTokens(@Param("userId") Long userId, @Param("now") Instant now);
}
