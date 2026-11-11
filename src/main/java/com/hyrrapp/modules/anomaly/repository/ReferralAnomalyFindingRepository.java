package com.hyrrapp.modules.anomaly.repository;

import com.hyrrapp.modules.anomaly.entity.ReferralAnomalyFindingEntity;
import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralAnomalyFindingRepository extends JpaRepository<ReferralAnomalyFindingEntity, Long> {

    Optional<ReferralAnomalyFindingEntity> findByFindingReference(String findingReference);

    Optional<ReferralAnomalyFindingEntity> findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(
            String subjectId,
            String ruleCode,
            LocalDateTime after
    );

    List<ReferralAnomalyFindingEntity> findBySubjectIdAndDetectedAtAfter(String subjectId, LocalDateTime after);

    long countByAnomalyCategory(AnomalyCategory anomalyCategory);

    long countBySeverity(AnomalySeverity severity);

    @Query("SELECT COUNT(f) FROM ReferralAnomalyFindingEntity f WHERE f.detectedAt >= :since")
    long countFindingsSince(@Param("since") LocalDateTime since);

    @Query("SELECT f FROM ReferralAnomalyFindingEntity f WHERE (:companyId IS NULL OR f.companyId IS NULL OR f.companyId = :companyId) " +
           "AND (:category IS NULL OR f.anomalyCategory = :category) " +
           "AND (:severity IS NULL OR f.severity = :severity) " +
           "AND (:subjectId IS NULL OR f.subjectId = :subjectId)")
    Page<ReferralAnomalyFindingEntity> searchFindings(
            @Param("companyId") Long companyId,
            @Param("category") AnomalyCategory category,
            @Param("severity") AnomalySeverity severity,
            @Param("subjectId") String subjectId,
            Pageable pageable
    );
}

