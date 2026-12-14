package com.hyrrapp.modules.velocity.repository;

import com.hyrrapp.modules.velocity.entity.ReferralVelocityEventEntity;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ReferralVelocityEventRepository extends JpaRepository<ReferralVelocityEventEntity, Long> {

    Optional<ReferralVelocityEventEntity> findByEventReference(String eventReference);

    long countByActivityType(VelocityActivityType activityType);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndActivityType(Long companyId, VelocityActivityType activityType);

    long countByActionTaken(VelocityEnforcementAction actionTaken);

    long countByCompanyIdAndActionTaken(Long companyId, VelocityEnforcementAction actionTaken);

    @Query("SELECT COUNT(e) FROM ReferralVelocityEventEntity e WHERE e.actionTaken IN ('THROTTLE', 'TEMPORARILY_BLOCK', 'REFER_FOR_RISK_ASSESSMENT')")
    long countTotalThrottledOrBlocked();

    @Query("SELECT e FROM ReferralVelocityEventEntity e WHERE (:companyId IS NULL OR e.companyId = :companyId) " +
           "AND (:activityType IS NULL OR e.activityType = :activityType) " +
           "AND (:actionTaken IS NULL OR e.actionTaken = :actionTaken) " +
           "AND (:actorId IS NULL OR e.actorId = :actorId)")
    Page<ReferralVelocityEventEntity> searchEvents(
            @Param("companyId") Long companyId,
            @Param("activityType") VelocityActivityType activityType,
            @Param("actionTaken") VelocityEnforcementAction actionTaken,
            @Param("actorId") String actorId,
            Pageable pageable
    );

    @Query("SELECT COUNT(e) FROM ReferralVelocityEventEntity e WHERE e.rateLimitKey = :rateLimitKey AND e.createdAt >= :since")
    long countEventsByKeySince(
            @Param("rateLimitKey") String rateLimitKey,
            @Param("since") LocalDateTime since
    );
}

