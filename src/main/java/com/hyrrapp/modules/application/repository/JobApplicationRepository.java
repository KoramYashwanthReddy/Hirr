package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.JobApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long>, JpaSpecificationExecutor<JobApplication> {

    Page<JobApplication> findByUserId(Long userId, Pageable pageable);

    Optional<JobApplication> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    void deleteByIdAndUserId(Long id, Long userId);

    java.util.List<JobApplication> findByUserIdOrderByCreatedAtDesc(Long userId);

    java.util.List<JobApplication> findByUserIdOrderByCreatedAtDesc(Long userId, org.springframework.data.domain.Pageable pageable);

    java.util.List<JobApplication> findAllByOrderByCreatedAtDesc();

    long countByUserId(Long userId);

    long countByCompanyName(String companyName);

    long countByCompanyNameIgnoreCase(String companyName);

    Page<JobApplication> findByCompanyNameIgnoreCase(String companyName, Pageable pageable);

    Page<JobApplication> findByCompanyNameIgnoreCaseAndStatus(String companyName, com.hyrrapp.modules.application.entity.ApplicationStatus status, Pageable pageable);

    long countByCompanyNameIgnoreCaseAndStatus(String companyName, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByStatus(com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByUserIdAndStatus(Long userId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByUserIdAndStatusIn(Long userId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses);

    long countByUserIdAndCreatedAtAfter(Long userId, java.time.LocalDateTime after);

    Page<JobApplication> findByJobTitleIgnoreCaseAndCompanyNameIgnoreCase(String jobTitle, String companyName, Pageable pageable);

    Page<JobApplication> findByJobTitleIgnoreCase(String jobTitle, Pageable pageable);

    long countByJobTitleIgnoreCase(String jobTitle);

    long countByJobTitleIgnoreCaseAndCompanyNameIgnoreCase(String jobTitle, String companyName);

    @org.springframework.data.jpa.repository.Query("SELECT j.status AS status, COUNT(j) AS count FROM JobApplication j WHERE j.user.id = :userId GROUP BY j.status")
    java.util.List<com.hyrrapp.modules.dashboard.projection.ApplicationStatusCountProjection> countApplicationsByStatusGrouped(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT j.createdAt FROM JobApplication j WHERE j.user.id = :userId AND j.createdAt >= :since ORDER BY j.createdAt ASC")
    java.util.List<java.time.LocalDateTime> findApplicationCreationTimestampsSince(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);

    @org.springframework.data.jpa.repository.Query("SELECT j.jobTitle AS role, COUNT(j) AS count FROM JobApplication j GROUP BY j.jobTitle ORDER BY COUNT(j) DESC")
    java.util.List<Object[]> countByJobTitleGrouped();

    long countByCreatedAtBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE a.user.id IN :userIds ORDER BY a.createdAt DESC")
    java.util.List<JobApplication> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);

    // ─── MODULE 21 JOB APPLICATION LIFECYCLE QUERIES ───
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE a.id = :id")
    Optional<JobApplication> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<JobApplication> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByIdAndCompanyId(Long id, Long companyId);

    Optional<JobApplication> findTopByJobIdAndUserIdOrderByCreatedAtDesc(Long jobId, Long userId);

    Page<JobApplication> findByJobId(Long jobId, Pageable pageable);

    Page<JobApplication> findByJobIdAndStatus(Long jobId, com.hyrrapp.modules.application.entity.ApplicationStatus status, Pageable pageable);

    Page<JobApplication> findByCompanyId(Long companyId, Pageable pageable);

    Page<JobApplication> findByCompanyIdAndStatus(Long companyId, com.hyrrapp.modules.application.entity.ApplicationStatus status, Pageable pageable);

    Optional<JobApplication> findByJobIdAndUserId(Long jobId, Long userId);

    java.util.List<JobApplication> findByJobIdAndUserIdOrderByCreatedAtDesc(Long jobId, Long userId);

    Optional<JobApplication> findTopByJobIdAndUserIdAndStatusOrderByCreatedAtDesc(Long jobId, Long userId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    boolean existsByJobIdAndUserId(Long jobId, Long userId);

    boolean existsByJobIdAndUserIdAndStatusNotIn(Long jobId, Long userId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses);

    long countByJobId(Long jobId);

    long countByJobIdAndStatus(Long jobId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByCompanyIdAndJobIdAndStatus(Long companyId, Long jobId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByCompanyId(Long companyId);

    java.util.List<JobApplication> findByUserIdAndCompanyIdOrderByCreatedAtDesc(Long userId, Long companyId);

    boolean existsByUserIdAndCompanyId(Long userId, Long companyId);

    long countByCompanyIdAndStatus(Long companyId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    // ─── MODULE 22 RECRUITMENT PIPELINE & ASSIGNMENT QUERIES ───
    Page<JobApplication> findByAssignedRecruiterId(Long assignedRecruiterId, Pageable pageable);

    Page<JobApplication> findByCompanyIdAndAssignedRecruiterId(Long companyId, Long assignedRecruiterId, Pageable pageable);

    long countByCompanyIdAndAssignedRecruiterId(Long companyId, Long assignedRecruiterId);

    long countByAssignedRecruiterId(Long assignedRecruiterId);

    // ─── MODULE 15 ATS OPERATIONAL METRICS QUERIES ───
    long countByCompanyIdAndAssignedRecruiterIdIsNull(Long companyId);

    long countByJobIdAndAssignedRecruiterIdIsNull(Long jobId);

    long countByCompanyIdAndStatusInAndUpdatedAtBefore(Long companyId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses, java.time.LocalDateTime before);

    long countByJobIdAndStatusInAndUpdatedAtBefore(Long jobId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses, java.time.LocalDateTime before);

    long countByCompanyIdAndCreatedAtAfter(Long companyId, java.time.LocalDateTime after);

    long countByJobIdAndCreatedAtAfter(Long jobId, java.time.LocalDateTime after);

    // ─── MODULE 33 ANALYTICS & REPORTING QUERIES ───
    long countByCompanyIdAndStatusIn(Long companyId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses);

    long countByCompanyIdAndCreatedAtBetween(Long companyId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countByCompanyIdAndStatusAndCreatedAtBetween(Long companyId, com.hyrrapp.modules.application.entity.ApplicationStatus status, java.time.LocalDateTime start, java.time.LocalDateTime end);

    java.util.List<JobApplication> findByCompanyId(Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE a.user.id = :userId AND ((a.jobId IS NULL AND a.companyId = :companyId) OR (a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.companyId = :companyId) AND (a.companyId IS NULL OR a.companyId = :companyId))) ORDER BY a.createdAt DESC")
    java.util.List<JobApplication> findRecruiterVisibleApplicationsForCandidate(
            @org.springframework.data.repository.query.Param("userId") Long userId,
            @org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE ((a.jobId IS NULL AND a.companyId IN :companyIds) OR (a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.companyId IN :companyIds AND (a.companyId IS NULL OR j.companyId = a.companyId)) AND (a.companyId IS NULL OR a.companyId IN :companyIds))) ORDER BY a.createdAt DESC")
    java.util.List<JobApplication> findRecruiterVisibleApplicationsForCompanies(
            @org.springframework.data.repository.query.Param("companyIds") java.util.Collection<Long> companyIds);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE ((a.jobId IS NULL AND a.companyId = :companyId) OR (a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.companyId = :companyId) AND (a.companyId IS NULL OR a.companyId = :companyId))) ORDER BY a.createdAt DESC")
    java.util.List<JobApplication> findRecruiterVisibleApplicationsForCompany(
            @org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE ((a.jobId IS NULL AND a.companyId = :companyId) OR (a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.companyId = :companyId) AND (a.companyId IS NULL OR a.companyId = :companyId))) ORDER BY a.createdAt DESC")
    org.springframework.data.domain.Page<JobApplication> findRecruiterVisibleApplicationsForCompany(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            org.springframework.data.domain.Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT count(a) FROM JobApplication a WHERE ((a.jobId IS NULL AND a.companyId = :companyId) OR (a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.companyId = :companyId) AND (a.companyId IS NULL OR a.companyId = :companyId)))")
    long countRecruiterVisibleApplicationsForCompany(
            @org.springframework.data.repository.query.Param("companyId") Long companyId);

    java.util.List<JobApplication> findByCompanyIdAndCreatedAtBetween(Long companyId, java.time.LocalDateTime start, java.time.LocalDateTime end);
    java.util.List<JobApplication> findByCompanyIdAndJobIdAndCreatedAtBetween(Long companyId, Long jobId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    @org.springframework.data.jpa.repository.Query("SELECT a.status, count(a) FROM JobApplication a WHERE a.companyId = :companyId GROUP BY a.status")
    java.util.List<Object[]> findStatusDistributionByCompanyId(@org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT a.jobId, count(a) FROM JobApplication a WHERE a.companyId = :companyId AND a.jobId IS NOT NULL GROUP BY a.jobId")
    java.util.List<Object[]> findJobApplicationCountsByCompanyId(@org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT a.status, count(a) FROM JobApplication a WHERE a.jobId = :jobId GROUP BY a.status")
    java.util.List<Object[]> findStatusDistributionByJobId(@org.springframework.data.repository.query.Param("jobId") Long jobId);

    // ─── MODULE 28 RECRUITER & WORKFLOW ANALYTICS QUERIES ───
    long countByCompanyIdAndAssignedRecruiterIdAndStatus(Long companyId, Long assignedRecruiterId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByCompanyIdAndAssignedRecruiterIdAndStatusIn(Long companyId, Long assignedRecruiterId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses);

    long countByAssignedRecruiterIdAndStatus(Long assignedRecruiterId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByAssignedRecruiterIdAndStatusIn(Long assignedRecruiterId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses);

    java.util.List<JobApplication> findByCompanyIdAndAssignedRecruiterId(Long companyId, Long assignedRecruiterId);

    @org.springframework.data.jpa.repository.Query("SELECT a.status, count(a) FROM JobApplication a WHERE a.assignedRecruiterId = :recruiterId GROUP BY a.status")
    java.util.List<Object[]> findStatusDistributionByRecruiterId(@org.springframework.data.repository.query.Param("recruiterId") Long recruiterId);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.userId = :userId) ORDER BY a.createdAt DESC")
    java.util.List<JobApplication> findApplicationsForIndividualPoster(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT count(a) FROM JobApplication a WHERE a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.userId = :userId)")
    long countApplicationsForIndividualPoster(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT count(a) FROM JobApplication a WHERE a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.userId = :userId) AND a.status = :status")
    long countApplicationsForIndividualPosterAndStatus(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.application.entity.ApplicationStatus status);

    @org.springframework.data.jpa.repository.Query("SELECT count(a) FROM JobApplication a WHERE a.jobId IN (SELECT j.id FROM JobPosting j WHERE j.userId = :userId) AND a.createdAt >= :start AND a.createdAt <= :end")
    long countApplicationsForIndividualPosterBetween(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start, @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end);
}


