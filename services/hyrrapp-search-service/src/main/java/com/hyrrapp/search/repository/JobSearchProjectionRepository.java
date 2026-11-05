package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.JobSearchProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobSearchProjectionRepository extends JpaRepository<JobSearchProjection, Long>, JpaSpecificationExecutor<JobSearchProjection> {

    List<JobSearchProjection> findByStatus(String status);

    List<JobSearchProjection> findByCompanyId(Long companyId);

    void deleteByCompanyId(Long companyId);

    List<JobSearchProjection> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);

    @Query("SELECT DISTINCT j.workMode FROM JobSearchProjection j WHERE j.status = 'ACTIVE' AND j.workMode IS NOT NULL")
    List<String> findDistinctWorkModes();

    @Query("SELECT DISTINCT j.employmentType FROM JobSearchProjection j WHERE j.status = 'ACTIVE' AND j.employmentType IS NOT NULL")
    List<String> findDistinctEmploymentTypes();

    @Query("SELECT DISTINCT j.experienceLevel FROM JobSearchProjection j WHERE j.status = 'ACTIVE' AND j.experienceLevel IS NOT NULL")
    List<String> findDistinctExperienceLevels();

    @Query("SELECT DISTINCT j.location FROM JobSearchProjection j WHERE j.status = 'ACTIVE' AND j.location IS NOT NULL")
    List<String> findDistinctLocations();

    @Query("SELECT DISTINCT j.department FROM JobSearchProjection j WHERE j.status = 'ACTIVE' AND j.department IS NOT NULL")
    List<String> findDistinctDepartments();

    @Query("SELECT DISTINCT j.companyName FROM JobSearchProjection j WHERE j.status = 'ACTIVE' AND j.companyName IS NOT NULL")
    List<String> findDistinctCompanyNames();

    @Query("SELECT MIN(j.salaryMin) FROM JobSearchProjection j WHERE j.status = 'ACTIVE'")
    Integer findMinSalary();

    @Query("SELECT MAX(j.salaryMax) FROM JobSearchProjection j WHERE j.status = 'ACTIVE'")
    Integer findMaxSalary();
}
