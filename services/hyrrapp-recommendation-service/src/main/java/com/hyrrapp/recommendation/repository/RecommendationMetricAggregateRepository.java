package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.RecommendationMetricAggregate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationMetricAggregateRepository extends JpaRepository<RecommendationMetricAggregate, Long> {

    Optional<RecommendationMetricAggregate> findByAlgorithmVersionAndReportingWindow(String algorithmVersion, String reportingWindow);

    List<RecommendationMetricAggregate> findByReportingWindow(String reportingWindow);

    List<RecommendationMetricAggregate> findByAlgorithmVersion(String algorithmVersion);
}
