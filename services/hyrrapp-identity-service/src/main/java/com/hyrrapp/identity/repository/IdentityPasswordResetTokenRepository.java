package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityPasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface IdentityPasswordResetTokenRepository extends JpaRepository<IdentityPasswordResetToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from IdentityPasswordResetToken t join fetch t.user where t.tokenHash = :tokenHash")
    Optional<IdentityPasswordResetToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("delete from IdentityPasswordResetToken t where t.user.id = :userId and t.consumedAt is null")
    int deleteOutstandingForUser(@Param("userId") Long userId);

    boolean existsByUserIdAndCreatedAtAfter(Long userId, Instant since);

    @Modifying
    @Query("delete from IdentityPasswordResetToken t where t.expiresAt < :cutoff or t.consumedAt < :cutoff")
    int deleteExpiredOrConsumedBefore(@Param("cutoff") Instant cutoff);
}
