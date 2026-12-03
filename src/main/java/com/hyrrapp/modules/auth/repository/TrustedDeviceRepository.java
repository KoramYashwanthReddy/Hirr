package com.hyrrapp.modules.auth.repository;

import com.hyrrapp.modules.auth.entity.TrustedDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TrustedDeviceRepository extends JpaRepository<TrustedDevice, Long> {

    Optional<TrustedDevice> findByUser_IdAndTokenHashAndRevokedAtIsNullAndExpiresAtAfter(
            Long userId, String tokenHash, Instant now);

    Optional<TrustedDevice> findByUser_IdAndTokenHashAndRevokedAtIsNull(Long userId, String tokenHash);

    List<TrustedDevice> findAllByUser_IdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
            Long userId, Instant now);

    Optional<TrustedDevice> findByIdAndUser_IdAndRevokedAtIsNull(Long id, Long userId);

    @Modifying
    @Query("update TrustedDevice d set d.revokedAt = :now where d.user.id = :userId and d.revokedAt is null")
    int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now);
}
