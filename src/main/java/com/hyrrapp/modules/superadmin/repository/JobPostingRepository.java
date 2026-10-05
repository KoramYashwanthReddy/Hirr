package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    @Query("SELECT j FROM JobPosting j WHERE " +
           "(:query IS NULL OR :query = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.company) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.skills) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR j.status = :status) AND " +
           "(:company IS NULL OR :company = '' OR :company = 'ALL' OR LOWER(j.company) = LOWER(:company)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:jobType IS NULL OR :jobType = '' OR :jobType = 'ALL' OR LOWER(j.employmentType) = LOWER(:jobType))")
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

    java.util.List<JobPosting> findByCompanyId(Long companyId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, String status);

    long countByCompanyIdAndStatusIgnoreCase(Long companyId, String status);

    long countByStatus(String status);
}
