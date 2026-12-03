package com.hyrrapp.modules.auth.repository;

import com.hyrrapp.modules.auth.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PasswordResetToken t join fetch t.user where t.tokenHash = :tokenHash")
    Optional<PasswordResetToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("delete from PasswordResetToken t where t.user.id = :userId and t.consumedAt is null")
    int deleteOutstandingForUser(@Param("userId") Long userId);

    boolean existsByUserIdAndCreatedAtAfter(Long userId, Instant since);

    @Modifying
    @Query("delete from PasswordResetToken t where t.expiresAt < :cutoff or t.consumedAt < :cutoff")
    int deleteExpiredOrConsumedBefore(@Param("cutoff") Instant cutoff);
}
