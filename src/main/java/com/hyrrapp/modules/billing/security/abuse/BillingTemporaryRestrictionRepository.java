package com.hyrrapp.modules.billing.security.abuse;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingTemporaryRestrictionRepository extends JpaRepository<BillingTemporaryRestrictionEntity, Long> {

    Optional<BillingTemporaryRestrictionEntity> findByRestrictionId(String restrictionId);

    @Query("SELECT r FROM BillingTemporaryRestrictionEntity r WHERE " +
            "r.active = true AND " +
            "r.expiresAt > :now AND " +
            "r.targetIdentifier = :targetIdentifier AND " +
            "(r.scope = 'ALL_BILLING' OR r.scope = :scope)")
    List<BillingTemporaryRestrictionEntity> findActiveRestrictionsForTarget(
            @Param("targetIdentifier") String targetIdentifier,
            @Param("scope") String scope,
            @Param("now") LocalDateTime now
    );

    List<BillingTemporaryRestrictionEntity> findByActiveTrueAndExpiresAtAfterOrderByCreatedAtDesc(LocalDateTime now);

    @Query("SELECT r FROM BillingTemporaryRestrictionEntity r WHERE r.active = true AND r.expiresAt <= :now")
    List<BillingTemporaryRestrictionEntity> findExpiredActiveRestrictions(@Param("now") LocalDateTime now);
}

