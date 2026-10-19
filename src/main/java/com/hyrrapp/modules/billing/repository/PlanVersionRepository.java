package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanVersionEntity;
import com.hyrrapp.modules.billing.entity.PlanVersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanVersionRepository extends JpaRepository<PlanVersionEntity, Long> {

    Optional<PlanVersionEntity> findByPlanIdAndVersionNumber(Long planId, Integer versionNumber);

    List<PlanVersionEntity> findByPlanIdOrderByVersionNumberDesc(Long planId);

    Optional<PlanVersionEntity> findFirstByPlanIdAndStatusOrderByVersionNumberDesc(Long planId, PlanVersionStatus status);

    List<PlanVersionEntity> findByStatus(PlanVersionStatus status);

    long countByStatus(PlanVersionStatus status);

    List<PlanVersionEntity> findByStatusAndScheduledPublishAtLessThanEqual(PlanVersionStatus status, java.time.LocalDateTime scheduledPublishAt);

    List<PlanVersionEntity> findTop10ByStatusOrderByPublishedAtDesc(PlanVersionStatus status);

    List<PlanVersionEntity> findByPlanIdAndStatus(Long planId, PlanVersionStatus status);

    Optional<PlanVersionEntity> findFirstByPlanIdOrderByVersionNumberDesc(Long planId);
}
