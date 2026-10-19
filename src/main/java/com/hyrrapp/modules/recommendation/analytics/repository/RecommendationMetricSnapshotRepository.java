package com.hyrrapp.modules.recommendation.analytics.repository;

import com.hyrrapp.modules.recommendation.analytics.entity.RecommendationMetricSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationMetricSnapshotRepository extends JpaRepository<RecommendationMetricSnapshot, Long> {

    Optional<RecommendationMetricSnapshot> findBySnapshotDateAndCategoryAndCompanyIdAndRankingVersion(
            LocalDate snapshotDate,
            String category,
            Long companyId,
            String rankingVersion
    );

    List<RecommendationMetricSnapshot> findBySnapshotDateBetweenAndCategoryOrderBySnapshotDateAsc(
            LocalDate startDate,
            LocalDate endDate,
            String category
    );

    List<RecommendationMetricSnapshot> findByCompanyIdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
            Long companyId,
            LocalDate startDate,
            LocalDate endDate
    );

    List<RecommendationMetricSnapshot> findByRankingVersionAndSnapshotDateBetweenOrderBySnapshotDateAsc(
            String rankingVersion,
            LocalDate startDate,
            LocalDate endDate
    );

    @Query("SELECT s FROM RecommendationMetricSnapshot s WHERE s.category = :category ORDER BY s.snapshotDate DESC LIMIT :limit")
    List<RecommendationMetricSnapshot> findRecentSnapshots(
            @Param("category") String category,
            @Param("limit") int limit
    );
}
