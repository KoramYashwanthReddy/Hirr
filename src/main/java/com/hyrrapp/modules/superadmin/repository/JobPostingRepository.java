package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JobPostingRepository extends JpaRepository<JobPosting, Long>, JpaSpecificationExecutor<JobPosting> {

    @Modifying(clearAutomatically = true)
    @Query("UPDATE JobPosting j SET j.savedCount = COALESCE(j.savedCount, 0) + 1 WHERE j.id = :jobId")
    int incrementSavedCount(@Param("jobId") Long jobId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE JobPosting j SET j.savedCount = CASE WHEN COALESCE(j.savedCount, 0) > 0 THEN j.savedCount - 1 ELSE 0 END WHERE j.id = :jobId")
    int decrementSavedCount(@Param("jobId") Long jobId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE JobPosting j SET j.savedCount = (SELECT COUNT(s) FROM JobStar s WHERE s.jobId = j.id) WHERE j.id = :jobId")
    int reconcileSavedCount(@Param("jobId") Long jobId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE JobPosting j SET j.savedCount = (SELECT COUNT(s) FROM JobStar s WHERE s.jobId = j.id)")
    int reconcileAllSavedCounts();

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @Modifying(clearAutomatically = true)
    @Query("UPDATE JobPosting j SET j.viewsCount = COALESCE(j.viewsCount, 0) + 1 WHERE j.id = :jobId")
    int incrementViewsCount(@Param("jobId") Long jobId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM JobPosting j WHERE j.id = :jobId")
    java.util.Optional<JobPosting> findByIdForUpdate(@Param("jobId") Long jobId);

    @Query("SELECT j FROM JobPosting j WHERE j.id = :id AND (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED') AND (j.approvalStatus IS NULL OR UPPER(j.approvalStatus) = 'APPROVED') AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP) AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)")
    java.util.Optional<JobPosting> findPublicJobById(@Param("id") Long id);

    java.util.Optional<JobPosting> findByIdAndCompanyId(Long id, Long companyId);

    java.util.Optional<JobPosting> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT j FROM JobPosting j WHERE " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(COALESCE(j.title, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.company, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.skills, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.description, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.department, '')) LIKE LOWER(CONCAT('%', :query, '%'))" +
           ") AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR LOWER(COALESCE(j.status, '')) = LOWER(:status)) AND " +
           "(:company IS NULL OR :company = '' OR :company = 'ALL' OR LOWER(COALESCE(j.company, '')) LIKE LOWER(CONCAT('%', :company, '%'))) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:jobType IS NULL OR :jobType = '' OR :jobType = 'ALL' OR LOWER(COALESCE(j.employmentType, '')) LIKE LOWER(CONCAT('%', :jobType, '%')))")
    Page<JobPosting> searchJobs(@Param("query") String query,
                               @Param("status") String status,
                               @Param("company") String company,
                               @Param("location") String location,
                               @Param("jobType") String jobType,
                               Pageable pageable);

    @Query("SELECT j FROM JobPosting j WHERE " +
           "j.companyId = :companyId AND " +
           "(:query IS NULL OR :query = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.department) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR LOWER(j.status) = LOWER(:status)) AND " +
           "(:department IS NULL OR :department = '' OR :department = 'ALL' OR LOWER(j.department) = LOWER(:department)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%')))")
    Page<JobPosting> searchCompanyJobs(@Param("companyId") Long companyId,
                                      @Param("query") String query,
                                      @Param("status") String status,
                                      @Param("department") String department,
                                      @Param("location") String location,
                                      Pageable pageable);

    @Query("SELECT j FROM JobPosting j WHERE " +
           "j.companyId = :companyId AND " +
           "(:assignedRecruiterId IS NULL OR j.assignedRecruiterId = :assignedRecruiterId) AND " +
           "(:query IS NULL OR :query = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.department) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR LOWER(j.status) = LOWER(:status)) AND " +
           "(:department IS NULL OR :department = '' OR :department = 'ALL' OR LOWER(j.department) = LOWER(:department)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%')))")
    Page<JobPosting> searchCompanyJobs(@Param("companyId") Long companyId,
                                      @Param("assignedRecruiterId") Long assignedRecruiterId,
                                      @Param("query") String query,
                                      @Param("status") String status,
                                      @Param("department") String department,
                                      @Param("location") String location,
                                      Pageable pageable);

    @Query("SELECT j FROM JobPosting j WHERE j.companyId = :companyId AND " +
           "(j.assignedRecruiterId IS NULL OR j.assignedRecruiterId = :recruiterId) AND " +
           "(:query IS NULL OR :query = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.department) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR LOWER(j.status) = LOWER(:status)) AND " +
           "(:department IS NULL OR :department = '' OR :department = 'ALL' OR LOWER(j.department) = LOWER(:department)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%')))")
    Page<JobPosting> searchRecruiterVisibleCompanyJobs(@Param("companyId") Long companyId,
                                                       @Param("recruiterId") Long recruiterId,
                                                       @Param("query") String query,
                                                       @Param("status") String status,
                                                       @Param("department") String department,
                                                       @Param("location") String location,
                                                       Pageable pageable);

    @Query("SELECT j FROM JobPosting j WHERE " +
           "j.companyId = :companyId AND " +
           "(UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED') AND " +
           "(j.approvalStatus IS NULL OR UPPER(j.approvalStatus) = 'APPROVED') AND " +
           "(j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP) AND " +
           "(j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP) AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(COALESCE(j.title, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.department, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.skills, '')) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:department IS NULL OR :department = '' OR :department = 'ALL' OR LOWER(COALESCE(j.department, '')) = LOWER(:department)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:employmentType IS NULL OR :employmentType = '' OR :employmentType = 'ALL' OR LOWER(COALESCE(j.employmentType, '')) LIKE LOWER(CONCAT('%', :employmentType, '%')))")
    Page<JobPosting> findPublicCompanyJobs(@Param("companyId") Long companyId,
                                          @Param("query") String query,
                                          @Param("department") String department,
                                          @Param("location") String location,
                                          @Param("employmentType") String employmentType,
                                          Pageable pageable);

    java.util.List<JobPosting> findByCompanyId(Long companyId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, String status);

    long countByCompanyIdAndStatusIgnoreCase(Long companyId, String status);

    long countByCompanyIdAndAssignedRecruiterId(Long companyId, Long assignedRecruiterId);

    long countByCompanyIdAndAssignedRecruiterIdAndStatusIgnoreCase(Long companyId, Long assignedRecruiterId, String status);

    Page<JobPosting> findByUserId(Long userId, Pageable pageable);

    Page<JobPosting> findByUserIdAndStatusIgnoreCase(Long userId, String status, Pageable pageable);

    java.util.List<JobPosting> findByUserId(Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndStatusIgnoreCase(Long userId, String status);

    java.util.List<JobPosting> findByStatusIgnoreCaseAndExpiresAtBefore(String status, java.time.LocalDateTime threshold);

    java.util.List<JobPosting> findByStatusIgnoreCaseAndScheduledPublishAtBefore(String status, java.time.LocalDateTime threshold);

    @Query("SELECT j FROM JobPosting j WHERE (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED' OR UPPER(j.status) = 'PAUSED') AND j.expiresAt IS NOT NULL AND j.expiresAt <= :now")
    java.util.List<JobPosting> findExpiredJobs(@Param("now") java.time.LocalDateTime now);

    @Query("SELECT j FROM JobPosting j WHERE (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED') AND j.expiresAt IS NOT NULL AND j.expiresAt > :now AND j.expiresAt <= :threshold")
    java.util.List<JobPosting> findJobsExpiringSoon(@Param("now") java.time.LocalDateTime now, @Param("threshold") java.time.LocalDateTime threshold);

    @Query("SELECT j FROM JobPosting j WHERE UPPER(j.status) = 'SCHEDULED' AND j.scheduledPublishAt IS NOT NULL AND j.scheduledPublishAt <= :now")
    java.util.List<JobPosting> findDueScheduledJobs(@Param("now") java.time.LocalDateTime now);

    long countByStatus(String status);

    @Query("SELECT j.company FROM JobPosting j WHERE j.company IS NOT NULL AND j.company != '' GROUP BY j.company ORDER BY COUNT(j) DESC")
    java.util.List<String> findTopCompaniesGrouped();

    long countByCompanyIgnoreCase(String company);

    @Query("SELECT j FROM JobPosting j WHERE j.companyId IN :companyIds AND (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED') AND (j.approvalStatus IS NULL OR UPPER(j.approvalStatus) = 'APPROVED') AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP) AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)")
    java.util.List<JobPosting> findActiveJobsByCompanyIds(@Param("companyIds") java.util.Collection<Long> companyIds);

    @Query("SELECT j FROM JobPosting j WHERE (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED') AND (j.approvalStatus IS NULL OR UPPER(j.approvalStatus) = 'APPROVED') AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP) AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP) AND ((j.skills IS NOT NULL AND TRIM(j.skills) != '') OR (j.requiredSkills IS NOT NULL AND TRIM(j.requiredSkills) != ''))")
    java.util.List<JobPosting> findActiveJobsWithSkills();

    @Query("SELECT j FROM JobPosting j WHERE (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED') AND (j.approvalStatus IS NULL OR UPPER(j.approvalStatus) = 'APPROVED') AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP) AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)")
    java.util.List<JobPosting> findActiveJobs();

    // ─── MODULE 33 JOB ANALYTICS QUERIES ───
    long countByCompanyIdAndCreatedAtBetween(Long companyId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    @Query("SELECT j.status, count(j) FROM JobPosting j WHERE j.companyId = :companyId GROUP BY j.status")
    java.util.List<Object[]> findStatusDistributionByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT j.status, count(j) FROM JobPosting j GROUP BY j.status")
    java.util.List<Object[]> findStatusDistributionPlatform();

    // ─── MODULE 15 ADMIN JOB OPERATIONS & COMPANY-SCOPED CONTROLS ───
    @Query("SELECT j FROM JobPosting j WHERE " +
           "j.companyId IN :companyIds AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(COALESCE(j.title, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.department, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.skills, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(j.description, '')) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR LOWER(COALESCE(j.status, '')) = LOWER(:status)) AND " +
           "(:department IS NULL OR :department = '' OR :department = 'ALL' OR LOWER(COALESCE(j.department, '')) = LOWER(:department)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:jobType IS NULL OR :jobType = '' OR :jobType = 'ALL' OR LOWER(COALESCE(j.employmentType, '')) LIKE LOWER(CONCAT('%', :jobType, '%')))")
    Page<JobPosting> searchJobsInCompanyIds(@Param("companyIds") java.util.Collection<Long> companyIds,
                                           @Param("query") String query,
                                           @Param("status") String status,
                                           @Param("department") String department,
                                           @Param("location") String location,
                                           @Param("jobType") String jobType,
                                           Pageable pageable);

    long countByCompanyIdIn(java.util.Collection<Long> companyIds);

    long countByCompanyIdInAndStatusIgnoreCase(java.util.Collection<Long> companyIds, String status);

    @Query("SELECT j.status, count(j) FROM JobPosting j WHERE j.companyId IN :companyIds GROUP BY j.status")
    java.util.List<Object[]> findStatusDistributionByCompanyIds(@Param("companyIds") java.util.Collection<Long> companyIds);

    // ─── MODULE 22 RELATED JOBS / RULE-BASED DISCOVERY QUERIES ───
    java.util.List<JobPosting> findTop4ByCategoryIdAndStatusIgnoreCaseAndIdNot(Long categoryId, String status, Long id);

    java.util.List<JobPosting> findTop4ByDepartmentIgnoreCaseAndStatusIgnoreCaseAndIdNot(String department, String status, Long id);

    // ─── MODULE 28 ANALYTICS & ACCOUNTABILITY REPORTING QUERIES ───
    @Query("SELECT COUNT(j) FROM JobPosting j WHERE j.companyId = :companyId AND (UPPER(j.status) = 'EXPIRED' OR (j.expiresAt IS NOT NULL AND j.expiresAt <= CURRENT_TIMESTAMP))")
    long countExpiredJobsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(j) FROM JobPosting j WHERE j.companyId = :companyId AND UPPER(j.status) = 'PAUSED'")
    long countPausedJobsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(j.viewsCount), 0) FROM JobPosting j WHERE j.companyId = :companyId")
    long sumViewsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(j.savedCount), 0) FROM JobPosting j WHERE j.companyId = :companyId")
    long sumSavesByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(j.viewsCount), 0) FROM JobPosting j WHERE j.userId = :userId")
    long sumViewsByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(j.savedCount), 0) FROM JobPosting j WHERE j.userId = :userId")
    long sumSavesByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(j.viewsCount), 0) FROM JobPosting j")
    long sumViewsPlatform();

    @Query("SELECT COALESCE(SUM(j.savedCount), 0) FROM JobPosting j")
    long sumSavesPlatform();

    java.util.List<JobPosting> findByCompanyIdAndAssignedRecruiterId(Long companyId, Long assignedRecruiterId);

    long countByAssignedRecruiterId(Long assignedRecruiterId);

    long countByAssignedRecruiterIdAndStatusIgnoreCase(Long assignedRecruiterId, String status);

    long countByAssignedHiringManagerId(Long assignedHiringManagerId);

    long countByAssignedHiringManagerIdAndStatusIgnoreCase(Long assignedHiringManagerId, String status);

    java.util.List<JobPosting> findByCompanyIdAndCreatedAtBetween(Long companyId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countByCompanyIdAndTitleIgnoreCase(Long companyId, String title);

    long countByUserIdAndTitleIgnoreCase(Long userId, String title);
}

