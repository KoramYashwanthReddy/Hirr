package com.hyrrapp.modules.velocity.repository;

import com.hyrrapp.modules.velocity.entity.ReferralVelocityEnforcementEntity;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ReferralVelocityEnforcementRepository extends JpaRepository<ReferralVelocityEnforcementEntity, Long> {

    Optional<ReferralVelocityEnforcementEntity> findByEnforcementReference(String enforcementReference);

    Optional<ReferralVelocityEnforcementEntity> findFirstByRateLimitKeyAndActiveTrueAndBlockedUntilAfter(
            String rateLimitKey,
            LocalDateTime now
    );

    Optional<ReferralVelocityEnforcementEntity> findFirstByActorIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(
            String actorId,
            VelocityActivityType activityType,
            LocalDateTime now
    );

    Optional<ReferralVelocityEnforcementEntity> findFirstByActorIdAndActiveTrueAndBlockedUntilAfter(
            String actorId,
            LocalDateTime now
    );

    long countByActiveTrue();

    @Query("SELECT e FROM ReferralVelocityEnforcementEntity e WHERE (:companyId IS NULL OR e.companyId IS NULL OR e.companyId = :companyId) " +
           "AND (:active IS NULL OR e.active = :active) " +
           "AND (:activityType IS NULL OR e.activityType = :activityType) " +
           "AND (:actorId IS NULL OR e.actorId = :actorId)")
    Page<ReferralVelocityEnforcementEntity> searchEnforcements(
            @Param("companyId") Long companyId,
            @Param("active") Boolean active,
            @Param("activityType") VelocityActivityType activityType,
            @Param("actorId") String actorId,
            Pageable pageable
    );
}

