package com.hyrrapp.modules.recommendation.experiment.repository;

import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExperimentAssignmentRepository extends JpaRepository<ExperimentAssignment, Long> {

    Optional<ExperimentAssignment> findByExperimentIdAndUnitId(Long experimentId, String unitId);

    long countByExperimentId(Long experimentId);

    long countByExperimentIdAndVariantId(Long experimentId, Long variantId);

    @Query("SELECT a.variantId, COUNT(a) FROM ExperimentAssignment a WHERE a.experimentId = :experimentId GROUP BY a.variantId")
    List<Object[]> countAssignmentsGroupedByVariant(@Param("experimentId") Long experimentId);
}
