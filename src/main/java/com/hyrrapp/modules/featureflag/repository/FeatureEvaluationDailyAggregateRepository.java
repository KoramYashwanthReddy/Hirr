package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationDailyAggregate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureEvaluationDailyAggregateRepository extends JpaRepository<FeatureEvaluationDailyAggregate, Long> {

    Optional<FeatureEvaluationDailyAggregate> findByBucketDateAndFeatureKeyAndEnvironmentKeyAndCompanyId(
            LocalDate bucketDate,
            String featureKey,
            String environmentKey,
            Long companyId
    );

    @Query("SELECT a FROM FeatureEvaluationDailyAggregate a WHERE a.bucketDate >= :start AND a.bucketDate <= :end " +
            "AND (:featureKey IS NULL OR a.featureKey = :featureKey) " +
            "AND (:environmentKey IS NULL OR a.environmentKey = :environmentKey) " +
            "AND (:companyId IS NULL OR a.companyId = :companyId) " +
            "ORDER BY a.bucketDate ASC")
    List<FeatureEvaluationDailyAggregate> findAggregates(
            @Param("start") LocalDate start,
            @Param("end") LocalDate end,
            @Param("featureKey") String featureKey,
            @Param("environmentKey") String environmentKey,
            @Param("companyId") Long companyId
    );
}
