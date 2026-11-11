package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, Long>, JpaSpecificationExecutor<Interview> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"application", "application.user"})
    @Query("SELECT i FROM Interview i JOIN i.application a LEFT JOIN a.user u WHERE " +
            "(:query = '' OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(a.jobTitle, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(CAST(i.status AS string)) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(CAST(i.id AS string)) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY i.id ASC")
    List<Interview> searchGlobal(@Param("query") String query,
                                 org.springframework.data.domain.Pageable pageable);

    List<Interview> findByApplicationIdOrderByScheduledAtAsc(Long applicationId);
    List<Interview> findByApplicationIdInOrderByScheduledAtAsc(Collection<Long> applicationIds);

    List<Interview> findByCompanyIdAndCreatedAtBetween(Long companyId, LocalDateTime start, LocalDateTime end);

    // ─── MODULE 11 TENANT ISOLATION RECRUITMENT FOUNDATION ───
    Optional<Interview> findByIdAndCompanyId(Long id, Long companyId);

    List<Interview> findByCompanyIdAndApplicationId(Long companyId, Long applicationId);

    Optional<Interview> findByIdAndApplicationUserId(Long id, Long userId);

    List<Interview> findByApplicationUserIdAndStatusIn(Long userId, Collection<InterviewStatus> statuses);

    List<Interview> findByInterviewerId(Long interviewerId);

    List<Interview> findByInterviewerIdAndStatusIn(Long interviewerId, Collection<InterviewStatus> statuses);

    List<Interview> findByInterviewerIdAndStatus(Long interviewerId, InterviewStatus status);

    List<Interview> findAllByOrderByScheduledAtDesc();

    long countByStatus(InterviewStatus status);

    long countByStatusIn(Collection<InterviewStatus> statuses);

    long countByCreatedAtBefore(LocalDateTime timestamp);

    long countByStatusInAndCreatedAtBefore(Collection<InterviewStatus> statuses, LocalDateTime timestamp);

    long countByStatusAndCreatedAtBefore(InterviewStatus status, LocalDateTime timestamp);

    long countByApplicationUserId(Long userId);

    long countByApplicationUserIdAndStatus(Long userId, InterviewStatus status);

    long countByApplicationUserIdAndStatusIn(Long userId, Collection<InterviewStatus> statuses);

    long countByApplicationUserIdAndCreatedAtBetween(Long userId, LocalDateTime start, LocalDateTime end);

    long countByApplicationUserIdAndStatusInAndCreatedAtBetween(Long userId, Collection<InterviewStatus> statuses, LocalDateTime start, LocalDateTime end);

    long countByApplicationUserIdAndStatusAndCreatedAtBetween(Long userId, InterviewStatus status, LocalDateTime start, LocalDateTime end);

    long countByApplicationUserIdAndStatusInAndScheduledAtAfter(Long userId, Collection<InterviewStatus> statuses, LocalDateTime now);

    long countByApplicationUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);

    @Query("SELECT i.status AS status, COUNT(i) AS count FROM Interview i WHERE i.application.user.id = :userId GROUP BY i.status")
    List<com.hyrrapp.modules.dashboard.projection.InterviewStatusCountProjection> countInterviewsByStatusGrouped(@Param("userId") Long userId);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application WHERE i.application.user.id = :userId AND i.status IN :statuses AND i.scheduledAt >= :now ORDER BY i.scheduledAt ASC")
    List<Interview> findUpcomingInterviews(@Param("userId") Long userId, @Param("statuses") Collection<InterviewStatus> statuses, @Param("now") LocalDateTime now, org.springframework.data.domain.Pageable pageable);

    List<Interview> findByApplicationUserIdOrderByCreatedAtDesc(Long userId, org.springframework.data.domain.Pageable pageable);

    long countByApplicationCompanyNameIgnoreCase(String companyName);

    org.springframework.data.domain.Page<Interview> findByApplicationCompanyNameIgnoreCase(String companyName, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<Interview> findByApplicationCompanyId(Long companyId, org.springframework.data.domain.Pageable pageable);

    List<Interview> findByApplicationCompanyId(Long companyId);

    long countByApplicationCompanyIdAndStatus(Long companyId, InterviewStatus status);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application app " +
           "WHERE i.status = 'COMPLETED' " +
           "AND i.scheduledAt <= :cutoff " +
           "AND (i.notes IS NULL OR TRIM(i.notes) = '')")
    List<Interview> findInterviewsWithOverdueFeedback(@Param("cutoff") LocalDateTime cutoff, org.springframework.data.domain.Pageable pageable);

    long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    List<Interview> findByStatusIn(Collection<InterviewStatus> statuses);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application app " +
           "WHERE app.status NOT IN ('REJECTED', 'OFFER', 'WITHDRAWN') " +
           "ORDER BY app.id ASC, i.scheduledAt ASC")
    List<Interview> findActiveInterviewsForPendingApplications();

    // ─── MODULE 33 INTERVIEW ANALYTICS QUERIES ───
    @Query("SELECT COUNT(i) FROM Interview i WHERE i.application.companyId = :companyId")
    long countByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(i) FROM Interview i WHERE i.application.companyId = :companyId AND i.status = :status")
    long countByCompanyIdAndStatus(@Param("companyId") Long companyId, @Param("status") InterviewStatus status);

    @Query("SELECT COUNT(i) FROM Interview i WHERE i.companyId = :companyId AND i.status = :status " +
            "AND i.scheduledAt < :cutoff AND NOT EXISTS " +
            "(SELECT e.id FROM InterviewEvaluation e WHERE e.interview.id = i.id)")
    long countOverdueUnevaluatedByCompany(@Param("companyId") Long companyId,
                                          @Param("status") InterviewStatus status,
                                          @Param("cutoff") LocalDateTime cutoff);

    @Query("SELECT COUNT(i) FROM Interview i WHERE i.application.companyId = :companyId AND i.status = :status AND i.scheduledAt BETWEEN :start AND :end")
    long countByCompanyIdAndStatusAndScheduledAtBetween(@Param("companyId") Long companyId, @Param("status") InterviewStatus status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT i.status, count(i) FROM Interview i WHERE i.application.companyId = :companyId GROUP BY i.status")
    List<Object[]> findInterviewStatusDistributionByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application WHERE i.application.companyId = :companyId")
    List<Interview> findByCompanyId(@Param("companyId") Long companyId);
}
