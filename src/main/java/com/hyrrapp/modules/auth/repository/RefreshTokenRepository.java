package com.hyrrapp.modules.auth.repository;

import com.hyrrapp.modules.auth.entity.RefreshToken;
import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RefreshToken r where r.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    List<RefreshToken> findAllByUserAndRevokedFalse(User user);

    List<RefreshToken> findAllByUser_EmailIgnoreCaseAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
            String email, Instant now);

    boolean existsByUser_EmailIgnoreCaseAndSessionIdAndRevokedFalseAndExpiresAtAfter(
            String email, String sessionId, Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken r set r.revoked = true, r.revokedAt = :now, r.revokedReason = :reason " +
            "where lower(r.user.email) = lower(:email) and r.sessionId = :sessionId and r.revoked = false")
    int revokeSession(@Param("email") String email, @Param("sessionId") String sessionId,
                      @Param("now") Instant now, @Param("reason") String reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken r set r.revoked = true, r.revokedAt = :now, r.revokedReason = :reason " +
            "where lower(r.user.email) = lower(:email) and r.sessionId <> :currentSessionId " +
            "and r.revoked = false and r.expiresAt > :now")
    int revokeOtherSessions(@Param("email") String email, @Param("currentSessionId") String currentSessionId,
                            @Param("now") Instant now, @Param("reason") String reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE RefreshToken r SET r.revoked = true, r.revokedAt = :now, r.revokedReason = :reason " +
           "WHERE r.user = :user AND r.revoked = false")
    int revokeAllForUser(@Param("user") User user, @Param("now") Instant now, @Param("reason") String reason);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM RefreshToken r WHERE r.expiresAt < :threshold OR (r.revoked = true AND r.revokedAt < :threshold)")
    int deleteOldTokens(@Param("threshold") Instant threshold);
}
