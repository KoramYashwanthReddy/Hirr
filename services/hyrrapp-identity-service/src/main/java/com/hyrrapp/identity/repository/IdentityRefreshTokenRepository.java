package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityRefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface IdentityRefreshTokenRepository extends JpaRepository<IdentityRefreshToken, Long> {

    Optional<IdentityRefreshToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from IdentityRefreshToken r where r.tokenHash = :tokenHash")
    Optional<IdentityRefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from IdentityRefreshToken r where r.id = :id")
    Optional<IdentityRefreshToken> findByIdForUpdate(@Param("id") Long id);

    List<IdentityRefreshToken> findByUserIdAndRevokedFalse(Long userId);

    boolean existsByIdAndUserIdAndRevokedFalseAndExpiresAtAfter(Long id, Long userId, Instant now);

    @Modifying
    @Query("UPDATE IdentityRefreshToken r SET r.revoked = true, r.revokedAt = :revokedAt, r.revokedReason = :reason WHERE r.user.id = :userId AND r.revoked = false")
    int revokeAllByUserId(@Param("userId") Long userId, @Param("revokedAt") Instant revokedAt, @Param("reason") String reason);

    @Modifying
    @Query("UPDATE IdentityRefreshToken r SET r.revoked = true, r.revokedAt = :revokedAt, r.revokedReason = :reason WHERE r.user.id = :userId AND r.id <> :exceptId AND r.revoked = false")
    int revokeAllByUserIdExceptSession(@Param("userId") Long userId, @Param("exceptId") Long exceptId,
                                       @Param("revokedAt") Instant revokedAt, @Param("reason") String reason);

    @Modifying
    @Query("DELETE FROM IdentityRefreshToken r WHERE r.expiresAt < :now")
    int deleteExpiredTokens(@Param("now") Instant now);
}
