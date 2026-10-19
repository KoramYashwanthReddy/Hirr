package com.hyrrapp.modules.recommendation.experiment.repository;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.entity.RecommendationExperiment;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationExperimentRepository extends JpaRepository<RecommendationExperiment, Long> {

    Optional<RecommendationExperiment> findByExperimentKey(String experimentKey);

    boolean existsByExperimentKey(String experimentKey);

    List<RecommendationExperiment> findByStatus(ExperimentStatus status);

    @Query("SELECT e FROM RecommendationExperiment e WHERE e.status = :status AND (e.category = :category OR e.category IS NULL) AND (e.companyId = :companyId OR e.companyId IS NULL)")
    List<RecommendationExperiment> findActiveExperimentsForEvaluation(
            @Param("status") ExperimentStatus status,
            @Param("category") RecommendationCategory category,
            @Param("companyId") Long companyId
    );

    @Query("SELECT e FROM RecommendationExperiment e WHERE (:status IS NULL OR e.status = :status) " +
           "AND (:category IS NULL OR e.category = :category) " +
           "AND (:companyId IS NULL OR e.companyId = :companyId)")
    Page<RecommendationExperiment> findWithFilters(
            @Param("status") ExperimentStatus status,
            @Param("category") RecommendationCategory category,
            @Param("companyId") Long companyId,
            Pageable pageable
    );
}
