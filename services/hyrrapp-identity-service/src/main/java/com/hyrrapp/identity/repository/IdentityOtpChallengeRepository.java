package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityOtpChallenge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface IdentityOtpChallengeRepository extends JpaRepository<IdentityOtpChallenge, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from IdentityOtpChallenge c left join fetch c.user where c.challengeTokenHash = :tokenHash")
    Optional<IdentityOtpChallenge> findByChallengeTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<IdentityOtpChallenge> findTopByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
            String email, String purpose);

    Optional<IdentityOtpChallenge> findTopByEmailAndPurposeOrderByCreatedAtDesc(String email, String purpose);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from IdentityOtpChallenge c where c.expiresAt < :cutoff or c.consumedAt < :cutoff")
    int deleteExpiredOrConsumedBefore(@Param("cutoff") Instant cutoff);
}
