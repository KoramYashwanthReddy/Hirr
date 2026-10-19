package com.hyrrapp.modules.recommendation.experiment.repository;

import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentExposure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ExperimentExposureRepository extends JpaRepository<ExperimentExposure, Long> {

    boolean existsByExperimentIdAndTrackingIdAndTargetId(Long experimentId, String trackingId, Long targetId);

    long countByExperimentId(Long experimentId);

    long countByExperimentIdAndVariantId(Long experimentId, Long variantId);

    @Query("SELECT COUNT(DISTINCT e.unitId) FROM ExperimentExposure e WHERE e.experimentId = :experimentId AND e.variantId = :variantId")
    long countDistinctUnitsByExperimentIdAndVariantId(@Param("experimentId") Long experimentId, @Param("variantId") Long variantId);

    @Query("SELECT e.variantId, COUNT(e) FROM ExperimentExposure e WHERE e.experimentId = :experimentId GROUP BY e.variantId")
    List<Object[]> countExposuresGroupedByVariant(@Param("experimentId") Long experimentId);

    List<ExperimentExposure> findByExperimentIdAndExposedAtBetween(
            Long experimentId,
            LocalDateTime start,
            LocalDateTime end
    );
}
