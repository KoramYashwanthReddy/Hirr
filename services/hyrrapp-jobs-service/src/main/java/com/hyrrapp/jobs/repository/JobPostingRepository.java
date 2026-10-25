package com.hyrrapp.jobs.repository;

import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.model.JobPostingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    Optional<JobPosting> findByIdAndCompanyId(Long id, Long companyId);

    Page<JobPosting> findByCompanyId(Long companyId, Pageable pageable);

    Page<JobPosting> findByCompanyIdAndStatus(Long companyId, JobPostingStatus status, Pageable pageable);

    long countByCompanyIdAndStatusIn(Long companyId, Collection<JobPostingStatus> statuses);

    @Query("SELECT j FROM JobPosting j WHERE j.isPublic = true AND j.status IN :statuses " +
           "AND (:keyword IS NULL OR LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.description) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.department) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:location IS NULL OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) " +
           "AND (:department IS NULL OR LOWER(j.department) LIKE LOWER(CONCAT('%', :department, '%')))")
    Page<JobPosting> searchPublicJobs(
            @Param("statuses") Collection<JobPostingStatus> statuses,
            @Param("keyword") String keyword,
            @Param("location") String location,
            @Param("department") String department,
            Pageable pageable
    );

    List<JobPosting> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}
