package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IdentityUserRepository extends JpaRepository<IdentityUser, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update IdentityUser u set u.failedAuthCount = case when u.lockedUntil is not null and u.lockedUntil <= :now then 1 else u.failedAuthCount + 1 end, " +
            "u.lockedUntil = case when (case when u.lockedUntil is not null and u.lockedUntil <= :now then 1 else u.failedAuthCount + 1 end) >= 5 " +
            "then :lockUntil when u.lockedUntil is not null and u.lockedUntil <= :now then null else u.lockedUntil end " +
            "where u.id = :userId")
    int recordFailedAuthentication(@Param("userId") Long userId,
                                   @Param("now") java.time.LocalDateTime now,
                                   @Param("lockUntil") java.time.LocalDateTime lockUntil);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update IdentityUser u set u.failedAuthCount = 0, u.lockedUntil = null, " +
            "u.lastAuthenticatedAt = :authenticatedAt where u.id = :userId")
    int recordSuccessfulAuthentication(@Param("userId") Long userId,
                                       @Param("authenticatedAt") java.time.LocalDateTime authenticatedAt);

    Optional<IdentityUser> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from IdentityUser u where u.email = :email")
    Optional<IdentityUser> findByEmailForUpdate(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from IdentityUser u where u.id = :id")
    Optional<IdentityUser> findByIdForUpdate(@Param("id") Long id);

    boolean existsByEmail(String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update IdentityUser u set u.credentialVersion = u.credentialVersion + 1 where u.id = :id")
    int incrementCredentialVersion(@Param("id") Long id);
}
