package com.hyrrapp.modules.recruitment.analytics.repository;

import com.hyrrapp.modules.recruitment.analytics.entity.RecruitmentAnalyticsDailyMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentAnalyticsDailyMetricRepository extends JpaRepository<RecruitmentAnalyticsDailyMetric, Long> {

    Optional<RecruitmentAnalyticsDailyMetric> findByCompanyIdAndMetricDate(Long companyId, LocalDate metricDate);

    List<RecruitmentAnalyticsDailyMetric> findByCompanyIdAndMetricDateBetweenOrderByMetricDateAsc(
            Long companyId, LocalDate startDate, LocalDate endDate
    );

    @Query("SELECT m FROM RecruitmentAnalyticsDailyMetric m WHERE m.companyId = :companyId ORDER BY m.metricDate DESC")
    List<RecruitmentAnalyticsDailyMetric> findLatestByCompanyId(@Param("companyId") Long companyId);

    void deleteByCompanyIdAndMetricDate(Long companyId, LocalDate metricDate);
}

