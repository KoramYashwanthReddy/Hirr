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
    @Query("UPDATE JobPosting j SET j.viewsCount = COALESCE(j.viewsCount, 0) + 1 WHERE j.id = :jobId")
    int incrementViewsCount(@Param("jobId") Long jobId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM JobPosting j WHERE j.id = :jobId")
    java.util.Optional<JobPosting> findByIdForUpdate(@Param("jobId") Long jobId);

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
           "(j.status IS NULL OR UPPER(j.status) = 'ACTIVE') AND " +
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

    long countByStatus(String status);

    @Query("SELECT j.company FROM JobPosting j WHERE j.company IS NOT NULL AND j.company != '' GROUP BY j.company ORDER BY COUNT(j) DESC")
    java.util.List<String> findTopCompaniesGrouped();

    long countByCompanyIgnoreCase(String company);

    @Query("SELECT j FROM JobPosting j WHERE j.companyId IN :companyIds AND (j.status IS NULL OR UPPER(j.status) = 'ACTIVE')")
    java.util.List<JobPosting> findActiveJobsByCompanyIds(@Param("companyIds") java.util.Collection<Long> companyIds);

    @Query("SELECT j FROM JobPosting j WHERE (j.status IS NULL OR UPPER(j.status) = 'ACTIVE') AND j.skills IS NOT NULL AND TRIM(j.skills) != ''")
    java.util.List<JobPosting> findActiveJobsWithSkills();

    @Query("SELECT j FROM JobPosting j WHERE (j.status IS NULL OR UPPER(j.status) = 'ACTIVE')")
    java.util.List<JobPosting> findActiveJobs();

    // ─── MODULE 33 JOB ANALYTICS QUERIES ───
    long countByCompanyIdAndCreatedAtBetween(Long companyId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    @Query("SELECT j.status, count(j) FROM JobPosting j WHERE j.companyId = :companyId GROUP BY j.status")
    java.util.List<Object[]> findStatusDistributionByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT j.status, count(j) FROM JobPosting j GROUP BY j.status")
    java.util.List<Object[]> findStatusDistributionPlatform();
}

