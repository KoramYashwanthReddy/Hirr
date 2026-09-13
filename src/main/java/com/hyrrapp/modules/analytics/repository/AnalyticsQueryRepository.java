package com.hyrrapp.modules.analytics.repository;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface AnalyticsQueryRepository extends JpaRepository<JobApplication, Long> {

    @Query("""
        SELECT count(a) FROM JobApplication a WHERE a.user.id = :userId
    """)
    long countByUserId(Long userId);

    @Query("""
        SELECT count(a) FROM JobApplication a WHERE a.user.id = :userId AND a.status NOT IN ('REJECTED', 'WITHDRAWN', 'OFFER')
    """)
    long countActiveByUserId(Long userId);

    @Query("""
        SELECT count(a) FROM JobApplication a WHERE a.user.id = :userId AND a.status = :status
    """)
    long countByUserIdAndStatus(Long userId, ApplicationStatus status);

    @Query("""
        SELECT a.status, count(a) FROM JobApplication a WHERE a.user.id = :userId GROUP BY a.status
    """)
    List<Object[]> findStatusDistributionByUserId(Long userId);

    @Query("""
        SELECT a.companyName, count(a),
               sum(CASE WHEN a.status = 'INTERVIEW' THEN 1 ELSE 0 END),
               sum(CASE WHEN a.status = 'OFFER' THEN 1 ELSE 0 END),
               sum(CASE WHEN a.status = 'REJECTED' THEN 1 ELSE 0 END)
        FROM JobApplication a
        WHERE a.user.id = :userId
        GROUP BY a.companyName
        ORDER BY count(a) DESC
    """)
    List<Object[]> findCompanyAnalyticsByUserId(Long userId);

    @Query("""
        SELECT a.jobTitle, count(a),
               sum(CASE WHEN a.status = 'INTERVIEW' THEN 1 ELSE 0 END),
               sum(CASE WHEN a.status = 'OFFER' THEN 1 ELSE 0 END)
        FROM JobApplication a
        WHERE a.user.id = :userId
        GROUP BY a.jobTitle
        ORDER BY count(a) DESC
    """)
    List<Object[]> findJobTitleAnalyticsByUserId(Long userId);

    @Query("""
        SELECT a.location, count(a),
               sum(CASE WHEN a.status = 'OFFER' THEN 1 ELSE 0 END)
        FROM JobApplication a
        WHERE a.user.id = :userId AND a.location IS NOT NULL
        GROUP BY a.location
        ORDER BY count(a) DESC
    """)
    List<Object[]> findLocationAnalyticsByUserId(Long userId);

    @Query("""
        SELECT a.employmentType, count(a),
               sum(CASE WHEN a.status = 'OFFER' THEN 1 ELSE 0 END)
        FROM JobApplication a
        WHERE a.user.id = :userId AND a.employmentType IS NOT NULL
        GROUP BY a.employmentType
    """)
    List<Object[]> findEmploymentTypeAnalyticsByUserId(Long userId);

    @Query("""
        SELECT count(i) FROM Interview i WHERE i.application.user.id = :userId
    """)
    long countInterviewsByUserId(Long userId);

    @Query("""
        SELECT i.status, count(i) FROM Interview i WHERE i.application.user.id = :userId GROUP BY i.status
    """)
    List<Object[]> findInterviewStatusDistributionByUserId(Long userId);

    @Query("""
        SELECT avg(i.durationMinutes) FROM Interview i WHERE i.application.user.id = :userId
    """)
    Double findAverageInterviewDurationByUserId(Long userId);

    @Query("""
        SELECT a FROM JobApplication a WHERE a.user.id = :userId AND a.appliedDate BETWEEN :from AND :to ORDER BY a.appliedDate ASC
    """)
    List<JobApplication> findByUserIdAndAppliedDateBetween(Long userId, LocalDate from, LocalDate to);
}
